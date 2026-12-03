package com.quietcomforts.client.feature;

import com.mojang.blaze3d.platform.InputConstants;
import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import com.quietcomforts.feature.InventorySorting;
import com.quietcomforts.feature.InventorySorting.SortRequest;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Inventory Sorting, client half: the sort key, which section to sort, and the order. The order is worked out here
 * so names sort in the player's own language and the creative tabs are the ones this client shows; the server
 * only checks the request and moves the items (see {@link InventorySorting}).
 */
public final class InventorySortingClient {
	/** Middle mouse by default, like vanilla's pick block; in creative, copying a hovered stack still wins. */
	public static final KeyMapping SORT_KEY = new KeyMapping("key.quietcomforts.sort_inventory",
		InputConstants.Type.MOUSE, InputConstants.MOUSE_BUTTON_MIDDLE, KeyMapping.CATEGORY_INVENTORY);

	private static final Comparator<ItemStack> BY_ID =
		Comparator.comparing(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
	/** Same item, different stacks (names, enchantments, damage): keep equal ones together, bigger stacks first. */
	private static final Comparator<ItemStack> BY_VARIANT = Comparator
		.comparing((ItemStack stack) -> stack.getHoverName().getString())
		.thenComparingInt(ItemStack::hashItemAndComponents)
		.thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed());

	private InventorySortingClient() {
	}

	public static void init() {
		KeyBindingHelper.registerKeyBinding(SORT_KEY);
	}

	/** Whether this screen gets sort buttons and the sort key. Needs the mod on the server. */
	public static boolean available(AbstractContainerScreen<?> screen) {
		LocalPlayer player = Minecraft.getInstance().player;
		return ConfigManager.get().inventorySorting.enabled
			&& !(screen instanceof CreativeModeInventoryScreen) // its slots don't match the server's menu
			&& player != null && !player.isSpectator()
			&& ClientPlayNetworking.canSend(SortRequest.TYPE);
	}

	/** The sortable section of each container in the menu, in slot order. */
	public static List<List<Slot>> sections(AbstractContainerMenu menu) {
		boolean hotbar = ConfigManager.get().inventorySorting.includeHotbar;
		Set<Container> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		List<List<Slot>> sections = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (seen.add(slot.container)) {
				List<Slot> section = InventorySorting.section(menu, slot.container, hotbar);
				if (!section.isEmpty()) {
					sections.add(section);
				}
			}
		}
		return sections;
	}

	/**
	 * The sort key: sorts the section the hovered slot belongs to, and nothing else. A slot outside every section
	 * (the hotbar while it's left out, armor, a furnace's slots) or no slot at all does nothing. Returns whether
	 * anything was sent.
	 */
	public static boolean sortFromKey(AbstractContainerMenu menu, @Nullable Slot hovered) {
		if (hovered == null) {
			return false;
		}
		List<Slot> section = InventorySorting.section(menu, hovered.container, ConfigManager.get().inventorySorting.includeHotbar);
		if (!section.contains(hovered)) {
			return false;
		}
		sort(menu, section);
		return true;
	}

	/** Sorts the section of {@code container}, if it has one. */
	public static void sort(AbstractContainerMenu menu, Container container) {
		List<Slot> section = InventorySorting.section(menu, container, ConfigManager.get().inventorySorting.includeHotbar);
		if (!section.isEmpty()) {
			sort(menu, section);
		}
	}

	private static void sort(AbstractContainerMenu menu, List<Slot> section) {
		Comparator<ItemStack> order = order(ConfigManager.get().inventorySorting.method, section)
			.thenComparing(BY_ID)
			.thenComparing(BY_VARIANT);
		List<Slot> slots = new ArrayList<>(section);
		slots.sort(Comparator.comparing((Slot slot) -> slot.getItem().isEmpty()).thenComparing(Slot::getItem, order));
		ClientPlayNetworking.send(new SortRequest(menu.containerId, slots.stream().map(slot -> slot.index).toList()));
	}

	private static Comparator<ItemStack> order(QcConfig.InventorySorting.Method method, List<Slot> section) {
		return switch (method) {
			case CREATIVE_TAB -> CreativeTabOrder.comparator();
			case NAME -> {
				Collator collator = Collator.getInstance(locale());
				yield Comparator.comparing(stack -> stack.getHoverName().getString(), collator);
			}
			case ID -> BY_ID;
			case AMOUNT -> {
				// Most of first, counting the whole section, so one big pile beats many small stacks.
				Object2IntOpenHashMap<Item> totals = new Object2IntOpenHashMap<>();
				for (Slot slot : section) {
					totals.addTo(slot.getItem().getItem(), slot.getItem().getCount());
				}
				yield Comparator.comparingInt(stack -> -totals.getInt(stack.getItem()));
			}
		};
	}

	private static Locale locale() {
		return Locale.forLanguageTag(Minecraft.getInstance().getLanguageManager().getSelected().replace('_', '-'));
	}

	/**
	 * Where items sit in the creative menu: tab by tab, in the order each tab lists them. A potion or enchanted book
	 * uses its own entry; a damaged or renamed item falls back to where its plain version is. Items in no tab go last.
	 */
	private static final class CreativeTabOrder {
		private static final Hash.Strategy<ItemStack> SAME_STACK = new Hash.Strategy<>() {
			@Override
			public int hashCode(ItemStack stack) {
				return ItemStack.hashItemAndComponents(stack);
			}

			@Override
			public boolean equals(ItemStack a, ItemStack b) {
				return a == b || a != null && b != null && ItemStack.isSameItemSameComponents(a, b);
			}
		};

		private static @Nullable Object2IntMap<ItemStack> stackRanks;
		private static @Nullable Object2IntMap<Item> itemRanks;

		static Comparator<ItemStack> comparator() {
			refresh();
			Object2IntMap<ItemStack> stacks = stackRanks;
			Object2IntMap<Item> items = itemRanks;
			return Comparator.comparingInt(stack -> stacks.getOrDefault(stack, items.getOrDefault(stack.getItem(), Integer.MAX_VALUE)));
		}

		/** Vanilla only fills the tabs when the creative menu opens, so fill them the same way it does. */
		private static void refresh() {
			Minecraft minecraft = Minecraft.getInstance();
			LocalPlayer player = minecraft.player;
			HolderLookup.Provider holders = player.level().registryAccess();
			boolean operatorTab = player.canUseGameMasterBlocks() && minecraft.options.operatorItemsTab().get();
			if (CreativeModeTabs.tryRebuildTabContents(player.connection.enabledFeatures(), operatorTab, holders)) {
				// What the creative menu does after a rebuild; skipping it would leave creative search stale.
				List<ItemStack> all = List.copyOf(CreativeModeTabs.searchTab().getDisplayItems());
				player.connection.searchTrees().updateCreativeTooltips(holders, all);
				player.connection.searchTrees().updateCreativeTags(all);
				stackRanks = null;
			}
			if (stackRanks == null || itemRanks == null) {
				Object2IntOpenCustomHashMap<ItemStack> stacks = new Object2IntOpenCustomHashMap<>(SAME_STACK);
				Object2IntOpenHashMap<Item> items = new Object2IntOpenHashMap<>();
				int rank = 0;
				for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
					if (tab.getType() != CreativeModeTab.Type.CATEGORY) {
						continue;
					}
					for (ItemStack stack : tab.getDisplayItems()) {
						stacks.putIfAbsent(stack, rank);
						items.putIfAbsent(stack.getItem(), rank);
						rank++;
					}
				}
				stackRanks = stacks;
				itemRanks = items;
			}
		}
	}
}
