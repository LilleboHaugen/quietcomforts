package com.quietcomforts.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.quietcomforts.client.feature.SeamlessItemModels;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.ItemModelGenerator;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Seamless Item Models: closes the see-through lines along the edges of items built from a flat texture. */
@Mixin(ItemModelGenerator.class)
abstract class ItemModelGeneratorMixin {
	@ModifyReturnValue(method = "createSideElements", at = @At("RETURN"))
	private List<BlockElement> quietcomforts$closeGaps(List<BlockElement> strips, SpriteContents sprite, String texture, int layer) {
		if (SeamlessItemModels.enabled()) {
			SeamlessItemModels.adjust(strips, 16.0F / sprite.width(), 16.0F / sprite.height());
		}
		return strips;
	}
}
