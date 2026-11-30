package com.quietcomforts.client;

import com.quietcomforts.client.feature.SwingThroughGrass;
import com.quietcomforts.client.feature.DurabilityTooltips;
import com.quietcomforts.client.feature.InventorySortingClient;
import com.quietcomforts.client.feature.TrashCanClient;
import net.fabricmc.api.ClientModInitializer;

public final class QuietComfortsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		DurabilityTooltips.init();
		SwingThroughGrass.init();
		InventorySortingClient.init();
		TrashCanClient.init();
	}
}
