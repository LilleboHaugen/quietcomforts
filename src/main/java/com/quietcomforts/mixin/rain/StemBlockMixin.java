package com.quietcomforts.mixin.rain;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.quietcomforts.feature.RainBoost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Stems: a successful rain roll makes this tick's growth roll succeed (age up, or grow the fruit when fully grown). */
@Mixin(StemBlock.class)
abstract class StemBlockMixin {
	@ModifyExpressionValue(method = "randomTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 0))
	private int quietcomforts$rainBoost(int roll, BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (roll == 0 || !RainBoost.active(level)) {
			return roll;
		}
		return RainBoost.roll(level, pos, random) ? 0 : roll;
	}
}
