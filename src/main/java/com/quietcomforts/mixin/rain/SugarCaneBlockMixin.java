package com.quietcomforts.mixin.rain;

import com.quietcomforts.feature.RainBoost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SugarCaneBlock.class)
abstract class SugarCaneBlockMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$rainBoost(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!RainBoost.active(level)) {
			return; // off or not raining: cost nothing
		}
		if (!level.isEmptyBlock(pos.above())) {
			return;
		}
		int height = 1;
		while (level.getBlockState(pos.below(height)).is(state.getBlock())) {
			height++;
		}
		if (height < 3 && RainBoost.roll(level, pos, random)) {
			level.setBlockAndUpdate(pos.above(), state.getBlock().defaultBlockState());
			level.setBlock(pos, state.setValue(SugarCaneBlock.AGE, 0), 260);
			ci.cancel();
		}
	}
}
