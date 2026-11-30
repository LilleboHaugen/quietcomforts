package com.quietcomforts.mixin.rain;

import com.quietcomforts.feature.RainBoost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SweetBerryBushBlock.class)
abstract class SweetBerryBushBlockMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$rainBoost(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!RainBoost.active(level)) {
			return; // off or not raining: cost nothing
		}
		int age = state.getValue(SweetBerryBushBlock.AGE);
		if (age < SweetBerryBushBlock.MAX_AGE && level.getRawBrightness(pos.above(), 0) >= 9 && RainBoost.roll(level, pos, random)) {
			BlockState grown = state.setValue(SweetBerryBushBlock.AGE, age + 1);
			level.setBlock(pos, grown, 2);
			level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(grown));
			ci.cancel();
		}
	}
}
