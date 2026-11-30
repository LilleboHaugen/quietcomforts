package com.quietcomforts.mixin.rain;

import com.quietcomforts.feature.RainBoost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bamboo shoots grow faster in the rain too. */
@Mixin(BambooSaplingBlock.class)
abstract class BambooSaplingBlockMixin {
	@Shadow
	protected abstract void growBamboo(Level level, BlockPos pos);

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$rainBoost(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!RainBoost.active(level)) {
			return; // off or not raining: cost nothing
		}
		if (level.isEmptyBlock(pos.above()) && level.getRawBrightness(pos.above(), 0) >= 9 && RainBoost.roll(level, pos, random)) {
			growBamboo(level, pos);
			ci.cancel();
		}
	}
}
