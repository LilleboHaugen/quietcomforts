package com.quietcomforts.feature.despawn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Optional;

/**
 * What {@link TidyDespawning} remembers about a mob. Stored as a Fabric data attachment, so it's saved with the mob and
 * written only for mobs that actually have something to remember.
 *
 * @param pickedSlots  bitmask of equipment slots (by ordinal) holding something the mob picked up or was given
 * @param source       how the mob was spawned
 * @param trialSpawner the trial spawner counting this mob; empty when unknown or once it has let the mob go
 * @param released     a trial-spawner mob that its spawner no longer counts
 */
public record DespawnState(int pickedSlots, Source source, Optional<BlockPos> trialSpawner, boolean released) {
	public static final DespawnState EMPTY = new DespawnState(0, Source.NATURAL, Optional.empty(), false);

	public static final Codec<DespawnState> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.INT.optionalFieldOf("picked_slots", 0).forGetter(DespawnState::pickedSlots),
		Source.CODEC.optionalFieldOf("spawn_source", Source.NATURAL).forGetter(DespawnState::source),
		BlockPos.CODEC.optionalFieldOf("trial_spawner").forGetter(DespawnState::trialSpawner),
		Codec.BOOL.optionalFieldOf("released", false).forGetter(DespawnState::released)
	).apply(i, DespawnState::new));

	public boolean isEmpty() {
		return pickedSlots == 0 && source == Source.NATURAL && trialSpawner.isEmpty() && !released;
	}

	public DespawnState withPickedSlots(int slots) {
		return new DespawnState(slots, source, trialSpawner, released);
	}

	public DespawnState withSource(Source newSource, Optional<BlockPos> spawner) {
		return new DespawnState(pickedSlots, newSource, spawner, false);
	}

	public DespawnState withTrialSpawner(BlockPos spawner) {
		return new DespawnState(pickedSlots, source, Optional.of(spawner), false);
	}

	public DespawnState asReleased() {
		return new DespawnState(pickedSlots, source, Optional.empty(), true);
	}

	/** Saved by name, so reordering the constants can never change what an old save means. */
	public enum Source implements StringRepresentable {
		NATURAL, SPAWNER, TRIAL_SPAWNER;

		static final Codec<Source> CODEC = StringRepresentable.fromEnum(Source::values);

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
