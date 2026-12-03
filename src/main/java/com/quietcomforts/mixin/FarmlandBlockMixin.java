package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.quietcomforts.config.ConfigManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sturdy Farmland: landing on farmland never turns it back into dirt. Fall damage is untouched. */
@Mixin(FarmBlock.class)
abstract class FarmlandBlockMixin {
	@WrapWithCondition(
		method = "fallOn",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FarmBlock;turnToDirt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V")
	)
	private boolean quietcomforts$allowTrample(Entity entity, BlockState state, Level level, BlockPos pos) {
		return !ConfigManager.get().sturdyFarmland.enabled;
	}
}
