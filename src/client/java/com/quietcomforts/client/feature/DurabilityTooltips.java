package com.quietcomforts.client.feature;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.List;

/** Durability in Tooltips: how much durability an item has left, as numbers, a bar or words. */
public final class DurabilityTooltips {
	private static final int BAR_LENGTH = 10;
	private static final ChatFormatting BASE = ChatFormatting.GRAY;

	private DurabilityTooltips() {
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register(DurabilityTooltips::onTooltip);
	}

	private static void onTooltip(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, List<Component> lines) {
		QcConfig.DurabilityTooltips config = ConfigManager.get().durabilityTooltips;
		// Cheap checks first: most items aren't damageable at all.
		if (!config.enabled || !stack.isDamageableItem()) {
			return;
		}
		if (flag.isAdvanced() && stack.isDamaged()) {
			return; // vanilla's advanced tooltip (F3+H) already shows durability
		}
		if (!stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT).shows(DataComponents.DAMAGE)) {
			return; // the item (or a data pack) hides its durability on purpose
		}
		if (!config.showWhenUndamaged && !stack.isDamaged()) {
			return;
		}
		int max = stack.getMaxDamage();
		int durability = max - stack.getDamageValue();
		lines.addAll(insertIndex(lines, flag, stack), lines(config, durability, max));
	}

	/** With advanced tooltips (F3+H) the lines go above the item ID instead of below it. */
	private static int insertIndex(List<Component> lines, TooltipFlag flag, ItemStack stack) {
		if (flag.isAdvanced()) {
			String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
			for (int i = lines.size() - 1; i > 0; i--) {
				if (lines.get(i).getString().equals(id)) {
					return i;
				}
			}
		}
		return lines.size();
	}

	private static List<Component> lines(QcConfig.DurabilityTooltips config, int durability, int max) {
		ChatFormatting value = !config.colorByWear ? BASE
			: durability >= 0.4F * max ? ChatFormatting.GREEN
			: durability >= 0.1F * max ? ChatFormatting.GOLD
			: ChatFormatting.RED;
		return switch (config.style) {
			case NUMBERS -> {
				Component amount = durability == max
					? Component.literal(Integer.toString(max)).withStyle(value)
					: Component.translatable("quietcomforts.durability.numbers", Component.literal(Integer.toString(durability)).withStyle(value), Integer.toString(max));
				yield List.of(Component.translatable("quietcomforts.durability.label", amount).withStyle(BASE));
			}
			case BAR -> {
				int full = Math.round((float) BAR_LENGTH * durability / max);
				if (durability > 0 && full == 0) {
					full = 1; // never an empty bar for an item that still works
				}
				if (durability < max && full == BAR_LENGTH) {
					full = BAR_LENGTH - 1; // nor a full bar for a damaged one
				}
				MutableComponent bar = Component.empty();
				for (int i = 0; i < BAR_LENGTH; i++) {
					bar.append(Component.translatable(i < full ? "quietcomforts.durability.bar.full" : "quietcomforts.durability.bar.empty").withStyle(value));
				}
				yield List.of(
					Component.translatable("quietcomforts.durability.label.bar").withStyle(BASE),
					Component.translatable("quietcomforts.durability.bar", bar).withStyle(BASE));
			}
			case WORDS -> {
				String key = durability == max ? "new"
					: durability >= 0.4F * max ? "used"
					: durability >= 0.1F * max ? "worn"
					: durability > 0 ? "nearly_broken"
					: "broken";
				Component words = Component.translatable("quietcomforts.durability.words." + key).withStyle(value);
				yield List.of(Component.translatable("quietcomforts.durability.label", words).withStyle(BASE));
			}
		};
	}
}
