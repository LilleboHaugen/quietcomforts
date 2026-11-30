package com.quietcomforts;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.feature.CozyCampfires;
import com.quietcomforts.feature.EasyHarvest;
import com.quietcomforts.feature.HandRestock;
import com.quietcomforts.feature.HigherAttributeLimits;
import com.quietcomforts.feature.InventorySorting;
import com.quietcomforts.feature.PortalMemory;
import com.quietcomforts.feature.QuickLeafDecay;
import com.quietcomforts.feature.TrashCan;
import com.quietcomforts.feature.despawn.TidyDespawning;
import com.quietcomforts.util.PlayerActions;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class QuietComforts implements ModInitializer {
	public static final String MOD_ID = "quietcomforts";
	public static final Logger LOGGER = LoggerFactory.getLogger("Quiet Comforts");

	@Override
	public void onInitialize() {
		ConfigManager.load();
		PlayerActions.init();
		HigherAttributeLimits.init();
		QuickLeafDecay.init();
		TidyDespawning.init();
		PortalMemory.init();
		HandRestock.init();
		EasyHarvest.init();
		CozyCampfires.init();
		InventorySorting.init();
		TrashCan.init();
		if (Boolean.getBoolean("quietcomforts.audit")) {
			// Dev check (gradlew runAudit): apply every mixin now so a bad target fails loudly, then quit.
			org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
			LOGGER.info("Quiet Comforts mixin audit passed");
			System.exit(0);
		}
	}
}
