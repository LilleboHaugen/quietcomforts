package com.quietcomforts.client.mixin;

import com.quietcomforts.client.feature.ContainerButtons;
import com.quietcomforts.client.feature.InventorySortingClient;
import com.quietcomforts.client.feature.TrashCanClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inventory Sorting and Trash Can: their buttons and keys in every container screen. */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin extends Screen {
	@Shadow @Final protected AbstractContainerMenu menu;
	@Shadow @Final protected int imageWidth;
	@Shadow protected int leftPos;
	@Shadow protected int topPos;
	@Shadow protected int titleLabelX;
	@Shadow protected int titleLabelY;
	@Shadow protected @Nullable Slot hoveredSlot;

	@Unique
	private @Nullable ContainerButtons quietcomforts$buttons;

	protected AbstractContainerScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void quietcomforts$addButtons(CallbackInfo ci) {
		quietcomforts$buttons = ContainerButtons.create((AbstractContainerScreen<?>) (Object) this, menu, this::addRenderableWidget);
		quietcomforts$placeButtons();
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void quietcomforts$followScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		quietcomforts$placeButtons();
	}

	/** Runs once the screen's widgets (recipe book, text boxes) have passed on the click, as vanilla's own keys do. */
	@Inject(method = "mouseClicked", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/KeyMapping;matchesMouse(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
	private void quietcomforts$sortOnClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (TrashCanClient.TRASH_KEY.matchesMouse(event) && quietcomforts$trash()) {
			cir.setReturnValue(true);
		} else if (InventorySortingClient.SORT_KEY.matchesMouse(event)
			&& quietcomforts$sort(minecraft.options.keyPickItem.matchesMouse(event))) {
			cir.setReturnValue(true);
		}
	}

	/** Same spot vanilla checks the inventory key, so typing in an anvil or search box never sorts. */
	@Inject(method = "keyPressed", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/KeyMapping;matches(Lnet/minecraft/client/input/KeyEvent;)Z"))
	private void quietcomforts$sortOnKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (TrashCanClient.TRASH_KEY.matches(event) && quietcomforts$trash()) {
			cir.setReturnValue(true);
		} else if (InventorySortingClient.SORT_KEY.matches(event)
			&& quietcomforts$sort(minecraft.options.keyPickItem.matches(event))) {
			cir.setReturnValue(true);
		}
	}

	@Unique
	private boolean quietcomforts$sort(boolean isPickKey) {
		if (!InventorySortingClient.available((AbstractContainerScreen<?>) (Object) this)) {
			return false;
		}
		// In creative the same key copies the hovered stack, or drags copies of the held one; vanilla wins there.
		if (isPickKey && minecraft.player.hasInfiniteMaterials()
			&& (hoveredSlot != null && hoveredSlot.hasItem() || !menu.getCarried().isEmpty())) {
			return false;
		}
		return InventorySortingClient.sortFromKey(menu, hoveredSlot);
	}

	@Unique
	private boolean quietcomforts$trash() {
		return TrashCanClient.available((AbstractContainerScreen<?>) (Object) this)
			&& TrashCanClient.trashFromKey(menu, hoveredSlot);
	}

	@Unique
	private void quietcomforts$placeButtons() {
		if (quietcomforts$buttons != null) {
			quietcomforts$buttons.place(leftPos, topPos, imageWidth, titleLabelX, titleLabelY, font.width(title));
		}
	}
}
