package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.quietcomforts.feature.despawn.TidyDespawning;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tidy despawning: a carried block no longer keeps an enderman around (the block drops when it despawns). */
@Mixin(EnderMan.class)
abstract class EnderManMixin {
	@WrapOperation(method = "requiresCustomPersistence", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/EnderMan;getCarriedBlock()Lnet/minecraft/world/level/block/state/BlockState;"))
	private BlockState quietcomforts$ignoreCarriedBlock(EnderMan self, Operation<BlockState> original) {
		return TidyDespawning.enabled() ? null : original.call(self);
	}
}
