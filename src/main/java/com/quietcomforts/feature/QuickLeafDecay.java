package com.quietcomforts.feature;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.quietcomforts.QuietComforts;
import com.quietcomforts.config.ConfigManager;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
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
 * <p>Each leaf that decays this way pops: players with the mod see it shrink away and burst into leaf particles
 * (drawn on their client, so it keeps its biome colour); players without it get the burst only.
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
	/** Players further away than this see no pop. */
	private static final double POP_RANGE = 48;
	public static final SoundEvent POP_SOUND = SoundEvents.BUBBLE_COLUMN_BUBBLE_POP;
	public static final float POP_VOLUME = 0.35F;
	public static final int POP_PARTICLES = 12;

	private static final Map<ServerLevel, Long2LongOpenHashMap> DEADLINES = new IdentityHashMap<>();
	private static final Map<ServerLevel, Long2IntOpenHashMap> ATTEMPTS = new IdentityHashMap<>();

	private QuickLeafDecay() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(LeafPop.TYPE, LeafPop.CODEC);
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
		if (!afterDecay.is(before.getBlock())) {
			pop(level, pos, after);
		}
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

	/** Tells nearby players a leaf decayed: a pop message for clients with the mod, plain particles and sound otherwise. */
	private static void pop(ServerLevel level, BlockPos pos, BlockState state) {
		double x = pos.getX() + 0.5;
		double y = pos.getY() + 0.5;
		double z = pos.getZ() + 0.5;
		LeafPop message = null;
		for (ServerPlayer player : PlayerLookup.tracking(level, pos)) {
			if (player.distanceToSqr(x, y, z) > POP_RANGE * POP_RANGE) {
				continue;
			}
			if (ServerPlayNetworking.canSend(player, LeafPop.TYPE)) {
				if (message == null) {
					message = new LeafPop(pos.immutable(), Block.getId(state));
				}
				ServerPlayNetworking.send(player, message);
			} else {
				level.sendParticles(player, new BlockParticleOption(ParticleTypes.BLOCK, state), false, false, x, y, z, POP_PARTICLES, 0.25, 0.25, 0.25, 0.05);
				player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(POP_SOUND), SoundSource.BLOCKS,
					x, y, z, POP_VOLUME, popPitch(level.getRandom()), level.getRandom().nextLong()));
			}
		}
	}

	public static float popPitch(RandomSource random) {
		return 1.2F + random.nextFloat() * 0.5F;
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

	/** A leaf at {@code pos} just decayed; the client draws it shrinking away. */
	public record LeafPop(BlockPos pos, int stateId) implements CustomPacketPayload {
		public static final Type<LeafPop> TYPE = new Type<>(Identifier.fromNamespaceAndPath(QuietComforts.MOD_ID, "leaf_pop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, LeafPop> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, LeafPop::pos,
			ByteBufCodecs.VAR_INT, LeafPop::stateId,
			LeafPop::new
		);

		@Override
		public Type<LeafPop> type() {
			return TYPE;
		}
	}
}
