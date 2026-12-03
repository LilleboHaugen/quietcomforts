package com.quietcomforts.feature;

import com.quietcomforts.QuietComforts;
import com.quietcomforts.config.ConfigManager;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Trash Can, server half. A small button in inventory screens: click it holding a stack to delete that stack, click
 * it with an empty hand to take the last one back. The server does every move; the client only asks and shows what
 * the server says is in the can.
 *
 * <p>Lessons taken from older trash-slot designs:
 * <ul>
 * <li>No slot is added to any menu, so slot numbers stay what vanilla and other mods expect.</li>
 * <li>The can holds one stack, only in memory, only while the screen it was used in stays open. Closing the screen,
 * dying or leaving empties it for good, so it can't become hidden storage or survive death.</li>
 * <li>Items tagged {@code quietcomforts:cannot_trash} are refused.</li>
 * </ul>
 */
public final class TrashCan {
	public static final TagKey<Item> CANNOT_TRASH =
		TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(QuietComforts.MOD_ID, "cannot_trash"));

	/** Not persistent and not copied on death: gone when the player object is. */
	private static final AttachmentType<Contents> CONTENTS =
		AttachmentRegistry.create(ResourceLocation.fromNamespaceAndPath(QuietComforts.MOD_ID, "trash_can"));

	/** {@link TrashRequest#slot} meaning "the button": trash the held stack, or take the last one back. */
	public static final int BUTTON = -1;

	private TrashCan() {
	}

	public static void init() {
		PayloadTypeRegistry.playC2S().register(TrashRequest.TYPE, TrashRequest.CODEC);
		PayloadTypeRegistry.playS2C().register(Contents.TYPE, Contents.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TrashRequest.TYPE, (request, context) -> handle(context.player(), request));
	}

	/** Called as a screen closes, including the player's own inventory (whose menu stays open underneath). */
	public static void onContainerClosed(ServerPlayer player) {
		if (player.removeAttached(CONTENTS) != null) {
			ServerPlayNetworking.send(player, new Contents(player.containerMenu.containerId, ItemStack.EMPTY));
		}
	}

	private static void handle(ServerPlayer player, TrashRequest request) {
		if (!ConfigManager.get().trashCan.enabled || player.isSpectator()) {
			return;
		}
		AbstractContainerMenu menu = player.containerMenu;
		if (menu.containerId != request.containerId() || !menu.stillValid(player)) {
			return; // the screen closed or changed before the request arrived
		}
		if (request.slot() == BUTTON) {
			if (!menu.getCarried().isEmpty()) {
				ItemStack carried = menu.getCarried();
				if (trash(player, menu, carried)) {
					menu.setCarried(ItemStack.EMPTY);
				}
			} else {
				takeBack(player, menu);
			}
		} else {
			trashSlot(player, menu, request.slot());
		}
		menu.broadcastChanges();
	}

	/** The trash key: deletes the stack in one of the player's own main inventory or hotbar slots. */
	private static void trashSlot(ServerPlayer player, AbstractContainerMenu menu, int index) {
		if (index < 0 || index >= menu.slots.size()) {
			return;
		}
		Slot slot = menu.getSlot(index);
		if (!isOwnInventorySlot(slot, player.getInventory()) || !slot.hasItem()
			|| !slot.mayPickup(player) || !slot.allowModification(player)) {
			return;
		}
		if (trash(player, menu, slot.getItem())) {
			slot.set(ItemStack.EMPTY);
		}
	}

	/** Main inventory and hotbar only: never armor, the offhand, or another container's slots. */
	public static boolean isOwnInventorySlot(Slot slot, Inventory inventory) {
		return slot.container == inventory && slot.getContainerSlot() < Inventory.INVENTORY_SIZE;
	}

	/** Puts a copy of {@code stack} in the can, replacing what was there. False if it may not be trashed. */
	private static boolean trash(ServerPlayer player, AbstractContainerMenu menu, ItemStack stack) {
		if (stack.isEmpty() || stack.is(CANNOT_TRASH)) {
			return false;
		}
		Contents contents = new Contents(menu.containerId, stack.copy());
		player.setAttached(CONTENTS, contents);
		ServerPlayNetworking.send(player, contents);
		return true;
	}

	private static void takeBack(ServerPlayer player, AbstractContainerMenu menu) {
		Contents contents = player.getAttached(CONTENTS);
		if (contents == null) {
			return;
		}
		player.removeAttached(CONTENTS);
		ServerPlayNetworking.send(player, new Contents(menu.containerId, ItemStack.EMPTY));
		if (contents.containerId() == menu.containerId) {
			menu.setCarried(contents.stack());
		}
	}

	/** Client to server: the button ({@link #BUTTON}) or the trash key over a menu slot index. */
	public record TrashRequest(int containerId, int slot) implements CustomPacketPayload {
		public static final Type<TrashRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(QuietComforts.MOD_ID, "trash_can"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TrashRequest> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, TrashRequest::containerId,
			ByteBufCodecs.VAR_INT, TrashRequest::slot,
			TrashRequest::new);

		@Override
		public Type<TrashRequest> type() {
			return TYPE;
		}
	}

	/** What's in the can, for the screen with {@code containerId}; also sent (empty) when it's emptied. */
	public record Contents(int containerId, ItemStack stack) implements CustomPacketPayload {
		public static final Type<Contents> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(QuietComforts.MOD_ID, "trash_can_contents"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Contents> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Contents::containerId,
			ItemStack.OPTIONAL_STREAM_CODEC, Contents::stack,
			Contents::new);

		@Override
		public Type<Contents> type() {
			return TYPE;
		}
	}
}
