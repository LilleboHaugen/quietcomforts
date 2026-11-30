package com.quietcomforts.client.feature;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import com.quietcomforts.feature.InventorySorting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The two small buttons above (or beside) each sortable section: sort, and pick the sort method. They follow the
 * screen every frame, so they stay put when the recipe book slides the inventory over.
 */
public final class SortButtons {
	private static final int SIZE = 12;
	/** A sliver of panel between the buttons, so they read as two buttons rather than one dark seam. */
	private static final int GAP = 1;
	private static final int PAIR_WIDTH = 2 * SIZE + GAP;

	private final AbstractContainerMenu menu;
	private final List<Entry> entries = new ArrayList<>();

	private record Entry(Container container, Button sort, Button method) {
	}

	private SortButtons(AbstractContainerMenu menu) {
		this.menu = menu;
	}

	/** Buttons for every sortable section, already added to the screen with {@code add}; null if there are none. */
	public static @Nullable SortButtons create(AbstractContainerMenu menu, Consumer<AbstractButton> add) {
		SortButtons buttons = new SortButtons(menu);
		for (List<Slot> section : InventorySortingClient.sections(menu)) {
			Container container = section.getFirst().container;
			Button sort = new Button(Component.translatable("quietcomforts.sort.button"),
				() -> new ItemStack(Items.CHEST),
				() -> InventorySortingClient.sort(menu, container));
			sort.setTooltip(Tooltip.create(Component.translatable("quietcomforts.sort.button.tooltip",
				InventorySortingClient.SORT_KEY.getTranslatedKeyMessage())));
			Button method = new Button(methodName(), () -> methodIcon(ConfigManager.get().inventorySorting.method), null);
			method.action = () -> {
				QcConfig config = ConfigManager.copy();
				config.inventorySorting.method = config.inventorySorting.method.next();
				ConfigManager.apply(config);
				buttons.refreshMethodButtons();
			};
			buttons.entries.add(new Entry(container, sort, method));
			add.accept(sort);
			add.accept(method);
		}
		if (buttons.entries.isEmpty()) {
			return null;
		}
		buttons.refreshMethodButtons();
		return buttons;
	}

	/**
	 * Puts each pair of buttons in the row above its section, right-aligned with the slots. The height follows the
	 * screen's own layout: next to slots that end just above the section (the armor and offhand slots in your
	 * inventory), the buttons end where they do, keeping the same gap; otherwise they're centered in the label row.
	 * If that would cover the title, they go in a column to the right of the section instead. Coordinates are
	 * relative to the screen's background, like slot positions.
	 */
	public void place(int left, int top, int imageWidth, int titleX, int titleY, int titleWidth) {
		boolean hotbar = ConfigManager.get().inventorySorting.includeHotbar;
		for (Entry entry : entries) {
			List<Slot> section = InventorySorting.section(menu, entry.container, hotbar);
			int minX = Integer.MAX_VALUE;
			int minY = Integer.MAX_VALUE;
			int maxX = Integer.MIN_VALUE;
			// Only the section's own slots: the player's armor and offhand share its container but sit elsewhere.
			for (Slot slot : section) {
				if (slot.isActive()) {
					minX = Math.min(minX, slot.x);
					minY = Math.min(minY, slot.y);
					maxX = Math.max(maxX, slot.x + 16);
				}
			}
			boolean visible = maxX != Integer.MIN_VALUE;
			entry.sort.visible = visible;
			entry.method.visible = visible;
			if (!visible) {
				continue;
			}
			int x = maxX + 1 - PAIR_WIDTH; // right edge lines up with the slot frames
			int y = rowY(section, x, minY);
			boolean coversTitle = x < titleX + titleWidth && x + PAIR_WIDTH > titleX && y < titleY + 9 && y + SIZE > titleY;
			if ((coversTitle || y < 2) && maxX + 3 + SIZE <= imageWidth - 4) {
				// Beside: a small column to the right of the section.
				entry.sort.setPosition(left + maxX + 3, top + minY - 1);
				entry.method.setPosition(left + maxX + 3, top + minY - 1 + SIZE + GAP);
			} else {
				entry.method.setPosition(left + x, top + y);
				entry.sort.setPosition(left + x + SIZE + GAP, top + y);
			}
		}
	}

	/**
	 * Top of the buttons in the row above a section whose slot frames start at {@code minY - 1}. Slots that end in
	 * that row, off to the side, set the line the buttons end on; with none, the buttons sit centered in the row.
	 */
	private int rowY(List<Slot> section, int x, int minY) {
		int frameTop = minY - 1;
		int alignedBottom = Integer.MIN_VALUE;
		for (Slot slot : menu.slots) {
			int frameBottom = slot.y + 17;
			if (!slot.isActive() || section.contains(slot) || frameBottom > frameTop || frameBottom < frameTop - SIZE - 8) {
				continue;
			}
			if (slot.x + 17 > x && slot.x - 1 < x + PAIR_WIDTH) {
				return minY - 2 - SIZE; // slots right above the buttons: no clear row to line up with
			}
			alignedBottom = Math.max(alignedBottom, frameBottom);
		}
		return alignedBottom != Integer.MIN_VALUE ? alignedBottom - SIZE : minY - 2 - SIZE;
	}

	private void refreshMethodButtons() {
		Tooltip tooltip = Tooltip.create(Component.translatable("quietcomforts.sort.method.tooltip", methodName()));
		for (Entry entry : entries) {
			entry.method.setMessage(methodName());
			entry.method.setTooltip(tooltip);
		}
	}

	private static Component methodName() {
		return Component.translatable("quietcomforts.option.inventory_sorting.method."
			+ ConfigManager.get().inventorySorting.method.name().toLowerCase(Locale.ROOT));
	}

	private static ItemStack methodIcon(QcConfig.InventorySorting.Method method) {
		return new ItemStack(switch (method) {
			case CREATIVE_TAB -> Items.COMPASS;
			case NAME -> Items.NAME_TAG;
			case ID -> Items.PAPER;
			case AMOUNT -> Items.BUNDLE;
		});
	}

	/** A small button showing an item, drawn in the inventory's own colors so it looks part of the panel. */
	private static final class Button extends AbstractButton {
		private static final int LIGHT = 0xFFFFFFFF;
		private static final int SHADOW = 0xFF555555;
		private static final int FACE = 0xFFC6C6C6;
		private static final int FACE_HOVER = 0xFFDBDBDB;
		private static final int OUTLINE = 0xFF373737;

		private final Supplier<ItemStack> icon;
		private Runnable action;

		Button(Component message, Supplier<ItemStack> icon, Runnable action) {
			super(0, 0, SIZE, SIZE, message);
			this.icon = icon;
			this.action = action;
		}

		@Override
		public void onPress(InputWithModifiers input) {
			action.run();
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
			int x0 = getX();
			int y0 = getY();
			int x1 = x0 + width;
			int y1 = y0 + height;
			// A raised bevel like the panel itself, with a thin dark outline; lighter while hovered.
			graphics.outline(x0, y0, width, height, OUTLINE);
			graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, SHADOW);
			graphics.fill(x0 + 1, y0 + 1, x1 - 2, y1 - 2, LIGHT);
			graphics.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, isHoveredOrFocused() ? FACE_HOVER : FACE);
			graphics.pose().pushMatrix();
			graphics.pose().translate(x0 + 2, y0 + 2);
			graphics.pose().scale(8 / 16F);
			graphics.fakeItem(icon.get(), 0, 0);
			graphics.pose().popMatrix();
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}
}
