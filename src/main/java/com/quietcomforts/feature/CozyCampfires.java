package com.quietcomforts.feature;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Cozy Campfires: standing near a lit campfire (normal or soul) gives Regeneration I, topped up while you stay
 * and gone a few seconds after you leave, so the effect icon shows whether you're within the campfire's warmth.
 * Every couple of seconds each player looks for campfires in the chunks around them (campfires are block entities, so
 * this is a cheap lookup) and the nearest one counts. Friendly mobs around it can heal too.
 */
public final class CozyCampfires {
	private static final int CHECK_EVERY_TICKS = 40;
	/**
	 * A short effect, topped up every check while you stay: the effect (and its icon) ends within a few seconds of
	 * walking away instead of lingering for a minute.
	 */
	private static final int EFFECT_TICKS = 4 * 20;

	private CozyCampfires() {
	}

	public static void init() {
		ServerTickEvents.END_WORLD_TICK.register(CozyCampfires::tick);
	}

	private static void tick(ServerLevel level) {
		QcConfig.CozyCampfires config = ConfigManager.get().cozyCampfires;
		if (!config.enabled) {
			return;
		}
		Set<BlockPos> campfiresDone = new HashSet<>(); // mobs around each campfire are handled once per tick, not once per player
		for (ServerPlayer player : level.players()) {
			if (player.tickCount % CHECK_EVERY_TICKS == 0 && !player.isSpectator()) {
				BlockPos campfire = nearestCampfire(level, player.position(), config.radius);
				if (campfire != null) {
					warm(player, config);
					if (config.healAnimals && campfiresDone.add(campfire)) {
						warmAnimals(level, campfire, config);
					}
				}
			}
		}
	}

	private static @Nullable BlockPos nearestCampfire(ServerLevel level, Vec3 pos, int radius) {
		BlockPos nearest = null;
		double best = (double) radius * radius;
		int minX = SectionPos.blockToSectionCoord(pos.x - radius);
		int maxX = SectionPos.blockToSectionCoord(pos.x + radius);
		int minZ = SectionPos.blockToSectionCoord(pos.z - radius);
		int maxZ = SectionPos.blockToSectionCoord(pos.z + radius);
		for (int chunkX = minX; chunkX <= maxX; chunkX++) {
			for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
					if (isLitCampfire(blockEntity.getBlockState())) {
						double distanceSq = Vec3.atCenterOf(blockEntity.getBlockPos()).distanceToSqr(pos);
						if (distanceSq <= best) {
							best = distanceSq;
							nearest = blockEntity.getBlockPos();
						}
					}
				}
			}
		}
		return nearest;
	}

	private static void warmAnimals(ServerLevel level, BlockPos campfire, QcConfig.CozyCampfires config) {
		Vec3 center = Vec3.atCenterOf(campfire);
		double radiusSq = (double) config.radius * config.radius;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(campfire).inflate(config.radius), m -> m.position().distanceToSqr(center) <= radiusSq)) {
			if (mob.getType().getCategory() != MobCategory.MONSTER && !(mob.getTarget() instanceof Player)) {
				warm(mob, config);
			}
		}
	}

	/**
	 * Regeneration I, topped up when half of it is left. An effect from somewhere else that is stronger or endless (a
	 * potion, a command) is left alone, so its particles and icon aren't changed.
	 */
	private static void warm(LivingEntity entity, QcConfig.CozyCampfires config) {
		MobEffectInstance current = entity.getEffect(MobEffects.REGENERATION);
		if (current != null && (current.isInfiniteDuration() || current.getAmplifier() > 0 || current.getDuration() > EFFECT_TICKS / 2)) {
			return;
		}
		boolean hide = config.hideParticles;
		entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, EFFECT_TICKS, 0, hide, !hide, true));
	}

	/** Vanilla and modded campfires (anything in {@code #minecraft:campfires} or extending {@link CampfireBlock}) that are lit. */
	private static boolean isLitCampfire(BlockState state) {
		if (!state.is(BlockTags.CAMPFIRES) && !(state.getBlock() instanceof CampfireBlock)) {
			return false;
		}
		return !state.hasProperty(CampfireBlock.LIT) || state.getValue(CampfireBlock.LIT);
	}
}
