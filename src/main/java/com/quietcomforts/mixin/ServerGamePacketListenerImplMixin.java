package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.quietcomforts.feature.HandRestock;
import com.quietcomforts.util.PlayerActions;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Brackets the player's actions. Each "before" runs once the packet is being handled on the server thread (after
 * {@code ensureRunningOnSameThread}, which throws on the network thread first), and each "after" runs when the
 * handler returns.
 * <ul>
 *   <li>{@link PlayerActions}: lets features know a player is acting (Tidy Despawning).</li>
 *   <li>Hand restock: snapshot the hands before, restock after.</li>
 * </ul>
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	@Unique
	private static final String ON_SERVER_THREAD = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";

	@Inject(method = "handleUseItem", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
	private void quietcomforts$beforeUseItem(ServerboundUseItemPacket packet, CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		PlayerActions.enter();
		hands.set(HandRestock.beforeAction(player, false));
	}

	@Inject(method = "handleUseItem", at = @At("RETURN"))
	private void quietcomforts$afterUseItem(ServerboundUseItemPacket packet, CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		HandRestock.afterAction(hands.get());
		PlayerActions.exit();
	}

	@Inject(method = "handleUseItemOn", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
	private void quietcomforts$beforeUseItemOn(ServerboundUseItemOnPacket packet, CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		PlayerActions.enter();
		hands.set(HandRestock.beforeAction(player, false));
	}

	@Inject(method = "handleUseItemOn", at = @At("RETURN"))
	private void quietcomforts$afterUseItemOn(ServerboundUseItemOnPacket packet, CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		HandRestock.afterAction(hands.get());
		PlayerActions.exit();
	}

	@Inject(method = "handleInteract", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
	private void quietcomforts$beforeInteract(ServerboundInteractPacket packet, CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		PlayerActions.enter();
		hands.set(HandRestock.beforeAction(player, false));
	}

	@Inject(method = "handleInteract", at = @At("RETURN"))
	private void quietcomforts$afterInteract(ServerboundInteractPacket packet, CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		HandRestock.afterAction(hands.get());
		PlayerActions.exit();
	}

	@Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
	private void quietcomforts$beforePlayerAction(ServerboundPlayerActionPacket packet, CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		PlayerActions.enter();
		// Only drops and releasing a used item (bow, trident...) can use up a held item; swapping hands must not count.
		switch (packet.getAction()) {
			case DROP_ITEM, DROP_ALL_ITEMS, RELEASE_USE_ITEM -> hands.set(HandRestock.beforeAction(player, false));
			default -> hands.set(null);
		}
	}

	@Inject(method = "handlePlayerAction", at = @At("RETURN"))
	private void quietcomforts$afterPlayerAction(ServerboundPlayerActionPacket packet, CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		HandRestock.afterAction(hands.get());
		PlayerActions.exit();
	}

	/** Menu clicks (e.g. putting a saddle on a horse) count as player actions, but never trigger a restock. */
	@Inject(method = "handleContainerClick", at = @At(value = "INVOKE", target = ON_SERVER_THREAD, shift = At.Shift.AFTER))
	private void quietcomforts$beforeContainerClick(ServerboundContainerClickPacket packet, CallbackInfo ci) {
		PlayerActions.enter();
	}

	@Inject(method = "handleContainerClick", at = @At("RETURN"))
	private void quietcomforts$afterContainerClick(ServerboundContainerClickPacket packet, CallbackInfo ci) {
		PlayerActions.exit();
	}
}
