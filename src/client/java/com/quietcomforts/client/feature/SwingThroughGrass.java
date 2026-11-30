package com.quietcomforts.client.feature;

import com.quietcomforts.client.mixin.MultiPlayerGameModeAccessor;
import com.quietcomforts.config.ConfigManager;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/**
 * Swing Through Grass: if vanilla's crosshair pick didn't find an entity, look again with a ray that only stops at
 * blocks you'd bump into (grass, flowers, torches and the like are skipped). If an entity is found within reach,
 * target it; otherwise keep vanilla's result (the grass, or nothing), so you still break the grass when nothing is
 * behind it. Mobs already playing their death animation are never targeted, so they don't soak up hits. Items with
 * their own attack range (spears) get the same treatment in {@code AttackRangeMixin}.
 */
public final class SwingThroughGrass {
	private SwingThroughGrass() {
	}

	public static boolean enabled() {
		return ConfigManager.get().swingThroughGrass.enabled;
	}

	public static void init() {
		// Hitting a living mob through grass: wait the normal 5 block-breaking ticks afterwards. Otherwise the grass
		// behind a mob that just died is broken on the very next tick, because it becomes the new target while
		// vanilla's break delay was never set. Fabric fires this on the client only for real attacks.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			Minecraft minecraft = Minecraft.getInstance();
			if (level.isClientSide() && enabled() && entity.isAlive() && minecraft.gameMode != null) {
				((MultiPlayerGameModeAccessor) minecraft.gameMode).quietcomforts$setDestroyDelay(5);
			}
			return InteractionResult.PASS;
		});
	}

	public static HitResult pick(Entity camera, double blockRange, double entityRange, float partialTicks, HitResult vanilla) {
		if (!enabled() || vanilla.getType() == HitResult.Type.ENTITY) {
			return vanilla;
		}
		double maxRange = Math.max(blockRange, entityRange);
		Vec3 from = camera.getEyePosition(partialTicks);
		Vec3 direction = camera.getViewVector(partialTicks);
		Vec3 to = from.add(direction.scale(maxRange));
		BlockHitResult solidHit = camera.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, camera));
		double limitSq = solidHit.getType() == HitResult.Type.MISS ? maxRange * maxRange : solidHit.getLocation().distanceToSqr(from);
		if (limitSq <= vanilla.getLocation().distanceToSqr(from) + 1.0E-7) {
			return vanilla; // nothing walk-through was in the way, so vanilla already searched this far for entities
		}
		double limit = Math.sqrt(limitSq);
		Vec3 end = from.add(direction.scale(limit));
		AABB searchBox = camera.getBoundingBox().expandTowards(direction.scale(limit)).inflate(1.0);
		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(camera, from, end, searchBox, filter(EntitySelector.CAN_BE_PICKED), limitSq);
		if (entityHit != null && entityHit.getLocation().closerThan(from, entityRange)) {
			return entityHit;
		}
		return vanilla;
	}

	/** Dying mobs playing their death animation are skipped while the feature is on. */
	public static Predicate<Entity> filter(Predicate<Entity> filter) {
		return enabled() ? filter.and(Entity::isAlive) : filter;
	}
}
