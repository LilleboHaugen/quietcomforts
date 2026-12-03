package com.quietcomforts.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.quietcomforts.QuietComforts;
import com.quietcomforts.config.ConfigManager;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.BlockUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Portal Memory: when a player arrives through portal B from portal A, we remember "B leads back to A". Portals are
 * identified by their whole frame (the corner of the portal rectangle), so it doesn't matter where in a big portal you
 * step back in. Works when riding a boat or minecart too. Only players get data; links to destroyed portals are
 * dropped when found.
 */
public final class PortalMemory {
	private static final int MAX_LINKS = 64;

	/** "The portal in {@code fromDimension} with this frame corner leads back to the portal at {@code toPortal}." */
	public record Link(ResourceKey<Level> fromDimension, BlockPos fromPortalCorner, ResourceKey<Level> toDimension, BlockPos toPortal) {
		static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
			Level.RESOURCE_KEY_CODEC.fieldOf("from_dimension").forGetter(Link::fromDimension),
			BlockPos.CODEC.fieldOf("from_portal").forGetter(Link::fromPortalCorner),
			Level.RESOURCE_KEY_CODEC.fieldOf("to_dimension").forGetter(Link::toDimension),
			BlockPos.CODEC.fieldOf("to_portal").forGetter(Link::toPortal)
		).apply(i, Link::new));
	}

	public static final AttachmentType<List<Link>> LINKS = AttachmentRegistry.create(
		ResourceLocation.fromNamespaceAndPath(QuietComforts.MOD_ID, "portal_memory"),
		builder -> builder.persistent(Link.CODEC.listOf()).copyOnDeath());

	/** Links found while a teleport is being prepared; saved only once the player really arrives. */
	private static final Map<UUID, Link> PENDING = new HashMap<>();

	private PortalMemory() {
	}

	public static void init() {
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
			Link link = PENDING.remove(player.getUUID());
			if (link != null && link.fromDimension() == destination.dimension()) {
				save(player, link);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PENDING.remove(handler.player.getUUID()));
	}

	/** Called instead of vanilla's portal search; returns the remembered portal if there is a valid one. */
	public static @Nullable BlockPos findReturnPortal(Entity entity, BlockPos portalEntryPos, ServerLevel destination) {
		ServerPlayer player = travellingPlayer(entity);
		if (player == null) {
			return null;
		}
		List<Link> links = player.getAttached(LINKS);
		if (links == null || links.isEmpty()) {
			return null;
		}
		BlockPos corner = portalCorner(entity.level(), portalEntryPos);
		if (corner == null) {
			return null;
		}
		ResourceKey<Level> from = entity.level().dimension();
		for (Link link : links) {
			if (link.fromDimension() == from && link.toDimension() == destination.dimension() && link.fromPortalCorner().equals(corner)) {
				if (destination.getBlockState(link.toPortal()).is(Blocks.NETHER_PORTAL)
					&& destination.getWorldBorder().isWithinBounds(link.toPortal())) {
					return link.toPortal();
				}
				setLinks(player, links.stream().filter(l -> l != link).toList()); // that portal is gone
				return null;
			}
		}
		return null;
	}

	/** Called once vanilla knows both portals: the player is about to arrive at {@code exitCorner}. */
	public static void prepare(Entity entity, BlockPos portalEntryPos, BlockPos exitCorner, ServerLevel destination) {
		ServerPlayer player = travellingPlayer(entity);
		if (player == null) {
			return;
		}
		BlockPos entryCorner = portalCorner(entity.level(), portalEntryPos);
		if (entryCorner != null) {
			PENDING.put(player.getUUID(), new Link(destination.dimension(), exitCorner.immutable(), entity.level().dimension(), entryCorner));
		}
	}

	/** The player going through the portal: the entity itself, or the player riding it (vanilla moves the vehicle). */
	private static @Nullable ServerPlayer travellingPlayer(Entity entity) {
		if (!ConfigManager.get().portalMemory.enabled) {
			return null;
		}
		if (entity instanceof ServerPlayer player) {
			return player;
		}
		return entity.getFirstPassenger() instanceof ServerPlayer passenger ? passenger : null;
	}

	private static void save(ServerPlayer player, Link link) {
		List<Link> updated = new ArrayList<>();
		updated.add(link);
		List<Link> old = player.getAttached(LINKS);
		if (old != null) {
			for (Link existing : old) {
				boolean sameExit = existing.fromDimension() == link.fromDimension() && existing.fromPortalCorner().equals(link.fromPortalCorner());
				if (!sameExit && updated.size() < MAX_LINKS) {
					updated.add(existing);
				}
			}
		}
		setLinks(player, updated);
	}

	private static void setLinks(ServerPlayer player, List<Link> links) {
		if (links.isEmpty()) {
			player.removeAttached(LINKS);
		} else {
			player.setAttached(LINKS, List.copyOf(links));
		}
	}

	/** The corner of the nether portal frame containing {@code pos}, or {@code null} if it isn't a portal. */
	private static @Nullable BlockPos portalCorner(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(Blocks.NETHER_PORTAL) || !state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
			return null;
		}
		Direction.Axis axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
		return BlockUtil.getLargestRectangleAround(pos, axis, 21, Direction.Axis.Y, 21, p -> level.getBlockState(p) == state).minCorner.immutable();
	}
}
