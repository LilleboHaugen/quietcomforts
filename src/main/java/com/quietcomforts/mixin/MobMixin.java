package com.quietcomforts.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.quietcomforts.feature.despawn.DespawnState;
import com.quietcomforts.feature.despawn.TidyDespawning;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Tidy despawning: the pickup persistence rule, spawner tracking and the despawn hook. */
@Mixin(Mob.class)
abstract class MobMixin implements TidyDespawning.DespawnCache {
	@Unique
	private long keptUntil;

	@Override
	public long quietcomforts$keptUntil() {
		return keptUntil;
	}

	@Override
	public void quietcomforts$setKeptUntil(long gameTime) {
		keptUntil = gameTime;
	}

	/** Picking up an item normally sets {@code persistenceRequired}; skip that unless the mob should keep it. */
	@WrapOperation(method = "setItemSlotAndDropWhenKilled", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Mob;persistenceRequired:Z", opcode = Opcodes.PUTFIELD))
	private void quietcomforts$pickupPersistence(Mob self, boolean value, Operation<Void> original) {
		if (!TidyDespawning.enabled() || TidyDespawning.keepsPickupPersistence(self)) {
			original.call(self, value);
		}
	}

	/** Remember which slots hold picked-up or given items, so exactly those drop when the mob despawns. */
	@Inject(method = "setItemSlotAndDropWhenKilled", at = @At("TAIL"))
	private void quietcomforts$markPicked(EquipmentSlot slot, ItemStack itemStack, CallbackInfo ci) {
		if (TidyDespawning.enabled() && !itemStack.isEmpty()) {
			TidyDespawning.markPicked((Mob) (Object) this, slot);
		}
	}

	/**
	 * Any change to a slot forgets that it held a picked-up item. Pickups set the mark again right afterwards (see
	 * {@link #quietcomforts$markPicked}), so only items the mob didn't pick up lose it.
	 */
	@Inject(method = "setItemSlot", at = @At("HEAD"))
	private void quietcomforts$forgetPickedSlot(EquipmentSlot slot, ItemStack itemStack, CallbackInfo ci) {
		TidyDespawning.clearPicked((Mob) (Object) this, slot);
	}

	@Inject(method = "setPersistenceRequired", at = @At("HEAD"), cancellable = true)
	private void quietcomforts$spawnerPersistence(CallbackInfo ci) {
		if (TidyDespawning.blocksSpawnerPersistence((Mob) (Object) this)) {
			ci.cancel();
		}
	}

	@Inject(method = "finalizeSpawn", at = @At("HEAD"))
	private void quietcomforts$recordSpawnReason(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> cir) {
		if (!TidyDespawning.enabled()) {
			return;
		}
		if (reason == MobSpawnType.SPAWNER) {
			TidyDespawning.markSpawnSource((Mob) (Object) this, DespawnState.Source.SPAWNER, Optional.empty());
		} else if (reason == MobSpawnType.TRIAL_SPAWNER && TidyDespawning.state((Mob) (Object) this).source() != DespawnState.Source.TRIAL_SPAWNER) {
			TidyDespawning.markSpawnSource((Mob) (Object) this, DespawnState.Source.TRIAL_SPAWNER, Optional.empty());
		}
	}

	/** Ordinals 1 and 2 are the "too far away" and "random" despawns; 0 is the peaceful-difficulty removal. */
	@WrapWithCondition(method = "checkDespawn", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;discard()V", ordinal = 1),
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;discard()V", ordinal = 2)
	})
	private boolean quietcomforts$beforeDespawn(Mob self) {
		return TidyDespawning.beforeDespawn(self, this);
	}

}
