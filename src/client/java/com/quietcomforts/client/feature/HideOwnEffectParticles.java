package com.quietcomforts.client.feature;

import com.quietcomforts.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

/**
 * Hide Own Effect Particles: in first person, the swirls from your own status effects (potions, beacons, any modded
 * effect) aren't spawned. Vanilla spawns these in one place, {@code LivingEntity.tickEffects}, from the particle each
 * active effect declares, so this catches modded effects too without touching any other particle. Other players and
 * mobs, and you in third person, still show theirs.
 */
public final class HideOwnEffectParticles {
	private HideOwnEffectParticles() {
	}

	public static boolean shouldHide(LivingEntity entity) {
		if (!ConfigManager.get().hideOwnEffectParticles.enabled) {
			return false;
		}
		Minecraft minecraft = Minecraft.getInstance();
		return entity == minecraft.player && minecraft.getCameraEntity() == entity && minecraft.options.getCameraType().isFirstPerson();
	}
}
