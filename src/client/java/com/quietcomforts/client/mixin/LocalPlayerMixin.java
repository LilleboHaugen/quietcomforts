package com.quietcomforts.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.quietcomforts.client.feature.SwingThroughGrass;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Predicate;

/** Swing Through Grass: aim through grass and other blocks you can walk through. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	@WrapMethod(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;")
	private static HitResult quietcomforts$pickThroughPlants(Entity camera, double blockRange, double entityRange, float partialTicks, Operation<HitResult> original) {
		return SwingThroughGrass.pick(camera, blockRange, entityRange, partialTicks, original.call(camera, blockRange, entityRange, partialTicks));
	}

	@ModifyArg(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;"))
	private static Predicate<Entity> quietcomforts$aliveOnlyPick(Predicate<Entity> filter) {
		return SwingThroughGrass.filter(filter);
	}

	@ModifyArg(method = "raycastHitResult",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/AttackRange;getClosesetHit(Lnet/minecraft/world/entity/Entity;FLjava/util/function/Predicate;)Lnet/minecraft/world/phys/HitResult;"))
	private Predicate<Entity> quietcomforts$aliveOnlyAttackRange(Predicate<Entity> filter) {
		return SwingThroughGrass.filter(filter);
	}
}
