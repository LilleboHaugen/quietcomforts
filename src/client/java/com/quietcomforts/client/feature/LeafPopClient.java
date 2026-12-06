package com.quietcomforts.client.feature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.quietcomforts.feature.QuickLeafDecay;
import com.quietcomforts.feature.QuickLeafDecay.LeafPop;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Quick Leaf Decay, client side: a decayed leaf swells a little, shrinks to nothing, then bursts into its own
 * particles with a soft pop. Drawn here rather than with a server-side display entity so the leaf keeps its
 * biome colour.
 *
 * <p>The real leaf stays drawn until its chunk section's mesh is rebuilt, which happens in the background and can take
 * a while when the chunk builder is busy (a new world loading at a long render distance, Sodium deferring builds).
 * Played before that, the shrink would be hidden inside the old leaf. So a pop goes through three phases: wait for the
 * block change on this client (the pop message arrives just before it), ask for an urgent rebuild of the section, then
 * wait until a mesh built after the change is live ({@link #onSectionMeshLive}) and only then swell and shrink.
 */
public final class LeafPopClient {
	/** Ticks from the leaf disappearing to the burst. */
	private static final int DURATION = 5;
	/** How much the leaf swells before it shrinks. */
	private static final float SWELL = 0.12F;
	/** Ticks to wait for the block change before giving up and just bursting. */
	private static final int MAX_WAIT = 10;
	/** Ticks to wait for the rebuilt mesh before playing the animation anyway. */
	private static final int MAX_MESH_WAIT = 40;
	/** At most this many leaves animate at once; more just burst. */
	private static final int MAX_POPS = 256;

	private static final List<Pop> POPS = new ArrayList<>();
	/** Section meshes that went live as {section, capture time}; reported from whichever thread uploads them. */
	private static final Queue<long[]> LIVE_MESHES = new ConcurrentLinkedQueue<>();

	private LeafPopClient() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(LeafPop.TYPE, (payload, context) -> start(context.client(), payload));
		ClientTickEvents.END_CLIENT_TICK.register(LeafPopClient::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(LeafPopClient::render);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			POPS.clear();
			LIVE_MESHES.clear();
		});
	}

	/**
	 * A section's new mesh is now drawn; it was built from the world as it was at {@code captureNs}. Vanilla and
	 * Sodium both report this through {@code LevelRenderer.removeTransientBlocksInSection}.
	 */
	public static void onSectionMeshLive(long sectionNode, long captureNs) {
		if (!POPS.isEmpty()) {
			LIVE_MESHES.add(new long[] {sectionNode, captureNs});
		}
	}

	private static void startLivePops() {
		long[] live;
		while ((live = LIVE_MESHES.poll()) != null) {
			for (Pop pop : POPS) {
				if (pop.goneNs != 0 && !pop.started && pop.section == live[0] && live[1] >= pop.goneNs) {
					pop.started = true;
				}
			}
		}
	}

	private static void start(Minecraft client, LeafPop payload) {
		ClientLevel level = client.level;
		BlockState state = Block.stateById(payload.stateId());
		if (level == null || state.isAir()) {
			return;
		}
		BlockPos pos = payload.pos();
		if (POPS.size() >= MAX_POPS || state.getRenderShape() != RenderShape.MODEL) {
			burst(level, pos, state);
			return;
		}
		MovingBlockRenderState block = new MovingBlockRenderState();
		block.randomSeedPos = pos;
		block.blockPos = pos;
		block.blockState = state;
		block.biome = level.getBiome(pos);
		block.cardinalLighting = level.cardinalLighting();
		block.lightEngine = level.getLightEngine();
		POPS.add(new Pop(pos, state, block));
	}

	private static void tick(Minecraft client) {
		if (POPS.isEmpty() || client.isPaused()) {
			return;
		}
		ClientLevel level = client.level;
		startLivePops();
		Iterator<Pop> it = POPS.iterator();
		while (it.hasNext()) {
			Pop pop = it.next();
			if (pop.goneNs == 0) {
				if (level != null && level.getBlockState(pop.pos) != pop.state) {
					pop.goneNs = Util.getNanos();
					// Rebuild the leaf's section now, ahead of the chunk builder's queue, so the full leaf is gone soon.
					client.levelExtractor.blockChanged(pop.pos, Block.UPDATE_IMMEDIATE);
				} else if (level == null || ++pop.waited >= MAX_WAIT) {
					it.remove();
					if (level != null) {
						burst(level, pop.pos, pop.state);
					}
				}
				continue;
			}
			if (!pop.started) {
				if (++pop.waited >= MAX_WAIT + MAX_MESH_WAIT) {
					pop.started = true;
				}
				continue;
			}
			if (++pop.age >= DURATION) {
				it.remove();
				if (level != null) {
					burst(level, pop.pos, pop.state);
				}
			}
		}
	}

	private static void render(LevelRenderContext context) {
		if (POPS.isEmpty()) {
			return;
		}
		startLivePops();
		float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 camera = context.levelState().cameraRenderState.pos;
		PoseStack poseStack = context.poseStack();
		for (Pop pop : POPS) {
			if (!pop.started) {
				continue; // the real leaf is still drawn
			}
			float scale = scale(Math.min(1.0F, (pop.age + partial) / DURATION));
			if (scale <= 0.0F) {
				continue;
			}
			poseStack.pushPose();
			poseStack.translate(pop.pos.getX() - camera.x + 0.5, pop.pos.getY() - camera.y + 0.5, pop.pos.getZ() - camera.z + 0.5);
			poseStack.scale(scale, scale, scale);
			poseStack.translate(-0.5F, -0.5F, -0.5F);
			context.submitNodeCollector().submitMovingBlock(poseStack, pop.block, 0);
			poseStack.popPose();
		}
	}

	/** Swells to 1 + SWELL over the first quarter, then shrinks to nothing, faster at the end. */
	private static float scale(float t) {
		if (t < 0.25F) {
			return 1.0F + SWELL * (t / 0.25F);
		}
		float shrink = (t - 0.25F) / 0.75F;
		return (1.0F + SWELL) * (1.0F - shrink * shrink);
	}

	private static void burst(ClientLevel level, BlockPos pos, BlockState state) {
		RandomSource random = level.getRandom();
		BlockParticleOption particle = new BlockParticleOption(ParticleTypes.BLOCK, state);
		for (int i = 0; i < QuickLeafDecay.POP_PARTICLES; i++) {
			double dx = random.nextDouble() - 0.5;
			double dy = random.nextDouble() - 0.5;
			double dz = random.nextDouble() - 0.5;
			level.addParticle(particle, pos.getX() + 0.5 + dx * 0.5, pos.getY() + 0.5 + dy * 0.5, pos.getZ() + 0.5 + dz * 0.5,
				dx * 0.15, dy * 0.15 + 0.05, dz * 0.15);
		}
		level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, QuickLeafDecay.POP_SOUND, SoundSource.BLOCKS,
			QuickLeafDecay.POP_VOLUME, QuickLeafDecay.popPitch(random), false);
	}

	private static final class Pop {
		final BlockPos pos;
		final BlockState state;
		final MovingBlockRenderState block;
		final long section;
		/** When this client saw the leaf removed; 0 until then. */
		long goneNs;
		/** Set once a mesh without the leaf is drawn; the animation's clock runs from then. */
		boolean started;
		int waited;
		int age;

		Pop(BlockPos pos, BlockState state, MovingBlockRenderState block) {
			this.pos = pos;
			this.state = state;
			this.block = block;
			this.section = SectionPos.blockToSection(pos.asLong());
		}
	}
}
