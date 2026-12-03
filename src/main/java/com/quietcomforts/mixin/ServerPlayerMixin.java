package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.quietcomforts.feature.HandRestock;
import com.quietcomforts.feature.TrashCan;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hand restock: finishing eating/drinking counts as an action, and held tools breaking. Trash Can: screens closing. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	@Inject(method = "completeUsingItem", at = @At("HEAD"))
	private void quietcomforts$beforeFinishUsing(CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		hands.set(HandRestock.beforeAction((ServerPlayer) (Object) this));
	}

	@Inject(method = "completeUsingItem", at = @At("RETURN"))
	private void quietcomforts$afterFinishUsing(CallbackInfo ci, @Share("hands") LocalRef<HandRestock.Snapshot> hands) {
		HandRestock.afterAction(hands.get());
	}

	@Inject(method = "onEquippedItemBroken", at = @At("TAIL"))
	private void quietcomforts$toolBroken(Item item, EquipmentSlot slot, CallbackInfo ci) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		ItemStack brokenItem = new ItemStack(item);
		if (slot == EquipmentSlot.MAINHAND) {
			HandRestock.onToolBroken(player, brokenItem, InteractionHand.MAIN_HAND);
		} else if (slot == EquipmentSlot.OFFHAND) {
			HandRestock.onToolBroken(player, brokenItem, InteractionHand.OFF_HAND);
		}
	}

	@Inject(method = "doCloseContainer", at = @At("HEAD"))
	private void quietcomforts$emptyTrashCan(CallbackInfo ci) {
		TrashCan.onContainerClosed((ServerPlayer) (Object) this);
	}
}
