package com.quietcomforts.mixin;

import com.quietcomforts.feature.despawn.DespawnState;
import com.quietcomforts.feature.despawn.TidyDespawning;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Optional;

/** Tidy despawning: tag monster-spawner mobs even when custom spawn data skips {@code finalizeSpawn}. */
@Mixin(BaseSpawner.class)
abstract class BaseSpawnerMixin {
	@ModifyArg(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
	private Entity quietcomforts$markFromSpawner(Entity entity) {
		if (TidyDespawning.enabled()) {
			entity.getSelfAndPassengers().forEach(e -> {
				if (e instanceof Mob mob) {
					TidyDespawning.markSpawnSource(mob, DespawnState.Source.SPAWNER, Optional.empty());
				}
			});
		}
		return entity;
	}
}
