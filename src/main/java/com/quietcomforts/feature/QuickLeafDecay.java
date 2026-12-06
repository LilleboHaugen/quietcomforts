package com.quietcomforts.feature;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.quietcomforts.config.ConfigManager;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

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
 * <p>Vanilla counts a leaf as attached when a log is within 6 steps through any leaves, so a cut tree whose canopy
 * touches another tree's canopy stays up. On top of that we look for a log only through leaves of the same kind
 * ({@link #heldByOwnTree}): oak leaves next to birch leaves fall once the oak is cut. The kind comes from the block id
 * ({@code x_leaves} goes with {@code x_log}, {@code x_wood}, {@code x_stem} or {@code x_hyphae}), so modded trees work
 * too. Leaves with no matching log name are left to vanilla, and leaves that touch a log directly always stay, so
 * trees built from mixed parts (jungle bushes grow oak leaves on a jungle log) are safe.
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
	/** How far a leaf looks for a log, the same reach as vanilla's distance. */
	private static final int REACH = LeavesBlock.DECAY_DISTANCE - 1;
	private static final String[] LOG_SUFFIXES = {"_log", "_wood", "_stem", "_hyphae"};
	private static final String NO_KIND = "";

	private static final Map<ServerLevel, Long2LongOpenHashMap> DEADLINES = new IdentityHashMap<>();
	private static final Map<ServerLevel, Long2IntOpenHashMap> ATTEMPTS = new IdentityHashMap<>();
	/** Tree kind per leaf block, or {@link #NO_KIND}. Block ids don't change after startup. */
	private static final Map<Block, String> LEAF_KINDS = new ConcurrentHashMap<>();
	private static volatile Set<String> logKinds;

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
		// A leaf that isn't waiting yet notes the rest of its tree, to wake it below.
		LongArrayList sameTree = deadlines.containsKey(key) ? null : new LongArrayList();
		if (!after.is(before.getBlock()) || !isCutOff(level, pos, after, sameTree)) {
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
			if (sameTree != null && !sameTree.isEmpty()) {
				// Cut off by kind only: vanilla's distance didn't change, so nothing would tick the rest of this
				// tree's leaves until their neighbours fall. Let each one check itself now.
				for (int i = 0; i < sameTree.size(); i++) {
					long other = sameTree.getLong(i);
					if (!deadlines.containsKey(other)) {
						BlockPos otherPos = BlockPos.of(other);
						level.scheduleTick(otherPos, level.getBlockState(otherPos).getBlock(), 1);
					}
				}
			}
			return;
		}

		long deadline = deadlines.get(key);
		if (now < deadline) {
			level.scheduleTick(pos, after.getBlock(), (int) (deadline - now));
			return;
		}

		deadlines.remove(key);
		decay(after, level, pos);

		BlockState afterDecay = level.getBlockState(pos);
		if (afterDecay.is(before.getBlock()) && isCutOff(level, pos, afterDecay, null)) {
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

	/**
	 * Decays the leaf exactly like a vanilla random tick (drops included). A leaf cut off by kind still has a low
	 * vanilla distance, so it is handed to its random tick as if it had reached the decay distance.
	 */
	private static void decay(BlockState state, ServerLevel level, BlockPos pos) {
		BlockState decaying = state.hasProperty(BlockStateProperties.DISTANCE)
			? state.setValue(BlockStateProperties.DISTANCE, LeavesBlock.DECAY_DISTANCE)
			: state;
		decaying.randomTick(level, pos, level.getRandom());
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

	/** Whether a natural leaf should decay: vanilla says so, or no log of its own kind holds it up. */
	private static boolean isCutOff(ServerLevel level, BlockPos pos, BlockState state, LongArrayList sameTree) {
		return isDecaying(state) || (canBeCutOff(state) && !heldByOwnTree(level, pos, state, sameTree));
	}

	/** A natural leaf with vanilla's properties that vanilla still counts as attached, and that has a known kind. */
	private static boolean canBeCutOff(BlockState state) {
		return state.is(BlockTags.LEAVES)
			&& hasVanillaDecayProperties(state)
			&& !state.getValue(BlockStateProperties.PERSISTENT)
			&& state.getValue(BlockStateProperties.DISTANCE) < LeavesBlock.DECAY_DISTANCE
			&& !kindOf(state.getBlock()).isEmpty();
	}

	/**
	 * Whether a log is within vanilla's reach of this leaf, going only through leaves of the same kind or of no known
	 * kind. Leaves of another known kind block the way. Any log counts once reached, so leaves that grow on a log of
	 * another name still stay. A position in an unloaded chunk counts as a log, so a leaf at the edge of the loaded
	 * world is never cut off by mistake.
	 *
	 * @param sameTree if not null, receives the natural leaves of the same kind that were passed on the way
	 */
	static boolean heldByOwnTree(ServerLevel level, BlockPos start, BlockState state, LongArrayList sameTree) {
		String kind = kindOf(state.getBlock());
		LongOpenHashSet seen = new LongOpenHashSet();
		seen.add(start.asLong());
		LongArrayList layer = LongArrayList.of(start.asLong());
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int step = 0; step < REACH && !layer.isEmpty(); step++) {
			LongArrayList next = new LongArrayList();
			for (int i = 0; i < layer.size(); i++) {
				long from = layer.getLong(i);
				for (Direction direction : Direction.values()) {
					cursor.set(from).move(direction);
					long at = cursor.asLong();
					if (!seen.add(at)) {
						continue;
					}
					if (!level.isLoaded(cursor)) {
						return true;
					}
					BlockState neighbour = level.getBlockState(cursor);
					if (neighbour.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY)) {
						return true;
					}
					if (step + 1 < REACH && neighbour.is(BlockTags.LEAVES) && neighbour.hasProperty(BlockStateProperties.DISTANCE)) {
						String otherKind = kindOf(neighbour.getBlock());
						if (otherKind.isEmpty() || otherKind.equals(kind)) {
							next.add(at);
							if (sameTree != null && otherKind.equals(kind) && canBeCutOff(neighbour)) {
								sameTree.add(at);
							}
						}
					}
				}
			}
			layer = next;
		}
		return false;
	}

	/** The tree kind of a leaf block: its id without {@code _leaves}, if a log of that name exists. */
	static String kindOf(Block block) {
		return LEAF_KINDS.computeIfAbsent(block, b -> {
			String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
			if (!path.endsWith("_leaves")) {
				return NO_KIND;
			}
			String kind = path.substring(0, path.length() - "_leaves".length());
			return logKinds().contains(kind) ? kind : NO_KIND;
		});
	}

	/** Every name in the block registry that ends in a log suffix, without the suffix or {@code stripped_}. */
	private static Set<String> logKinds() {
		Set<String> kinds = logKinds;
		if (kinds == null) {
			kinds = new HashSet<>();
			for (var id : BuiltInRegistries.BLOCK.keySet()) {
				String path = id.getPath();
				if (path.startsWith("stripped_")) {
					path = path.substring("stripped_".length());
				}
				for (String suffix : LOG_SUFFIXES) {
					if (path.endsWith(suffix) && path.length() > suffix.length()) {
						kinds.add(path.substring(0, path.length() - suffix.length()));
						break;
					}
				}
			}
			logKinds = kinds;
		}
		return kinds;
	}

	private static boolean hasVanillaDecayProperties(BlockState state) {
		return state.hasProperty(BlockStateProperties.DISTANCE) && state.hasProperty(BlockStateProperties.PERSISTENT);
	}
}
