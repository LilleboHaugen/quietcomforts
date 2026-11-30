package com.quietcomforts.client.mixin;

import com.quietcomforts.config.ConfigManager;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Skip experimental warning: skip the "experimental features" confirmation when picking data packs for a new world. */
@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin {
	@ModifyVariable(method = "tryApplyNewDataPacks", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean quietcomforts$skipExperimentalWarning(boolean isDataPackScreen) {
		return isDataPackScreen && !ConfigManager.get().skipExperimentalWarning.enabled;
	}
}
