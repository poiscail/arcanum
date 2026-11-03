package com.arcanum.client;

import com.arcanum.ArcaneTableMenu;
import com.arcanum.Spell;
import com.arcanum.SpellScrollItem;
import com.arcanum.WandItem;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class ArcaneTableScreen extends AbstractContainerScreen<ArcaneTableMenu> {
	private String shownState = "";

	public ArcaneTableScreen(ArcaneTableMenu menu, Inventory inv, Component title) {
		super(menu, inv, title);
		imageHeight = 190;
		inventoryLabelY = imageHeight - 94;
	}

	private Component problem() {
		return ArcaneTableMenu.problem(menu.wand(), menu.scroll(), minecraft.player);
	}

	private String state() {
		return WandItem.spellIds(menu.wand()) + "|" + SpellScrollItem.spell(menu.scroll()) + "|" + problem();
	}

	@Override
	protected void init() {
		super.init();
		rebuild();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (!state().equals(shownState)) rebuild();
	}

	/** Buttons depend on what is in the slots, so they are recreated whenever that changes. */
	private void rebuild() {
		shownState = state();
		clearWidgets();
		Component problem = problem();
		Spell scroll = SpellScrollItem.spell(menu.scroll());
		Button inscribe = addRenderableWidget(Button.builder(Component.translatable("arcanum.inscribe"), b -> press(ArcaneTableMenu.INSCRIBE))
			.bounds(leftPos + 4, topPos + 70, 46, 18).build());
		inscribe.active = problem == null;
		inscribe.setTooltip(Tooltip.create(problem != null ? problem : Component.translatable("arcanum.inscribe_cost", scroll.inscribeCost())));

		List<String> ids = WandItem.spellIds(menu.wand());
		if (!(menu.wand().getItem() instanceof WandItem)) return;
		for (int i = 0; i < ids.size(); i++) {
			Spell s = Spell.byId(ids.get(i));
			int id = ArcaneTableMenu.REMOVE + i;
			addRenderableWidget(Button.builder(s == null ? Component.literal(ids.get(i)) : s.displayName(), b -> press(id))
				.bounds(leftPos + 56 + (i % 2) * 58, topPos + 18 + (i / 2) * 18, 56, 16)
				.tooltip(Tooltip.create(Component.translatable("arcanum.remove_hint"))).build());
		}
	}

	private void press(int id) {
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
	}

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		int x = leftPos, y = topPos;
		g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF8A5CF6);
		g.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, 0xFF1C1430);
		g.fill(x + 54, y + 16, x + imageWidth - 4, y + 92, 0xFF120C20);
		g.renderOutline(x + 54, y + 16, imageWidth - 58, 76, 0xFF5B3F99);
		for (Slot s : menu.slots) {
			g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF5B3F99);
			g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF0E0A18);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		g.drawString(font, title, titleLabelX, titleLabelY, 0xFFE0C8FF, false);
		g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFFB8A0E0, false);
		if (menu.wand().getItem() instanceof WandItem w) {
			Component slots = Component.translatable("arcanum.slots", WandItem.spellIds(menu.wand()).size(), w.slots());
			g.drawString(font, slots, imageWidth - 6 - font.width(slots), titleLabelY, 0xFF80C0FF, false);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		renderTooltip(g, mouseX, mouseY);
	}
}
