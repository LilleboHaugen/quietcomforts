package com.quietcomforts.feature.despawn;

import com.quietcomforts.QuietComforts;
import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.mixin.TrialSpawnerStateDataAccessor;
import com.quietcomforts.util.PlayerActions;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.UUID;

/**
 * Tidy Despawning: picking up (or being given) an item no longer makes a mob permanent; when such a mob despawns it
 * drops exactly the items it picked up. Endermen holding a block can despawn and drop it. Optionally, mobs from
 * monster spawners and trial spawners can despawn too, but a trial spawner's mobs stay while the spawner still counts
 * them. Named mobs, and mobs a player is interacting with (saddling, naming, feeding...), can still become permanent
 * as in vanilla.
 */
public final class TidyDespawning {
	public static final AttachmentType<DespawnState> STATE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(QuietComforts.MOD_ID, "tidy_despawning"),
		builder -> builder.persistent(DespawnState.CODEC).copyOnDeath());

	/** How long a "keep" decision is reused. Far-away despawn attempts happen every tick, so this saves real work. */
	private static final int KEEP_RECHECK_TICKS = 100;

	private TidyDespawning() {
	}

	public static void init() {
		// A zombie turning into a drowned (etc.) keeps what it picked up, so it must keep our record of it too.
		ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, params) -> {
			DespawnState state = previous.getAttached(STATE);
			if (state != null) {
				converted.setAttached(STATE, state);
			}
		});
	}

	public static boolean enabled() {
		return ConfigManager.get().tidyDespawning.enabled;
	}

	public static DespawnState state(Mob mob) {
		DespawnState state = mob.getAttached(STATE);
		return state != null ? state : DespawnState.EMPTY;
	}

	public static void setState(Mob mob, DespawnState state) {
		if (state.isEmpty()) {
			mob.removeAttached(STATE);
		} else {
			mob.setAttached(STATE, state);
		}
	}

	/** Named mobs still become permanent when they pick something up, as in vanilla. */
	public static boolean keepsPickupPersistence(Mob mob) {
		return mob.hasCustomName();
	}

	public static void markPicked(Mob mob, EquipmentSlot slot) {
		DespawnState state = state(mob);
		setState(mob, state.withPickedSlots(state.pickedSlots() | bit(slot)));
	}

	/** Any other change to a slot means it no longer holds what was picked up there. */
	public static void clearPicked(Mob mob, EquipmentSlot slot) {
		DespawnState state = mob.getAttached(STATE);
		if (state != null && (state.pickedSlots() & bit(slot)) != 0) {
			setState(mob, state.withPickedSlots(state.pickedSlots() & ~bit(slot)));
		}
	}

	public static void markSpawnSource(Mob mob, DespawnState.Source source, Optional<BlockPos> trialSpawner) {
		setState(mob, state(mob).withSource(source, trialSpawner.map(BlockPos::immutable)));
	}

	/**
	 * Whether {@code Mob.setPersistenceRequired()} should be ignored for this spawner-born mob. Calls made while a
	 * player is acting on the mob (name tag, saddle, taming...) always go through.
	 */
	public static boolean blocksSpawnerPersistence(Mob mob) {
		if (!enabled() || !ConfigManager.get().tidyDespawning.spawnerMobs || mob.hasCustomName() || PlayerActions.inProgress()) {
			return false;
		}
		return state(mob).source() != DespawnState.Source.NATURAL;
	}

	/**
	 * Called right before vanilla despawns a mob. Returns {@code false} to keep it; otherwise drops what it picked up
	 * (and an enderman's block) and returns {@code true}. Picked-up items are dropped even after the feature is turned
	 * off, because the mob only became able to despawn while it was on.
	 */
	public static boolean beforeDespawn(Mob mob, DespawnCache cache) {
		if (!(mob.level() instanceof ServerLevel level)) {
			return true;
		}
		if (!enabled()) {
			if (state(mob).pickedSlots() != 0) {
				dropPickedItems(level, mob);
			}
			return true;
		}
		long now = level.getGameTime();
		if (now < cache.quietcomforts$keptUntil()) {
			return false;
		}
		if (isCountedByTrialSpawner(level, mob)) {
			cache.quietcomforts$setKeptUntil(now + KEEP_RECHECK_TICKS);
			return false;
		}
		dropPickedItems(level, mob);
		dropCarriedBlock(level, mob);
		return true;
	}

	private static boolean isCountedByTrialSpawner(ServerLevel level, Mob mob) {
		DespawnState state = state(mob);
		if (state.source() != DespawnState.Source.TRIAL_SPAWNER || state.released()) {
			return false;
		}
		if (state.trialSpawner().isPresent()) {
			BlockPos spawnerPos = state.trialSpawner().get();
			if (!level.isLoaded(spawnerPos)) {
				return true; // can't tell yet; be safe and keep it
			}
			if (counts(level.getBlockEntity(spawnerPos), mob.getUUID())) {
				return true;
			}
			setState(mob, state.asReleased());
			return false;
		}
		setState(mob, state.asReleased()); // spawner unknown (e.g. spawned while the feature was off)
		return false;
	}

	private static boolean counts(BlockEntity blockEntity, UUID mob) {
		return blockEntity instanceof TrialSpawnerBlockEntity spawner
			&& ((TrialSpawnerStateDataAccessor) spawner.getTrialSpawner().getStateData()).quietcomforts$currentMobs().contains(mob);
	}

	private static void dropPickedItems(ServerLevel level, Mob mob) {
		DespawnState state = state(mob);
		int picked = state.pickedSlots();
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			if ((picked & bit(slot)) == 0) {
				continue;
			}
			ItemStack stack = mob.getItemBySlot(slot);
			if (!stack.isEmpty() && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
				mob.spawnAtLocation(level, stack);
			}
			mob.setItemSlot(slot, ItemStack.EMPTY);
		}
		setState(mob, state(mob).withPickedSlots(0));
	}

	private static void dropCarriedBlock(ServerLevel level, Mob mob) {
		if (mob instanceof Enderman enderman) {
			BlockState carried = enderman.getCarriedBlock();
			if (carried != null) {
				ItemStack block = new ItemStack(carried.getBlock().asItem());
				if (!block.isEmpty()) {
					mob.spawnAtLocation(level, block);
				}
				enderman.setCarriedBlock(null);
			}
		}
	}

	private static int bit(EquipmentSlot slot) {
		return 1 << slot.ordinal();
	}

	/** In-memory only: when a "keep this mob" decision may be reused until. Added to {@code Mob} by a mixin. */
	public interface DespawnCache {
		long quietcomforts$keptUntil();

		void quietcomforts$setKeptUntil(long gameTime);
	}
}
