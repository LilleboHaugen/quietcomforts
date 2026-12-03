package com.quietcomforts.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.quietcomforts.QuietComforts;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Loads, validates and saves {@code config/quietcomforts.json}. The file is global: it is the same for every world
 * and server you play on (a dedicated server uses its own copy for server-side features).
 *
 * <p>The live config is an immutable snapshot by convention. Readers call {@link #get()} each time they need a
 * value; writers build a new instance and call {@link #apply}, which validates it, swaps it in, saves it, and tells
 * listeners (features that cache parsed lists) to rebuild.
 */
public final class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String FILE_NAME = QuietComforts.MOD_ID + ".json";
	private static final List<Consumer<QcConfig>> LISTENERS = new CopyOnWriteArrayList<>();

	private static volatile QcConfig current = new QcConfig();

	private ConfigManager() {
	}

	public static QcConfig get() {
		return current;
	}

	/** Called whenever a new config becomes active, including the first load. */
	public static void addListener(Consumer<QcConfig> listener) {
		LISTENERS.add(listener);
		listener.accept(current);
	}

	public static void load() {
		Path file = path();
		QcConfig loaded = null;
		if (Files.exists(file)) {
			try {
				loaded = GSON.fromJson(Files.readString(file), QcConfig.class);
			} catch (IOException | JsonParseException e) {
				QuietComforts.LOGGER.error("Could not read {}; using defaults and keeping the broken file as {}.bak", file, FILE_NAME, e);
				backUpBrokenFile(file);
			}
		}
		apply(loaded != null ? loaded : new QcConfig());
	}

	/** Validates {@code config}, makes it live, saves it and notifies listeners. */
	public static void apply(QcConfig config) {
		QcConfig valid = sanitize(config);
		current = valid;
		save(valid);
		for (Consumer<QcConfig> listener : LISTENERS) {
			listener.accept(valid);
		}
	}

	/** A deep copy the config screen can edit freely. */
	public static QcConfig copy() {
		return GSON.fromJson(GSON.toJson(current), QcConfig.class);
	}

	private static void save(QcConfig config) {
		Path file = path();
		Path temp = file.resolveSibling(FILE_NAME + ".tmp");
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(temp, GSON.toJson(config));
			try {
				Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			QuietComforts.LOGGER.error("Could not save {}", file, e);
		}
	}

	private static void backUpBrokenFile(Path file) {
		try {
			Files.copy(file, file.resolveSibling(FILE_NAME + ".bak"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			QuietComforts.LOGGER.error("Could not back up {}", file, e);
		}
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	/**
	 * Fills in anything missing (older files, hand edits) and clamps numbers into ranges that cannot crash or
	 * misbehave. Gson leaves fields absent from the file at their defaults, but explicit {@code null}s and bad
	 * numbers need fixing here.
	 */
	private static QcConfig sanitize(QcConfig c) {
		QcConfig d = new QcConfig();
		// No migrations yet: version 1 is the first released format. Files from before it read the same way.
		c.configVersion = QcConfig.CURRENT_VERSION;
		c.sturdyFarmland = Objects.requireNonNullElse(c.sturdyFarmland, d.sturdyFarmland);
		c.easyHarvest = Objects.requireNonNullElse(c.easyHarvest, d.easyHarvest);
		c.quickLeafDecay = Objects.requireNonNullElse(c.quickLeafDecay, d.quickLeafDecay);
		c.portalMemory = Objects.requireNonNullElse(c.portalMemory, d.portalMemory);
		c.tidyDespawning = Objects.requireNonNullElse(c.tidyDespawning, d.tidyDespawning);
		c.mergeXpOrbs = Objects.requireNonNullElse(c.mergeXpOrbs, d.mergeXpOrbs);
		c.handRestock = Objects.requireNonNullElse(c.handRestock, d.handRestock);
		c.swingThroughGrass = Objects.requireNonNullElse(c.swingThroughGrass, d.swingThroughGrass);
		c.skipExperimentalWarning = Objects.requireNonNullElse(c.skipExperimentalWarning, d.skipExperimentalWarning);
		c.hideOwnEffectParticles = Objects.requireNonNullElse(c.hideOwnEffectParticles, d.hideOwnEffectParticles);
		c.seamlessItemModels = Objects.requireNonNullElse(c.seamlessItemModels, d.seamlessItemModels);

		c.rainBoost = Objects.requireNonNullElse(c.rainBoost, d.rainBoost);
		c.rainBoost.chance = clamp(c.rainBoost.chance, 1, 50);

		c.cozyCampfires = Objects.requireNonNullElse(c.cozyCampfires, d.cozyCampfires);
		c.cozyCampfires.radius = clamp(c.cozyCampfires.radius, 4, 32);

		c.durabilityTooltips = Objects.requireNonNullElse(c.durabilityTooltips, d.durabilityTooltips);
		c.durabilityTooltips.style = Objects.requireNonNullElse(c.durabilityTooltips.style, d.durabilityTooltips.style);

		c.inventorySorting = Objects.requireNonNullElse(c.inventorySorting, d.inventorySorting);
		c.inventorySorting.method = Objects.requireNonNullElse(c.inventorySorting.method, d.inventorySorting.method);
		c.trashCan = Objects.requireNonNullElse(c.trashCan, d.trashCan);

		c.attributeLimits = Objects.requireNonNullElse(c.attributeLimits, d.attributeLimits);
		// Non-finite numbers can't be written to JSON (saving would fail), so they're dropped here.
		c.attributeLimits.limits = new ArrayList<>(list(c.attributeLimits.limits).stream()
			.filter(limit -> limit.attribute != null && Double.isFinite(limit.max))
			.peek(limit -> {
				if (limit.min != null && !Double.isFinite(limit.min)) {
					limit.min = null;
				}
			})
			.toList());
		return c;
	}

	private static <T> List<T> list(List<T> list) {
		return list == null ? new ArrayList<>() : new ArrayList<>(list.stream().filter(Objects::nonNull).toList());
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
