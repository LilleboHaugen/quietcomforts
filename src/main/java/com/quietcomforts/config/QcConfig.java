package com.quietcomforts.config;

import java.util.ArrayList;
import java.util.List;

/**
 * Every setting of Quiet Comforts. Each feature has an {@code enabled} flag that is {@code false} by default and only
 * a few options; everything else uses built-in defaults chosen to feel right.
 *
 * <p>Fields are plain and public so Gson can (de)serialise them. Never mutate a live instance: the config screen
 * edits a copy and {@link ConfigManager#apply} swaps it in.
 */
public final class QcConfig {
	/** Format of this file. Bump it when a field is renamed or changes meaning, and migrate in {@link ConfigManager}. */
	public static final int CURRENT_VERSION = 1;

	public int configVersion = CURRENT_VERSION;

	// One field per feature; the settings screen puts each in its tab (Comforts, Tweaks, Fixes & Performance).
	public Toggle sturdyFarmland = new Toggle();
	public EasyHarvest easyHarvest = new EasyHarvest();
	public RainBoost rainBoost = new RainBoost();
	public Toggle quickLeafDecay = new Toggle();
	public Toggle portalMemory = new Toggle();
	public CozyCampfires cozyCampfires = new CozyCampfires();
	public TidyDespawning tidyDespawning = new TidyDespawning();
	public Toggle mergeXpOrbs = new Toggle();
	public AttributeLimits attributeLimits = new AttributeLimits();
	public HandRestock handRestock = new HandRestock();
	public DurabilityTooltips durabilityTooltips = new DurabilityTooltips();
	public Toggle modNameTooltips = new Toggle();
	public Toggle swingThroughGrass = new Toggle();
	public Toggle skipExperimentalWarning = new Toggle();
	public Toggle hideOwnEffectParticles = new Toggle();
	public InventorySorting inventorySorting = new InventorySorting();
	/** Needs the mod on the server too, with the feature turned on there. */
	public Toggle trashCan = new Toggle();
	/** Needs the mod on the server too, with the feature turned on there. */
	public Toggle fuelSlotFirst = new Toggle();

	/** A feature with nothing to set but on/off. */
	public static final class Toggle {
		public boolean enabled = false;
	}

	public static final class EasyHarvest {
		public boolean enabled = false;
		public boolean requireHoe = false;
		/** Better hoes also harvest the crops around the one you click. */
		public boolean hoeArea = true;
	}

	public static final class RainBoost {
		public boolean enabled = false;
		/** 1-in-N chance per random tick of an extra growth step while it rains on the plant. */
		public int chance = 10;
	}

	public static final class CozyCampfires {
		public boolean enabled = false;
		public int radius = 16;
		public boolean healAnimals = true;
		public boolean hideParticles = true;
	}

	public static final class TidyDespawning {
		public boolean enabled = false;
		/** Mobs from monster spawners and trial spawners can despawn too. */
		public boolean spawnerMobs = true;
	}

	/** Needs a restart. Only the on/off switch is on the screen; the limits can be edited in the config file. */
	public static final class AttributeLimits {
		public boolean enabled = false;
		public List<Limit> limits = new ArrayList<>(List.of(
			new Limit("minecraft:max_health", 1_000_000),
			new Limit("minecraft:armor", 1_000_000),
			new Limit("minecraft:armor_toughness", 1_000_000),
			new Limit("minecraft:attack_damage", 1_000_000),
			new Limit("minecraft:attack_knockback", 1_000_000)
		));

		/** Raises the maximum of one attribute; {@code min} stays vanilla unless set. */
		public static final class Limit {
			public String attribute;
			public double max;
			public Double min;

			public Limit(String attribute, double max) {
				this.attribute = attribute;
				this.max = max;
			}
		}
	}

	public static final class HandRestock {
		public boolean enabled = false;
		public boolean toolsAndWeapons = true;
		public boolean fromHotbar = false;
	}

	public static final class DurabilityTooltips {
		public boolean enabled = false;
		public Style style = Style.NUMBERS;
		/** Green, gold or red depending on how worn the item is; plain gray when off. */
		public boolean colorByWear = true;
		public boolean showWhenUndamaged = true;

		public enum Style { NUMBERS, BAR, WORDS }
	}

	/** Needs the mod on the server too, with the feature turned on there. */
	public static final class InventorySorting {
		public boolean enabled = false;
		/** Also changed by the method button next to the sort button. */
		public Method method = Method.CREATIVE_TAB;
		public boolean includeHotbar = false;

		public enum Method {
			CREATIVE_TAB, NAME, ID, AMOUNT;

			public Method next() {
				return values()[(ordinal() + 1) % values().length];
			}
		}
	}
}
