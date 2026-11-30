package com.quietcomforts.mixin;

import com.quietcomforts.feature.despawn.TidyDespawning;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tidy despawning: any change to a mob's equipment slot forgets that the slot held a picked-up item. Pickups set the
 * mark again right afterwards (see {@code MobMixin}), so only items the mob didn't pick up lose it.
 */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "setItemSlot", at = @At("HEAD"))
	private void quietcomforts$forgetPickedSlot(EquipmentSlot slot, ItemStack itemStack, CallbackInfo ci) {
		if ((Object) this instanceof Mob mob) {
			TidyDespawning.clearPicked(mob, slot);
		}
	}
}
