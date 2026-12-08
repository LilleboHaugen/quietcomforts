package com.quietcomforts.client;

import com.quietcomforts.client.feature.SwingThroughGrass;
import com.quietcomforts.client.feature.DurabilityTooltips;
import com.quietcomforts.client.feature.InventorySortingClient;
import com.quietcomforts.client.feature.LeafPopClient;
import com.quietcomforts.client.feature.ModNameTooltips;
import com.quietcomforts.client.feature.TrashCanClient;
import net.fabricmc.api.ClientModInitializer;

public final class QuietComfortsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		DurabilityTooltips.init();
		ModNameTooltips.init(); // after durability, so the mod name stays the last line
		SwingThroughGrass.init();
		InventorySortingClient.init();
		TrashCanClient.init();
		LeafPopClient.init();
	}
}
