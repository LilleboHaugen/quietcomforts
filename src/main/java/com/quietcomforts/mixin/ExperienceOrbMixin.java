package com.quietcomforts.mixin;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.feature.XpOrbMerging;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Merge XP orbs. Every injection is a no-op while the feature is off. */
@Mixin(ExperienceOrb.class)
abstract class ExperienceOrbMixin {
	/** The periodic merge scan: any value may merge, as long as the clump still fits what vanilla can save. */
	@Inject(method = "canMerge(Lnet/minecraft/world/entity/ExperienceOrb;)Z", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$mergeAnyValue(ExperienceOrb other, CallbackInfoReturnable<Boolean> cir) {
		if (ConfigManager.get().mergeXpOrbs.enabled) {
			cir.setReturnValue(XpOrbMerging.canMerge((ExperienceOrb) (Object) this, other));
		}
	}

	@Inject(method = "tryMergeToExisting", at = @At("HEAD"), cancellable = true)
	private static void quietcomforts$tryMergeToExisting(ServerLevel level, Vec3 pos, int value, CallbackInfoReturnable<Boolean> cir) {
		if (ConfigManager.get().mergeXpOrbs.enabled) {
			cir.setReturnValue(XpOrbMerging.tryMergeToExisting(level, pos, value));
		}
	}

	@Inject(method = "merge", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$merge(ExperienceOrb other, CallbackInfo ci) {
		if (ConfigManager.get().mergeXpOrbs.enabled) {
			XpOrbMerging.merge((ExperienceOrb) (Object) this, other);
			ci.cancel();
		}
	}

	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$playerTouch(Player player, CallbackInfo ci) {
		if (ConfigManager.get().mergeXpOrbs.enabled && player instanceof ServerPlayer serverPlayer) {
			XpOrbMerging.pickUp((ExperienceOrb) (Object) this, serverPlayer);
			ci.cancel();
		}
	}
}
