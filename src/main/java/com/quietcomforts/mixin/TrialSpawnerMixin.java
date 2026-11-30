package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.quietcomforts.feature.despawn.DespawnState;
import com.quietcomforts.feature.despawn.TidyDespawning;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * Tidy despawning: remember which trial spawner a mob came from. The persistence call itself then goes through
 * {@code Mob.setPersistenceRequired}, which ignores it for trial-spawner mobs when that option is on.
 */
@Mixin(TrialSpawner.class)
abstract class TrialSpawnerMixin {
	@WrapOperation(method = "spawnMob", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;setPersistenceRequired()V"))
	private void quietcomforts$markFromTrialSpawner(Mob mob, Operation<Void> original, ServerLevel level, BlockPos spawnerPos) {
		if (TidyDespawning.enabled()) {
			TidyDespawning.markSpawnSource(mob, DespawnState.Source.TRIAL_SPAWNER, Optional.of(spawnerPos));
		}
		original.call(mob);
	}
}
