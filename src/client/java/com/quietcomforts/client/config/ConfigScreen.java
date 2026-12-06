package com.quietcomforts.client.config;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionFlag;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The settings screen. Three tabs: Comforts (conveniences that don't change the game's balance), Tweaks (small
 * gameplay changes) and Fixes &amp; Performance (vanilla annoyances, lag and limits). Features that are just on/off are listed at the top of their
 * tab; features with a couple of settings get a small section of their own. Edits apply when you press Save.
 *
 * <p>A feature's main switch is a coloured On/Off button so it stands out from the tickboxes of its settings, and the
 * settings are greyed out while the feature is off.
 *
 * <p>Text: {@code quietcomforts.feature.<id>} (+ {@code .desc}) names a feature, {@code quietcomforts.option.<id>.<key>}
 * (+ {@code .desc}) one of its settings.
 */
public final class ConfigScreen {
	private static final QcConfig DEFAULTS = new QcConfig();

	private ConfigScreen() {
	}

	public static Screen create(Screen parent) {
		QcConfig c = ConfigManager.copy();
		QcConfig d = DEFAULTS;

		ConfigCategory comforts = ConfigCategory.createBuilder()
			.name(Component.translatable("quietcomforts.category.comforts"))
			.tooltip(Component.translatable("quietcomforts.category.comforts.desc"))
			.option(feature("quick_leaf_decay", () -> c.quickLeafDecay.enabled, v -> c.quickLeafDecay.enabled = v))
			.option(feature("swing_through_grass", () -> c.swingThroughGrass.enabled, v -> c.swingThroughGrass.enabled = v))
			.option(feature("hide_own_effect_particles", () -> c.hideOwnEffectParticles.enabled, v -> c.hideOwnEffectParticles.enabled = v))
			.option(feature("mod_name_tooltips", () -> c.modNameTooltips.enabled, v -> c.modNameTooltips.enabled = v))
			.option(feature("trash_can", () -> c.trashCan.enabled, v -> c.trashCan.enabled = v))
			.option(feature("fuel_slot_first", () -> c.fuelSlotFirst.enabled, v -> c.fuelSlotFirst.enabled = v))
			.group(section("easy_harvest", () -> c.easyHarvest.enabled, v -> c.easyHarvest.enabled = v,
				toggle("easy_harvest", "require_hoe", d.easyHarvest.requireHoe, () -> c.easyHarvest.requireHoe, v -> c.easyHarvest.requireHoe = v),
				toggle("easy_harvest", "hoe_area", d.easyHarvest.hoeArea, () -> c.easyHarvest.hoeArea, v -> c.easyHarvest.hoeArea = v)))
			.group(section("hand_restock", () -> c.handRestock.enabled, v -> c.handRestock.enabled = v,
				toggle("hand_restock", "tools_and_weapons", d.handRestock.toolsAndWeapons, () -> c.handRestock.toolsAndWeapons, v -> c.handRestock.toolsAndWeapons = v),
				toggle("hand_restock", "from_hotbar", d.handRestock.fromHotbar, () -> c.handRestock.fromHotbar, v -> c.handRestock.fromHotbar = v)))
			.group(section("inventory_sorting", () -> c.inventorySorting.enabled, v -> c.inventorySorting.enabled = v,
				Option.<QcConfig.InventorySorting.Method>createBuilder()
					.name(name("inventory_sorting", "method"))
					.description(description("inventory_sorting", "method"))
					.binding(d.inventorySorting.method, () -> c.inventorySorting.method, v -> c.inventorySorting.method = v)
					.controller(opt -> EnumControllerBuilder.create(opt)
						.enumClass(QcConfig.InventorySorting.Method.class)
						.formatValue(method -> Component.translatable("quietcomforts.option.inventory_sorting.method." + method.name().toLowerCase(Locale.ROOT))))
					.build(),
				toggle("inventory_sorting", "include_hotbar", d.inventorySorting.includeHotbar, () -> c.inventorySorting.includeHotbar, v -> c.inventorySorting.includeHotbar = v)))
			.group(section("durability_tooltips", () -> c.durabilityTooltips.enabled, v -> c.durabilityTooltips.enabled = v,
				Option.<QcConfig.DurabilityTooltips.Style>createBuilder()
					.name(name("durability_tooltips", "style"))
					.description(description("durability_tooltips", "style"))
					.binding(d.durabilityTooltips.style, () -> c.durabilityTooltips.style, v -> c.durabilityTooltips.style = v)
					.controller(opt -> EnumControllerBuilder.create(opt)
						.enumClass(QcConfig.DurabilityTooltips.Style.class)
						.formatValue(style -> Component.translatable("quietcomforts.option.durability_tooltips.style." + style.name().toLowerCase(Locale.ROOT))))
					.build(),
				toggle("durability_tooltips", "color_by_wear", d.durabilityTooltips.colorByWear, () -> c.durabilityTooltips.colorByWear, v -> c.durabilityTooltips.colorByWear = v),
				toggle("durability_tooltips", "show_when_undamaged", d.durabilityTooltips.showWhenUndamaged, () -> c.durabilityTooltips.showWhenUndamaged, v -> c.durabilityTooltips.showWhenUndamaged = v)))
			.build();

		ConfigCategory tweaks = ConfigCategory.createBuilder()
			.name(Component.translatable("quietcomforts.category.tweaks"))
			.tooltip(Component.translatable("quietcomforts.category.tweaks.desc"))
			.option(feature("sturdy_farmland", () -> c.sturdyFarmland.enabled, v -> c.sturdyFarmland.enabled = v))
			.group(section("rain_boost", () -> c.rainBoost.enabled, v -> c.rainBoost.enabled = v,
				slider("rain_boost", "chance", d.rainBoost.chance, 1, 50, () -> c.rainBoost.chance, v -> c.rainBoost.chance = v)))
			.group(section("cozy_campfires", () -> c.cozyCampfires.enabled, v -> c.cozyCampfires.enabled = v,
				slider("cozy_campfires", "radius", d.cozyCampfires.radius, 4, 32, () -> c.cozyCampfires.radius, v -> c.cozyCampfires.radius = v),
				toggle("cozy_campfires", "heal_animals", d.cozyCampfires.healAnimals, () -> c.cozyCampfires.healAnimals, v -> c.cozyCampfires.healAnimals = v),
				toggle("cozy_campfires", "hide_particles", d.cozyCampfires.hideParticles, () -> c.cozyCampfires.hideParticles, v -> c.cozyCampfires.hideParticles = v)))
			.build();

		ConfigCategory fixes = ConfigCategory.createBuilder()
			.name(Component.translatable("quietcomforts.category.fixes"))
			.tooltip(Component.translatable("quietcomforts.category.fixes.desc"))
			.option(feature("merge_xp_orbs", () -> c.mergeXpOrbs.enabled, v -> c.mergeXpOrbs.enabled = v))
			.option(feature("portal_memory", () -> c.portalMemory.enabled, v -> c.portalMemory.enabled = v))
			.option(feature("skip_experimental_warning", () -> c.skipExperimentalWarning.enabled, v -> c.skipExperimentalWarning.enabled = v))
			.option(restartFeature("attribute_limits", () -> c.attributeLimits.enabled, v -> c.attributeLimits.enabled = v))
			.group(section("tidy_despawning", () -> c.tidyDespawning.enabled, v -> c.tidyDespawning.enabled = v,
				toggle("tidy_despawning", "spawner_mobs", d.tidyDespawning.spawnerMobs, () -> c.tidyDespawning.spawnerMobs, v -> c.tidyDespawning.spawnerMobs = v)))
			.build();

		return YetAnotherConfigLib.createBuilder()
			.title(Component.translatable("quietcomforts.screen.title"))
			.category(comforts)
			.category(tweaks)
			.category(fixes)
			.save(() -> ConfigManager.apply(c))
			.build()
			.generateScreen(parent);
	}

	/** A feature that is only on/off: one line, named after the feature. */
	private static Option<Boolean> feature(String id, Supplier<Boolean> get, Consumer<Boolean> set) {
		return featureBuilder(id, get, set).build();
	}

	private static Option<Boolean> restartFeature(String id, Supplier<Boolean> get, Consumer<Boolean> set) {
		return featureBuilder(id, get, set).flag(OptionFlag.GAME_RESTART).build();
	}

	private static Option.Builder<Boolean> featureBuilder(String id, Supplier<Boolean> get, Consumer<Boolean> set) {
		return Option.<Boolean>createBuilder()
			.name(Component.translatable("quietcomforts.feature." + id))
			.description(OptionDescription.of(Component.translatable("quietcomforts.feature." + id + ".desc")))
			.binding(false, get, set)
			.controller(ConfigScreen::mainSwitch);
	}

	/** A feature with settings: a section named after it, its on/off switch first. */
	private static OptionGroup section(String id, Supplier<Boolean> get, Consumer<Boolean> set, Option<?>... options) {
		Option<Boolean> enabled = Option.<Boolean>createBuilder()
			.name(Component.translatable("quietcomforts.option.enabled").withStyle(ChatFormatting.BOLD))
			.description(OptionDescription.of(Component.translatable("quietcomforts.feature." + id + ".desc")))
			.binding(false, get, set)
			.controller(ConfigScreen::mainSwitch)
			// Grey out the feature's settings while it's off (follows the unsaved value, so it reacts right away).
			.addListener((opt, event) -> {
				for (Option<?> option : options) {
					option.setAvailable(opt.pendingValue());
				}
			})
			.build();

		OptionGroup.Builder group = OptionGroup.createBuilder()
			.name(Component.translatable("quietcomforts.feature." + id))
			.description(OptionDescription.of(Component.translatable("quietcomforts.feature." + id + ".desc")))
			.option(enabled);
		for (Option<?> option : options) {
			group.option(option);
		}
		return group.build();
	}

	/** The main on/off switch of a feature: a button reading a green "On" or a grey "Off". */
	private static BooleanControllerBuilder mainSwitch(Option<Boolean> option) {
		return BooleanControllerBuilder.create(option).formatValue(on -> on
			? Component.translatable("quietcomforts.switch.on").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
			: Component.translatable("quietcomforts.switch.off").withStyle(ChatFormatting.GRAY));
	}

	private static Option<Boolean> toggle(String feature, String key, boolean def, Supplier<Boolean> get, Consumer<Boolean> set) {
		return Option.<Boolean>createBuilder()
			.name(name(feature, key))
			.description(description(feature, key))
			.binding(def, get, set)
			.controller(TickBoxControllerBuilder::create)
			.build();
	}

	private static Option<Integer> slider(String feature, String key, int def, int min, int max, Supplier<Integer> get, Consumer<Integer> set) {
		return Option.<Integer>createBuilder()
			.name(name(feature, key))
			.description(description(feature, key))
			.binding(def, get, set)
			.controller(opt -> IntegerSliderControllerBuilder.create(opt).range(min, max).step(1))
			.build();
	}

	private static Component name(String feature, String key) {
		return Component.translatable("quietcomforts.option." + feature + "." + key);
	}

	private static OptionDescription description(String feature, String key) {
		return OptionDescription.of(Component.translatable("quietcomforts.option." + feature + "." + key + ".desc"));
	}
}
