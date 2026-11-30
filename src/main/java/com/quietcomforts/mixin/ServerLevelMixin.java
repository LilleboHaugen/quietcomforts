package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.feature.QuickLeafDecay;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	/** Quick leaf decay hooks the one place where scheduled block ticks run; non-leaf blocks pass straight through. */
	@WrapOperation(
		method = "tickBlock",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V")
	)
	private void quietcomforts$tickBlock(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
		if (QuickLeafDecay.enabled() && state.is(BlockTags.LEAVES)) {
			QuickLeafDecay.tickLeaves(state, level, pos, random, original);
		} else {
			original.call(state, level, pos, random);
		}
	}
}
