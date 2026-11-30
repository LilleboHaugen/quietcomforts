package com.quietcomforts.client.feature;

import com.mojang.blaze3d.platform.InputConstants;
import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.feature.TrashCan;
import com.quietcomforts.feature.TrashCan.Contents;
import com.quietcomforts.feature.TrashCan.TrashRequest;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Trash Can, client half: the button's clicks, the optional trash key, and what the server says is in the can. Nothing
 * is moved or deleted here; that's all {@link TrashCan} on the server.
 */
public final class TrashCanClient {
	/** Unbound by default, so nothing gets deleted by a stray key press until the player chooses a key. */
	public static final KeyMapping TRASH_KEY = new KeyMapping("key.quietcomforts.trash_item",
		InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), KeyMapping.Category.INVENTORY);

	private static @Nullable Contents contents;

	private TrashCanClient() {
	}

	public static void init() {
		KeyMappingHelper.registerKeyMapping(TRASH_KEY);
		ClientPlayNetworking.registerGlobalReceiver(Contents.TYPE, (payload, context) ->
			contents = payload.stack().isEmpty() ? null : payload);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> contents = null);
	}

	/** Whether this screen gets the trash can. Needs the mod on the server; creative has its own delete slot. */
	public static boolean available(AbstractContainerScreen<?> screen) {
		LocalPlayer player = Minecraft.getInstance().player;
		return ConfigManager.get().trashCan.enabled
			&& !(screen instanceof CreativeModeInventoryScreen)
			&& player != null && !player.isSpectator()
			&& ClientPlayNetworking.canSend(TrashRequest.TYPE);
	}

	/** What's in the can for this screen, as the server last said; empty if nothing. */
	public static ItemStack contents(AbstractContainerMenu menu) {
		Contents current = contents;
		return current != null && current.containerId() == menu.containerId ? current.stack() : ItemStack.EMPTY;
	}

	public static void click(AbstractContainerMenu menu) {
		if (!menu.getCarried().isEmpty() || !contents(menu).isEmpty()) {
			ClientPlayNetworking.send(new TrashRequest(menu.containerId, TrashCan.BUTTON));
		}
	}

	/** The trash key over one of the player's own main inventory or hotbar slots. Returns whether it was used. */
	public static boolean trashFromKey(AbstractContainerMenu menu, @Nullable Slot hovered) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (hovered == null || !hovered.hasItem() || !TrashCan.isOwnInventorySlot(hovered, player.getInventory())) {
			return false;
		}
		ClientPlayNetworking.send(new TrashRequest(menu.containerId, hovered.index));
		return true;
	}

	public static Component tooltip(AbstractContainerMenu menu) {
		ItemStack stack = contents(menu);
		if (stack.isEmpty()) {
			return Component.translatable("quietcomforts.trash_can.tooltip.empty");
		}
		return Component.translatable("quietcomforts.trash_can.tooltip.holding", stack.getCount(), stack.getHoverName());
	}
}
