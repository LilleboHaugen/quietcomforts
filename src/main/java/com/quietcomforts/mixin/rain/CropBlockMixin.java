package com.quietcomforts.mixin.rain;

import com.quietcomforts.feature.RainBoost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CropBlock.class)
abstract class CropBlockMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$rainBoost(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!RainBoost.active(level)) {
			return; // off or not raining: cost nothing
		}
		CropBlock self = (CropBlock) (Object) this;
		int age = self.getAge(state);
		if (level.getRawBrightness(pos, 0) >= 9 && age < self.getMaxAge() && RainBoost.roll(level, pos, random)) {
			level.setBlock(pos, self.getStateForAge(age + 1), 2);
			ci.cancel();
		}
	}
}
