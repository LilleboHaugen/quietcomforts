package com.quietcomforts.feature;

import com.quietcomforts.mixin.ExperienceOrbAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Merge XP Orbs: orbs merge whatever their value, and a merged orb simply carries the total XP in vanilla's own
 * value field with {@code count} kept at 1. That keeps every orb valid vanilla data, so turning the feature off (or
 * removing the mod) never changes how much XP an orb is worth. Vanilla already picks the orb's sprite size from its
 * value, so big orbs still look big. Orbs are collected the moment a player touches them.
 *
 * <p>Vanilla saves an orb's value as a {@code short}, so an orb stops taking in more at {@link #MAX_VALUE};
 * nearby orbs then simply start a new one.
 */
public final class XpOrbMerging {
	/** The largest value vanilla can save for an orb ({@code ExperienceOrb.addAdditionalSaveData} writes a short). */
	public static final int MAX_VALUE = Short.MAX_VALUE;

	private XpOrbMerging() {
	}

	/** Total XP an orb holds, counting vanilla-merged orbs ({@code count > 1}) too. */
	public static long total(ExperienceOrb orb) {
		return (long) orb.getValue() * ((ExperienceOrbAccessor) orb).quietcomforts$getCount();
	}

	/** Whether two orbs can become one clump that still saves correctly. */
	public static boolean canMerge(ExperienceOrb target, ExperienceOrb other) {
		return target != other && !other.isRemoved() && total(target) + total(other) <= MAX_VALUE;
	}

	/** Merges {@code other} into {@code target}. Callers check {@link #canMerge} first. */
	public static void merge(ExperienceOrb target, ExperienceOrb other) {
		long sum = total(target) + total(other);
		if (sum > MAX_VALUE) {
			return;
		}
		ExperienceOrbAccessor accessor = (ExperienceOrbAccessor) target;
		accessor.quietcomforts$setValue((int) sum);
		accessor.quietcomforts$setCount(1);
		accessor.quietcomforts$setAge(Math.min(accessor.quietcomforts$getAge(), ((ExperienceOrbAccessor) other).quietcomforts$getAge()));
		other.discard();
	}

	/** Replaces vanilla's "add to a nearby orb of the same value" when new XP is awarded. */
	public static boolean tryMergeToExisting(ServerLevel level, Vec3 pos, int value) {
		List<ExperienceOrb> orbs = level.getEntities(EntityTypeTest.forClass(ExperienceOrb.class), AABB.ofSize(pos, 1.0, 1.0, 1.0),
			orb -> !orb.isRemoved() && total(orb) + value <= MAX_VALUE);
		if (orbs.isEmpty()) {
			return false;
		}
		ExperienceOrb orb = orbs.getFirst();
		ExperienceOrbAccessor accessor = (ExperienceOrbAccessor) orb;
		accessor.quietcomforts$setValue((int) (total(orb) + value));
		accessor.quietcomforts$setCount(1);
		accessor.quietcomforts$setAge(0);
		return true;
	}

	/**
	 * Instant pickup of the whole orb. Mending is applied once with the full amount; vanilla's repair already
	 * spreads leftover XP across further damaged items, so with vanilla Mending this matches repairing orb by orb.
	 * (Data-pack enchantments with a non-whole repair multiplier can round slightly differently.)
	 */
	public static void pickUp(ExperienceOrb orb, ServerPlayer player) {
		player.take(orb, 1);
		int amount = (int) Math.min(total(orb), Integer.MAX_VALUE);
		int remaining = amount > 0 ? ((ExperienceOrbAccessor) orb).quietcomforts$repairPlayerItems(player, amount) : 0;
		if (remaining > 0) {
			player.giveExperiencePoints(remaining);
		}
		orb.discard();
	}
}
