package com.quietcomforts.mixin.rain;

import com.quietcomforts.feature.RainBoost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BambooStalkBlock.class)
abstract class BambooStalkBlockMixin {
	@Shadow
	protected abstract void growBamboo(BlockState state, Level level, BlockPos pos, RandomSource random, int height);

	@Shadow
	protected abstract int getHeightBelowUpToMax(BlockGetter level, BlockPos pos);

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$rainBoost(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!RainBoost.active(level)) {
			return; // off or not raining: cost nothing
		}
		if (state.getValue(BambooStalkBlock.STAGE) != 0 || !level.isEmptyBlock(pos.above()) || level.getRawBrightness(pos.above(), 0) < 9) {
			return;
		}
		int height = getHeightBelowUpToMax(level, pos) + 1;
		if (height < BambooStalkBlock.MAX_HEIGHT && RainBoost.roll(level, pos, random)) {
			growBamboo(state, level, pos, random, height);
			ci.cancel();
		}
	}
}
