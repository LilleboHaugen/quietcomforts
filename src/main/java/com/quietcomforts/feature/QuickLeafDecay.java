package com.quietcomforts.feature;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.quietcomforts.config.ConfigManager;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Quick Leaf Decay: leaves cut off from their tree disappear within about a second, built on vanilla's own
 * scheduled block ticks (which are already saved with the chunk).
 *
 * <p>When a leaf's scheduled distance update leaves it disconnected (it starts "decaying"), we note a decay time a
 * short random delay ahead and schedule a block tick for then. Neighbouring leaves often schedule 1-tick updates on
 * each other while a tree falls apart, so a tick can arrive early: vanilla runs its distance update, and if the leaf
 * is still disconnected but not yet due, we schedule another tick for the remaining time. When a tick arrives at or
 * after the decay time and the leaf is still disconnected, it decays exactly like a vanilla random-tick decay
 * (drops included). A leaf that gets reconnected (a log placed next to it) just forgets its decay time.
 *
 * <p>Decay times live in memory only. After a restart the saved vanilla tick still fires and simply starts a new
 * delay, so nothing is lost and nothing extra is written to chunk files.
 */
public final class QuickLeafDecay {
	/** Each leaf picks a random delay in this range (ticks), so a canopy crumbles instead of vanishing at once. */
	private static final int MIN_DELAY = 5;
	private static final int MAX_DELAY = 20;
	private static final int MAX_ATTEMPTS = 5;
	private static final int PRUNE_SIZE = 4096;
	private static final int PRUNE_AGE = 1200;

	private static final Map<ServerLevel, Long2LongOpenHashMap> DEADLINES = new IdentityHashMap<>();
	private static final Map<ServerLevel, Long2IntOpenHashMap> ATTEMPTS = new IdentityHashMap<>();

	private QuickLeafDecay() {
	}

	public static void init() {
		ServerLevelEvents.UNLOAD.register((server, level) -> {
			DEADLINES.remove(level);
			ATTEMPTS.remove(level);
		});
	}

	public static boolean enabled() {
		return ConfigManager.get().quickLeafDecay.enabled;
	}

	/** Runs a scheduled block tick for a leaf block, adding the quick-decay behaviour around it. */
	public static void tickLeaves(BlockState before, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> vanillaTick) {
		boolean wasDecaying = isDecaying(before);
		vanillaTick.call(before, level, pos, random);

		BlockState after = level.getBlockState(pos);
		long key = pos.asLong();
		Long2LongOpenHashMap deadlines = DEADLINES.computeIfAbsent(level, l -> new Long2LongOpenHashMap());
		if (!isDecaying(after) || !after.is(before.getBlock())) {
			forget(level, deadlines, key);
			return;
		}

		long now = level.getGameTime();
		if (!deadlines.containsKey(key)) {
			// Newly disconnected, or already disconnected when we first see it (world generation, after a restart).
			// Leaves without the vanilla properties are only trusted on the transition, so always-ticking modded
			// leaves (fruit trees) aren't forced to random-tick on every neighbour update.
			if (!wasDecaying || hasVanillaDecayProperties(after)) {
				startDelay(level, deadlines, pos, after, now);
			}
			return;
		}

		long deadline = deadlines.get(key);
		if (now < deadline) {
			level.scheduleTick(pos, after.getBlock(), (int) (deadline - now));
			return;
		}

		deadlines.remove(key);
		after.randomTick(level, pos, level.getRandom());

		BlockState afterDecay = level.getBlockState(pos);
		if (isDecaying(afterDecay) && afterDecay.is(before.getBlock())) {
			// The block's random tick didn't remove it (some modded leaves only decay by chance): try again, a few times.
			Long2IntOpenHashMap attempts = ATTEMPTS.computeIfAbsent(level, l -> new Long2IntOpenHashMap());
			if (attempts.addTo(key, 1) + 1 < MAX_ATTEMPTS) {
				startDelay(level, deadlines, pos, afterDecay, now);
			} else {
				attempts.remove(key);
			}
		} else {
			forget(level, deadlines, key);
		}
	}

	private static void startDelay(ServerLevel level, Long2LongOpenHashMap deadlines, BlockPos pos, BlockState state, long now) {
		int delay = MIN_DELAY + level.getRandom().nextInt(MAX_DELAY - MIN_DELAY + 1);
		if (deadlines.size() >= PRUNE_SIZE) {
			// Leaves broken by players never tick again; drop their long-expired entries.
			deadlines.long2LongEntrySet().removeIf(entry -> entry.getLongValue() < now - PRUNE_AGE);
		}
		deadlines.put(pos.asLong(), now + delay);
		level.scheduleTick(pos, state.getBlock(), delay);
	}

	private static void forget(ServerLevel level, Long2LongOpenHashMap deadlines, long key) {
		deadlines.remove(key);
		Long2IntOpenHashMap attempts = ATTEMPTS.get(level);
		if (attempts != null) {
			attempts.remove(key);
		}
	}

	/**
	 * A disconnected, natural leaf: any block in {@code #minecraft:leaves} that random-ticks (vanilla leaves only
	 * random-tick while decaying). For leaves with vanilla's distance/persistent properties those must also say
	 * "decaying", which keeps always-ticking modded leaves out.
	 */
	public static boolean isDecaying(BlockState state) {
		if (!state.is(BlockTags.LEAVES) || !state.isRandomlyTicking()) {
			return false;
		}
		if (state.hasProperty(BlockStateProperties.PERSISTENT) && state.getValue(BlockStateProperties.PERSISTENT)) {
			return false;
		}
		return !state.hasProperty(BlockStateProperties.DISTANCE) || state.getValue(BlockStateProperties.DISTANCE) == LeavesBlock.DECAY_DISTANCE;
	}

	private static boolean hasVanillaDecayProperties(BlockState state) {
		return state.hasProperty(BlockStateProperties.DISTANCE) && state.hasProperty(BlockStateProperties.PERSISTENT);
	}
}
