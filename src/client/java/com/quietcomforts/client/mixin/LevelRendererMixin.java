package com.quietcomforts.client.mixin;

import com.quietcomforts.client.feature.LeafPopClient;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quick Leaf Decay's pop: vanilla and Sodium call this whenever a rebuilt section mesh goes live, with the time the
 * world was captured for it. The pop waits for it so the shrink isn't hidden inside the old leaf.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@Inject(method = "removeTransientBlocksInSection", at = @At("HEAD"))
	private void quietcomforts$sectionMeshLive(long sectionNode, long compileTaskStartTimeNs, CallbackInfo ci) {
		LeafPopClient.onSectionMeshLive(sectionNode, compileTaskStartTimeNs);
	}
}
