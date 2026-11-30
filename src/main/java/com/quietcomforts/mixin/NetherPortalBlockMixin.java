package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.quietcomforts.feature.PortalMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.portal.PortalForcer;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Portal memory: go back out of the same portal you came in through. */
@Mixin(NetherPortalBlock.class)
abstract class NetherPortalBlockMixin {
	/** Vanilla's portal search (up to 128 blocks in the Overworld) only runs when we don't already know the answer. */
	@WrapOperation(method = "getExitPortal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/portal/PortalForcer;findClosestPortalPosition(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/level/border/WorldBorder;)Ljava/util/Optional;"))
	private Optional<BlockPos> quietcomforts$useReturnPortal(PortalForcer forcer, BlockPos approximateExit, boolean toNether, WorldBorder border,
		Operation<Optional<BlockPos>> original, ServerLevel newLevel, Entity entity, BlockPos portalEntryPos) {
		BlockPos remembered = PortalMemory.findReturnPortal(entity, portalEntryPos, newLevel);
		return remembered != null ? Optional.of(remembered) : original.call(forcer, approximateExit, toNether, border);
	}

	@Inject(method = "getDimensionTransitionFromExit", at = @At("HEAD"))
	private static void quietcomforts$rememberPortal(Entity entity, BlockPos portalEntryPos, BlockUtil.FoundRectangle exitPortal, ServerLevel newLevel,
		TeleportTransition.PostTeleportTransition post, CallbackInfoReturnable<TeleportTransition> cir) {
		PortalMemory.prepare(entity, portalEntryPos, exitPortal.minCorner, newLevel);
	}
}
