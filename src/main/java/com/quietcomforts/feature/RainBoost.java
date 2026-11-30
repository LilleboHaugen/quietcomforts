package com.quietcomforts.feature;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

/**
 * Rain Boosts Growth: while it rains on a plant, each random tick has a 1-in-N chance of an extra growth step (one
 * stage for most plants, a whole new block for sugar cane). When that roll succeeds the plant grows once and vanilla's
 * own roll is skipped for that tick, which gives the same odds as "rain roll or vanilla roll" without the two growth
 * steps overwriting each other. The plant hooks check {@link #active} first, so this costs nothing while it's off or
 * not raining.
 */
public final class RainBoost {
	private RainBoost() {
	}

	/** The cheap first check every plant hook makes: feature on and raining somewhere in this level. */
	public static boolean active(ServerLevel level) {
		return ConfigManager.get().rainBoost.enabled && level.isRaining();
	}

	/** Whether this random tick should give the plant an extra growth step. The chance is rolled before the rain check. */
	public static boolean roll(ServerLevel level, BlockPos pos, RandomSource random) {
		QcConfig.RainBoost config = ConfigManager.get().rainBoost;
		return config.enabled && random.nextInt(config.chance) == 0 && isRainingOn(level, pos);
	}

	/**
	 * Rain reaching the plant. The block above is checked too, because a plant with a collision box (bamboo, cocoa)
	 * counts as the "top" of the column itself and vanilla's check would say rain can't reach it.
	 */
	private static boolean isRainingOn(ServerLevel level, BlockPos pos) {
		return level.isRainingAt(pos) || level.isRainingAt(pos.above());
	}
}
