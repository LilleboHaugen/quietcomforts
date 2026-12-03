package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.quietcomforts.feature.despawn.TidyDespawning;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ArmorItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tidy despawning: armor put on a mob by a dispenser counts as "given", like a picked-up item. */
@Mixin(ArmorItem.class)
abstract class ArmorItemMixin {
	@WrapOperation(method = "dispenseArmor", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;setPersistenceRequired()V"))
	private static void quietcomforts$dispensedEquipment(Mob mob, Operation<Void> original, @Local EquipmentSlot slot) {
		if (!TidyDespawning.enabled()) {
			original.call(mob);
			return;
		}
		TidyDespawning.markPicked(mob, slot);
		if (TidyDespawning.keepsPickupPersistence(mob)) {
			original.call(mob);
		}
	}
}
