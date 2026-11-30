package com.quietcomforts.feature;

import com.quietcomforts.QuietComforts;
import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import com.quietcomforts.mixin.RangedAttributeAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Higher Attribute Limits: raises vanilla's caps on attributes (max health, armor...) as soon as each attribute is
 * registered, before any world (and so any entity) loads, so no mob's health is ever clamped to the old cap.
 * Read once at startup: changing these settings needs a restart. The limits list lives in the config file.
 *
 * <p>Limits are applied on each side from its own config file, so a server and its players should use the same list
 * (a client with lower limits shows capped values, e.g. fewer hearts).
 */
public final class HigherAttributeLimits {
	private HigherAttributeLimits() {
	}

	public static void init() {
		QcConfig.AttributeLimits config = ConfigManager.get().attributeLimits;
		if (!config.enabled) {
			return;
		}
		Map<Identifier, QcConfig.AttributeLimits.Limit> ranges = new HashMap<>();
		for (QcConfig.AttributeLimits.Limit range : config.limits) {
			Identifier id = Identifier.tryParse(range.attribute.trim());
			if (id == null) {
				QuietComforts.LOGGER.warn("Attribute limits: '{}' is not a valid attribute id", range.attribute);
			} else if (ranges.put(id, range) != null) {
				QuietComforts.LOGGER.warn("Attribute limits: {} is listed more than once; using the last entry", id);
			}
		}
		Set<Identifier> applied = new HashSet<>();
		// Attributes already registered (vanilla, earlier mods) plus any registered later by other mods.
		RegistryEntryAddedCallback.allEntries(BuiltInRegistries.ATTRIBUTE, holder -> {
			Identifier id = holder.key().identifier();
			if (apply(id, holder.value(), ranges.get(id))) {
				applied.add(id);
			}
		});
		// By the time a world starts, every mod has registered its attributes: report what never matched, and list
		// every changeable attribute for anyone looking for an id to add.
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			for (Identifier id : ranges.keySet()) {
				if (!applied.contains(id) && !BuiltInRegistries.ATTRIBUTE.containsKey(id)) {
					QuietComforts.LOGGER.warn("Attribute limits: no attribute called {} exists (typo, or its mod isn't installed)", id);
				}
			}
			if (QuietComforts.LOGGER.isDebugEnabled()) {
				BuiltInRegistries.ATTRIBUTE.entrySet().forEach(entry -> {
					if (entry.getValue() instanceof RangedAttribute ranged) {
						QuietComforts.LOGGER.debug("Attribute limits: {} ranges {} to {}", entry.getKey().identifier(), ranged.getMinValue(), ranged.getMaxValue());
					}
				});
			}
		});
	}

	private static boolean apply(Identifier id, Attribute attribute, QcConfig.AttributeLimits.Limit range) {
		if (range == null) {
			return false;
		}
		if (!(attribute instanceof RangedAttribute ranged)) {
			QuietComforts.LOGGER.warn("Attribute limits: {} has no limits to change", id);
			return false;
		}
		double min = range.min != null ? range.min : ranged.getMinValue();
		if (!(min < range.max)) {
			QuietComforts.LOGGER.error("Attribute limits: ignoring {} because min ({}) is not below max ({})", id, min, range.max);
			return false;
		}
		double defaultValue = ranged.getDefaultValue();
		if (defaultValue < min || defaultValue > range.max) {
			QuietComforts.LOGGER.warn("Attribute limits: {}'s default value {} is outside {}..{} and will be clamped", id, defaultValue, min, range.max);
		}
		RangedAttributeAccessor accessor = (RangedAttributeAccessor) ranged;
		accessor.quietcomforts$setMinValue(min);
		accessor.quietcomforts$setMaxValue(range.max);
		QuietComforts.LOGGER.info("Attribute limits: {} now ranges {} to {}", id, min, range.max);
		return true;
	}
}
