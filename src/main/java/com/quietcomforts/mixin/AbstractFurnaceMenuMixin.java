package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.quietcomforts.feature.FuelSlotFirst;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fuel Slot First: while shift-clicking, an item that should go to the fuel slot is reported as "can't smelt", so
 * vanilla's next check (is it fuel?) moves it to the fuel slot. Nothing else about quick-moving changes.
 */
@Mixin(AbstractFurnaceMenu.class)
abstract class AbstractFurnaceMenuMixin {
	@Shadow
	protected abstract boolean isFuel(ItemStack stack);

	@WrapOperation(
		method = "quickMoveStack",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AbstractFurnaceMenu;canSmelt(Lnet/minecraft/world/item/ItemStack;)Z")
	)
	private boolean quietcomforts$fuelSlotFirst(AbstractFurnaceMenu menu, ItemStack stack, Operation<Boolean> original) {
		if (FuelSlotFirst.prefersFuelSlot(stack, isFuel(stack), menu.getSlot(1))) {
			return false;
		}
		return original.call(menu, stack);
	}
}
