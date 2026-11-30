package com.quietcomforts.feature;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseRemainder;
import org.jspecify.annotations.Nullable;

/**
 * Hand Restock: we look at the player's hands right before and right after the server handles one of their actions
 * (use item, use item on a block, interact with an entity, drop or release an item, finish eating/drinking) and when a
 * held tool breaks outside such an action. If the action used up the last item in a hand, the same item moves in from
 * the inventory. Moving items around in an inventory screen is never an "action" here, so throwing items out of a menu
 * can't pull something into your hand.
 */
public final class HandRestock {
	/** The player whose action the server is handling right now (actions are handled one at a time on the server thread). */
	private static @Nullable ServerPlayer playerInAction;

	/** What was in the player's hands before an action. */
	public record Snapshot(ServerPlayer player, ItemStack mainHand, ItemStack offHand, int selectedSlot, boolean drop, @Nullable ServerPlayer previous) {
	}

	private HandRestock() {
	}

	public static void init() {
		// Safety net: an action that threw an exception never reached afterAction.
		ServerTickEvents.END_SERVER_TICK.register(server -> playerInAction = null);
	}

	/** Called when the server starts handling one of the player's actions. Pair every call with {@link #afterAction}. */
	public static @Nullable Snapshot beforeAction(ServerPlayer player, boolean drop) {
		if (!appliesTo(player)) {
			return null;
		}
		ItemStack main = player.getMainHandItem();
		ItemStack off = player.getOffhandItem();
		Snapshot snapshot = new Snapshot(player,
			main.getCount() == 1 ? main.copy() : ItemStack.EMPTY, // only a last item can be "used up"
			off.getCount() == 1 ? off.copy() : ItemStack.EMPTY,
			player.getInventory().getSelectedSlot(),
			drop,
			playerInAction);
		playerInAction = player;
		return snapshot;
	}

	public static void afterAction(@Nullable Snapshot before) {
		if (before == null) {
			return;
		}
		playerInAction = before.previous();
		ServerPlayer player = before.player();
		if (!appliesTo(player)) {
			return;
		}
		if (player.getInventory().getSelectedSlot() == before.selectedSlot()) {
			restock(player, InteractionHand.MAIN_HAND, before.mainHand());
		}
		if (!before.drop()) {
			restock(player, InteractionHand.OFF_HAND, before.offHand());
		}
	}

	/**
	 * A held tool or weapon broke. Inside an action the restock waits for {@link #afterAction}, because vanilla may
	 * still put something into the hand afterwards (a broken carrot on a stick becomes a fishing rod). Outside an
	 * action (a shield breaking from a hit) the hand is restocked right away.
	 */
	public static void onToolBroken(ServerPlayer player, ItemStack broken, InteractionHand hand) {
		if (playerInAction != player && appliesTo(player)) {
			restock(player, hand, broken);
		}
	}

	private static boolean appliesTo(ServerPlayer player) {
		return ConfigManager.get().handRestock.enabled
			&& !player.isCreative()
			&& !player.isSpectator()
			&& player.level().getServer().getPlayerList().getPlayer(player.getUUID()) == player; // no fake players
	}

	private static void restock(ServerPlayer player, InteractionHand hand, ItemStack used) {
		QcConfig.HandRestock config = ConfigManager.get().handRestock;
		if (used.isEmpty() || used.isDamageableItem() && !config.toolsAndWeapons) {
			return;
		}
		ItemStack now = player.getItemInHand(hand);
		if (!now.isEmpty() && !isLeftoverOf(now, used)) {
			return; // not used up, or turned into something that isn't a leftover (e.g. armor swapped into the hand)
		}
		Inventory inventory = player.getInventory();
		int slot = findReplacement(inventory, used, config.fromHotbar);
		if (slot < 0) {
			return;
		}
		ItemStack leftover = now.copy();
		ItemStack replacement = inventory.getItem(slot);
		inventory.setItem(slot, ItemStack.EMPTY);
		player.setItemInHand(hand, replacement);
		if (!leftover.isEmpty()) {
			inventory.placeItemBackInInventory(leftover, Prediction.SERVER_ONLY); // drops it if the inventory is full
		}
	}

	/**
	 * Whether {@code now} is what's left after using up {@code used}: an emptied container (bucket, bottle, bowl),
	 * a filled container (water bucket, potion from a bottle), the item's declared use remainder, or what a tool turned
	 * into when it broke (a carrot on a stick becomes a fishing rod). Anything else, like the old chestplate swapped
	 * into the hand when equipping armor, or a filled map, is not a leftover and means "don't restock".
	 */
	private static boolean isLeftoverOf(ItemStack now, ItemStack used) {
		if (now.is(used.getItem())) {
			return false;
		}
		if (used.isDamageableItem() || now.is(Items.BUCKET) || now.is(Items.GLASS_BOTTLE) || now.is(Items.BOWL)
			|| used.is(Items.BUCKET) || used.is(Items.GLASS_BOTTLE)) {
			return true;
		}
		UseRemainder remainder = used.get(DataComponents.USE_REMAINDER);
		return remainder != null && now.is(remainder.convertInto().item());
	}

	/** Main inventory first (bottom-right to top-left), then other hotbar slots if allowed. */
	private static int findReplacement(Inventory inventory, ItemStack used, boolean fromHotbar) {
		for (int slot = Inventory.INVENTORY_SIZE - 1; slot >= Inventory.getSelectionSize(); slot--) {
			if (isReplacement(inventory.getItem(slot), used)) {
				return slot;
			}
		}
		if (fromHotbar) {
			for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
				if (slot != inventory.getSelectedSlot() && isReplacement(inventory.getItem(slot), used)) {
					return slot;
				}
			}
		}
		return -1;
	}

	/** Tools match by item (their damage differs); everything else must be the exact same item, components included. */
	private static boolean isReplacement(ItemStack candidate, ItemStack used) {
		if (candidate.isEmpty()) {
			return false;
		}
		return used.isDamageableItem() ? candidate.is(used.getItem()) : ItemStack.isSameItemSameComponents(candidate, used);
	}
}
