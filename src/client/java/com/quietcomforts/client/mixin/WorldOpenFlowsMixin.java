package com.quietcomforts.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Lifecycle;
import com.quietcomforts.config.ConfigManager;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Skip experimental warning: treat the world's settings as stable when creating or opening a world. This
 * also skips the "deprecated settings" prompt and the backup offer for such worlds; the prompt for very old
 * customized worlds stays.
 */
@Mixin(WorldOpenFlows.class)
abstract class WorldOpenFlowsMixin {
	@ModifyVariable(method = "confirmWorldCreation", at = @At("HEAD"), argsOnly = true)
	private static Lifecycle quietcomforts$treatAsStable(Lifecycle lifecycle) {
		return ConfigManager.get().skipExperimentalWarning.enabled ? Lifecycle.stable() : lifecycle;
	}

	@ModifyExpressionValue(method = "openWorldCheckWorldStemCompatibility", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/WorldData;worldGenSettingsLifecycle()Lcom/mojang/serialization/Lifecycle;"))
	private Lifecycle quietcomforts$openAsStable(Lifecycle lifecycle) {
		return ConfigManager.get().skipExperimentalWarning.enabled ? Lifecycle.stable() : lifecycle;
	}
}
