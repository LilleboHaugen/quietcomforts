package com.quietcomforts.client.feature;

import com.quietcomforts.config.ConfigManager;
import com.quietcomforts.config.QcConfig;
import com.quietcomforts.feature.InventorySorting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The small buttons above (or beside) a section of slots: sort and sort method on every sortable section, and the
 * trash can on the player's own inventory. They follow the screen every frame, so they stay put when the recipe book
 * slides the inventory over.
 */
public final class ContainerButtons {
	private static final int SIZE = 12;
	/** A sliver of panel between neighbouring buttons, so they read as separate buttons rather than one dark seam. */
	private static final int GAP = 1;
	private static final Identifier SORT_ICON = sprite("sort");
	private static final Identifier TRASH_ICON = sprite("trash");

	private final AbstractContainerMenu menu;
	private final List<Row> rows = new ArrayList<>();
	private final List<Button> methodButtons = new ArrayList<>();

	/** The buttons of one section, left to right, each with the gap that follows it. */
	private record Row(Container container, List<Button> buttons, int[] gaps) {
		int width() {
			int width = 0;
			for (int i = 0; i < buttons.size(); i++) {
				width += SIZE + (i < buttons.size() - 1 ? gaps[i] : 0);
			}
			return width;
		}
	}

	private ContainerButtons(AbstractContainerMenu menu) {
		this.menu = menu;
	}

	/** The buttons this screen gets, already added to it with {@code add}; null if there are none. */
	public static @Nullable ContainerButtons create(AbstractContainerScreen<?> screen, AbstractContainerMenu menu, Consumer<AbstractButton> add) {
		boolean sorting = InventorySortingClient.available(screen);
		boolean trash = TrashCanClient.available(screen);
		if (!sorting && !trash) {
			return null;
		}
		ContainerButtons buttons = new ContainerButtons(menu);
		List<Container> containers = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (!containers.contains(slot.container)) {
				containers.add(slot.container);
			}
		}
		for (Container container : containers) {
			if (section(menu, container).isEmpty()) {
				continue;
			}
			List<Button> row = new ArrayList<>();
			List<Integer> gaps = new ArrayList<>();
			if (trash && container instanceof Inventory) {
				row.add(buttons.trashButton());
				gaps.add(GAP);
			}
			if (sorting) {
				Button method = buttons.methodButton();
				Button sort = new Button(Component.translatable("quietcomforts.sort.button"), () -> SORT_ICON,
					() -> InventorySortingClient.sort(menu, container));
				sort.setTooltip(Tooltip.create(Component.translatable("quietcomforts.sort.button.tooltip",
					InventorySortingClient.SORT_KEY.getTranslatedKeyMessage())));
				row.add(method);
				gaps.add(GAP);
				row.add(sort);
				gaps.add(GAP);
			}
			if (!row.isEmpty()) {
				row.forEach(add);
				buttons.rows.add(new Row(container, row, gaps.stream().mapToInt(Integer::intValue).toArray()));
			}
		}
		if (buttons.rows.isEmpty()) {
			return null;
		}
		buttons.refreshMethodButtons();
		return buttons;
	}

	/** The slots a row of buttons sits on: the sortable section, which for the player is the main inventory. */
	private static List<Slot> section(AbstractContainerMenu menu, Container container) {
		return InventorySorting.section(menu, container, ConfigManager.get().inventorySorting.includeHotbar);
	}

	private Button trashButton() {
		Button trash = new Button(Component.translatable("quietcomforts.trash_can.button"), () -> TRASH_ICON,
			() -> TrashCanClient.click(menu));
		trash.item = () -> TrashCanClient.contents(menu); // what's in the can, once there's something
		trash.tooltip = () -> TrashCanClient.tooltip(menu);
		return trash;
	}

	private Button methodButton() {
		Button method = new Button(methodName(), () -> methodIcon(ConfigManager.get().inventorySorting.method), null);
		method.action = () -> {
			QcConfig config = ConfigManager.copy();
			config.inventorySorting.method = config.inventorySorting.method.next();
			ConfigManager.apply(config);
			refreshMethodButtons();
		};
		methodButtons.add(method);
		return method;
	}

	/**
	 * Puts each row of buttons above its section, right-aligned with the slots. The height follows the screen's own
	 * layout: next to slots that end just above the section (the armor and offhand slots in your inventory), the
	 * buttons end where they do, keeping the same gap; otherwise they're centered in the label row. If that would
	 * cover the title, they go in a column to the right of the section instead. Coordinates are relative to the
	 * screen's background, like slot positions.
	 */
	public void place(int left, int top, int imageWidth, int titleX, int titleY, int titleWidth) {
		for (Row row : rows) {
			List<Slot> section = section(menu, row.container);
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
			row.buttons.forEach(button -> button.visible = visible);
			if (!visible) {
				continue;
			}
			int width = row.width();
			int x = maxX + 1 - width; // right edge lines up with the slot frames
			int y = rowY(section, x, width, minY);
			boolean coversTitle = x < titleX + titleWidth && x + width > titleX && y < titleY + 9 && y + SIZE > titleY;
			boolean beside = (coversTitle || y < 2) && maxX + 3 + SIZE <= imageWidth - 4;
			int offset = 0;
			for (int i = 0; i < row.buttons.size(); i++) {
				Button button = row.buttons.get(i);
				if (beside) {
					// A small column to the right of the section, top to bottom in row order.
					button.setPosition(left + maxX + 3, top + minY - 1 + offset);
				} else {
					button.setPosition(left + x + offset, top + y);
				}
				offset += SIZE + row.gaps[i];
			}
		}
	}

	/**
	 * Top of the buttons in the row above a section whose slot frames start at {@code minY - 1}. Slots that end in
	 * that row, off to the side, set the line the buttons end on; with none, the buttons sit centered in the row.
	 */
	private int rowY(List<Slot> section, int x, int width, int minY) {
		int frameTop = minY - 1;
		int alignedBottom = Integer.MIN_VALUE;
		for (Slot slot : menu.slots) {
			int frameBottom = slot.y + 17;
			if (!slot.isActive() || section.contains(slot) || frameBottom > frameTop || frameBottom < frameTop - SIZE - 8) {
				continue;
			}
			if (slot.x + 17 > x && slot.x - 1 < x + width) {
				return minY - 2 - SIZE; // slots right above the buttons: no clear row to line up with
			}
			alignedBottom = Math.max(alignedBottom, frameBottom);
		}
		return alignedBottom != Integer.MIN_VALUE ? alignedBottom - SIZE : minY - 2 - SIZE;
	}

	private void refreshMethodButtons() {
		Tooltip tooltip = Tooltip.create(Component.translatable("quietcomforts.sort.method.tooltip", methodName()));
		for (Button method : methodButtons) {
			method.setMessage(methodName());
			method.setTooltip(tooltip);
		}
	}

	private static Component methodName() {
		return Component.translatable("quietcomforts.option.inventory_sorting.method."
			+ ConfigManager.get().inventorySorting.method.name().toLowerCase(Locale.ROOT));
	}

	private static Identifier methodIcon(QcConfig.InventorySorting.Method method) {
		return sprite(switch (method) {
			case CREATIVE_TAB -> "method_creative_tab";
			case NAME -> "method_name";
			case ID -> "method_id";
			case AMOUNT -> "method_amount";
		});
	}

	private static Identifier sprite(String name) {
		return Identifier.fromNamespaceAndPath("quietcomforts", "container_button/" + name);
	}

	/**
	 * A small button in the inventory's own colors so it looks part of the panel, with a 6x6 icon centered on it,
	 * or an item in place of the icon while {@link #item} gives one.
	 */
	private static final class Button extends AbstractButton {
		private static final Identifier FRAME = sprite("button");
		private static final Identifier FRAME_HIGHLIGHTED = sprite("button_highlighted");
		private static final int ICON_SIZE = 6;

		private final Supplier<Identifier> icon;
		private Supplier<ItemStack> item = () -> ItemStack.EMPTY;
		private Runnable action;
		/** A tooltip that changes with what the button shows; rebuilt only when its text does. */
		private @Nullable Supplier<Component> tooltip;
		private @Nullable Component tooltipText;

		Button(Component message, Supplier<Identifier> icon, Runnable action) {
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
			if (tooltip != null) {
				Component text = tooltip.get();
				if (!text.equals(tooltipText)) {
					tooltipText = text;
					setTooltip(Tooltip.create(text));
				}
			}
			int x0 = getX();
			int y0 = getY();
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, isHoveredOrFocused() ? FRAME_HIGHLIGHTED : FRAME, x0, y0, width, height);
			ItemStack stack = item.get();
			if (stack.isEmpty()) {
				int inset = (SIZE - ICON_SIZE) / 2;
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, icon.get(), x0 + inset, y0 + inset, ICON_SIZE, ICON_SIZE);
			} else {
				graphics.pose().pushMatrix();
				graphics.pose().translate(x0 + 2, y0 + 2);
				graphics.pose().scale(8 / 16F);
				graphics.fakeItem(stack, 0, 0);
				graphics.pose().popMatrix();
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}
}
