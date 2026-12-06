package com.quietcomforts.feature;

import com.quietcomforts.QuietComforts;
import com.quietcomforts.config.ConfigManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Fuel Slot First: shift-clicking a fuel into a furnace, smoker or blast furnace fills the fuel slot even when the item
 * also has a recipe there (which vanilla checks first, so it would land in the input slot).
 *
 * <p>Only items in {@code quietcomforts:fuel_slot_first} are affected; otherwise logs and other fuels that are also
 * smelted would stop going into the input slot. When the fuel slot can't take the item, vanilla's order applies.
 */
public final class FuelSlotFirst {
	public static final TagKey<Item> FUEL_SLOT_FIRST =
		TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(QuietComforts.MOD_ID, "fuel_slot_first"));

	private FuelSlotFirst() {
	}

	/** Whether a shift-clicked stack should skip the input slot and go to {@code fuelSlot} instead. */
	public static boolean prefersFuelSlot(ItemStack stack, boolean isFuel, Slot fuelSlot) {
		if (!ConfigManager.get().fuelSlotFirst.enabled || !isFuel || !stack.is(FUEL_SLOT_FIRST)) {
			return false;
		}
		ItemStack inSlot = fuelSlot.getItem();
		if (inSlot.isEmpty()) {
			return fuelSlot.mayPlace(stack);
		}
		return ItemStack.isSameItemSameComponents(inSlot, stack) && inSlot.getCount() < fuelSlot.getMaxStackSize(inSlot);
	}
}
