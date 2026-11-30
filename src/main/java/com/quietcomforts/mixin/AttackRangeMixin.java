package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Either;
import com.quietcomforts.config.ConfigManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;
import java.util.function.Predicate;

/**
 * Swing Through Grass for items with their own attack range (spears): on the client, first look for entities with a ray that
 * passes through walk-through blocks; if none is found, fall back to vanilla's search so grass can still be hit.
 * (This lives in common code because {@link AttackRange} does; it only acts on the client's own player.)
 */
@Mixin(AttackRange.class)
abstract class AttackRangeMixin {
	@WrapOperation(method = "getClosesetHit", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitEntitiesAlong(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/component/AttackRange;Ljava/util/function/Predicate;Lnet/minecraft/world/level/ClipContext$Block;)Lcom/mojang/datafixers/util/Either;"))
	private Either<BlockHitResult, Collection<EntityHitResult>> quietcomforts$throughPlants(Entity attacker, AttackRange range, Predicate<Entity> matching,
		ClipContext.Block blockMode, Operation<Either<BlockHitResult, Collection<EntityHitResult>>> original) {
		if (attacker instanceof Player && attacker.level().isClientSide() && ConfigManager.get().swingThroughGrass.enabled) {
			Either<BlockHitResult, Collection<EntityHitResult>> throughPlants = original.call(attacker, range, matching, ClipContext.Block.COLLIDER);
			if (throughPlants.right().filter(targets -> !targets.isEmpty()).isPresent()) {
				return throughPlants;
			}
		}
		return original.call(attacker, range, matching, blockMode);
	}
}
