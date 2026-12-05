package com.quietcomforts.client.feature;

import com.quietcomforts.config.ConfigManager;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mod Name in Tooltips: the name of the mod an item comes from, in blue italics at the bottom of its tooltip, in every
 * menu. JEI looks for a line like this and stops adding its own, so the name never shows twice.
 */
public final class ModNameTooltips {
	private static final Map<String, String> NAMES = new ConcurrentHashMap<>();

	private ModNameTooltips() {
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register(ModNameTooltips::onTooltip);
	}

	private static void onTooltip(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, List<Component> lines) {
		if (!ConfigManager.get().modNameTooltips.enabled || stack.isEmpty()) {
			return;
		}
		String namespace = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
		lines.add(Component.literal(NAMES.computeIfAbsent(namespace, ModNameTooltips::modName))
			.withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
	}

	/** The mod's display name; for an id no loaded mod owns (such as one from a data pack), the id itself. */
	private static String modName(String namespace) {
		return FabricLoader.getInstance().getModContainer(namespace)
			.map(ModContainer::getMetadata)
			.map(metadata -> metadata.getName())
			.orElse(namespace);
	}
}
