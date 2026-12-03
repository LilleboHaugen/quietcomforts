package com.quietcomforts.feature;

import com.quietcomforts.QuietComforts;
import com.quietcomforts.config.ConfigManager;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Inventory Sorting, server half. The client works out the order (it knows the player's language and the creative
 * tabs) and sends the slots of one section in that order; the server checks the request, merges partial stacks and
 * puts everything back, filling the section's slots from the top.
 *
 * <p>Safety rules, so nothing can be lost or end up somewhere it isn't allowed:
 * <ul>
 * <li>A section is the slots of one container that accept an ordinary item. Crafting grids, result slots, armor,
 * offhand and filtered slots (fuel, potions, ...) are never part of one.</li>
 * <li>Every stack must be one the slot allows taking, and no larger than a normal stack. Storage that holds
 * oversized stacks is left alone rather than risk shrinking them.</li>
 * <li>The new layout is checked against every slot's rules before anything moves; if one fails, nothing changes.</li>
 * </ul>
 */
public final class InventorySorting {
	/** Fewer slots than this (anvil inputs, a furnace) isn't storage worth sorting. A hopper has five. */
	public static final int MIN_SLOTS = 5;
	/** Largest request the packet carries; bigger modded storage is simply not sortable. */
	public static final int MAX_SLOTS = 1024;

	private InventorySorting() {
	}

	public static void init() {
		PayloadTypeRegistry.playC2S().register(SortRequest.TYPE, SortRequest.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SortRequest.TYPE, (request, context) -> sort(context.player(), request));
	}

	/**
	 * The slots of {@code container} that get sorted together, in menu order; empty if it isn't sortable. For the
	 * player's own inventory that's the 27 main slots, plus the hotbar when asked.
	 */
	public static List<Slot> section(AbstractContainerMenu menu, Container container, boolean includeHotbar) {
		if (container instanceof CraftingContainer || container instanceof ResultContainer) {
			return List.of();
		}
		boolean playerInventory = container instanceof Inventory;
		ItemStack probe = new ItemStack(Items.COBBLESTONE);
		List<Slot> slots = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (slot.container != container) {
				continue;
			}
			if (playerInventory) {
				int index = slot.getContainerSlot();
				if (index >= Inventory.INVENTORY_SIZE || index < Inventory.getSelectionSize() && !includeHotbar) {
					continue;
				}
			}
			if (slot.mayPlace(probe)) {
				slots.add(slot);
			}
		}
		return slots.size() >= MIN_SLOTS && slots.size() <= MAX_SLOTS ? slots : List.of();
	}

	private static void sort(ServerPlayer player, SortRequest request) {
		if (!ConfigManager.get().inventorySorting.enabled || player.isSpectator()) {
			return;
		}
		AbstractContainerMenu menu = player.containerMenu;
		if (menu.containerId != request.containerId() || !menu.stillValid(player)) {
			return; // the screen closed or changed before the request arrived
		}
		List<Slot> order = checkedSlots(menu, request.slots());
		if (order != null) {
			sortSlots(player, menu, order);
		}
	}

	/** The requested slots, or null unless they are exactly a subset of one sortable section, each listed once. */
	private static List<Slot> checkedSlots(AbstractContainerMenu menu, List<Integer> indices) {
		if (indices.size() < MIN_SLOTS || indices.size() > menu.slots.size()) {
			return null;
		}
		List<Slot> slots = new ArrayList<>(indices.size());
		for (int index : indices) {
			if (index < 0 || index >= menu.slots.size()) {
				return null;
			}
			slots.add(menu.getSlot(index));
		}
		Set<Slot> allowed = Collections.newSetFromMap(new IdentityHashMap<>());
		allowed.addAll(section(menu, slots.getFirst().container, true));
		for (Slot slot : slots) {
			if (!allowed.remove(slot)) {
				return null; // not in the section, or listed twice
			}
		}
		return slots;
	}

	private static void sortSlots(Player player, AbstractContainerMenu menu, List<Slot> order) {
		List<ItemStack> sorted = new ArrayList<>();
		for (Slot slot : order) {
			if (!slot.allowModification(player)) {
				return;
			}
			ItemStack stack = slot.getItem();
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.getCount() > stack.getMaxStackSize() || !slot.mayPickup(player)) {
				return;
			}
			merge(sorted, stack.copy());
		}

		List<Slot> targets = new ArrayList<>(order);
		targets.sort(Comparator.comparingInt(slot -> slot.index));
		if (sorted.size() > targets.size()) {
			QuietComforts.LOGGER.warn("Inventory sorting produced more stacks than slots; skipped");
			return;
		}
		boolean changed = false;
		for (int i = 0; i < targets.size(); i++) {
			Slot target = targets.get(i);
			ItemStack stack = i < sorted.size() ? sorted.get(i) : ItemStack.EMPTY;
			if (!stack.isEmpty() && (!target.mayPlace(stack) || stack.getCount() > target.getMaxStackSize(stack))) {
				return; // the new layout would break a slot's rules: leave everything as it was
			}
			changed |= !ItemStack.matches(stack, target.getItem());
		}
		if (!changed) {
			return;
		}
		for (int i = 0; i < targets.size(); i++) {
			targets.get(i).set(i < sorted.size() ? sorted.get(i) : ItemStack.EMPTY);
		}
		menu.broadcastChanges();
	}

	/** Tops up earlier partial stacks of the same item first, so full stacks come before the leftover. */
	private static void merge(List<ItemStack> sorted, ItemStack stack) {
		for (ItemStack existing : sorted) {
			if (existing.getCount() < existing.getMaxStackSize() && ItemStack.isSameItemSameComponents(existing, stack)) {
				int moved = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
				existing.grow(moved);
				stack.shrink(moved);
				if (stack.isEmpty()) {
					return;
				}
			}
		}
		sorted.add(stack);
	}

	/** Menu slot indices of one section, in the order their items should end up. */
	public record SortRequest(int containerId, List<Integer> slots) implements CustomPacketPayload {
		public static final Type<SortRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(QuietComforts.MOD_ID, "sort_inventory"));
		public static final StreamCodec<ByteBuf, SortRequest> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SortRequest::containerId,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_SLOTS)), SortRequest::slots,
			SortRequest::new);

		@Override
		public Type<SortRequest> type() {
			return TYPE;
		}
	}
}
