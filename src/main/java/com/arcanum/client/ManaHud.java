package com.arcanum.client;

import com.arcanum.Magic;
import com.arcanum.Spell;
import com.arcanum.WandItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Mana bar and circle (bottom left) while holding a wand or regenerating, plus an incantation bar under the crosshair. */
public final class ManaHud {
	private ManaHud() {}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.options.hideGui) return;
		Magic m = Magic.of(player);
		ItemStack held = player.getMainHandItem();
		boolean wand = held.getItem() instanceof WandItem;
		if (!wand && m.mana() >= m.maxMana()) return;

		int x = 8, y = g.guiHeight() - 30, w = 100;
		g.drawString(mc.font, Component.translatable("arcanum.circle", Magic.ROMAN[m.circle()]), x, y - 11, 0xFFE0B0FF);
		g.fill(x - 1, y - 1, x + w + 1, y + 7, 0xFF120C20);
		g.fill(x, y, x + w * m.mana() / m.maxMana(), y + 6, 0xFF4A7BFF);
		g.fill(x, y, x + w * m.mana() / m.maxMana(), y + 2, 0xFF8FB0FF);
		g.drawString(mc.font, m.mana() + " / " + m.maxMana(), x + w + 5, y - 1, 0xFF80C0FF);
		if (m.circle() < Magic.MAX_CIRCLE)
			g.drawString(mc.font, m.xp() + " / " + m.xpNeeded() + " XP", x + mc.font.width(Component.translatable("arcanum.circle", Magic.ROMAN[m.circle()])) + 6, y - 11, 0xFF9070C0);
		if (m.circle() < Magic.MAX_CIRCLE) g.fill(x, y + 8, x + w * m.xp() / m.xpNeeded(), y + 9, 0xFFC080FF);

		Spell spell = WandItem.selected(held);
		if (wand && spell != null && player.isUsingItem()) {
			int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2 + 12;
			int total = m.castTicks(spell, WandItem.tierOf(held)), over = player.getTicksUsingItem() - total;
			float p = Math.min(1f, player.getTicksUsingItem() / (float) total);
			g.fill(cx - 21, cy - 1, cx + 21, cy + 4, 0xAA120C20);
			g.fill(cx - 20, cy, cx - 20 + (int) (40 * p), cy + 3, p >= 1 ? 0xFFFFD700 : 0xFFB070FF);
			// Overcharge fills orange on top, then flashes red when about to backfire.
			if (over > 0) {
				float o = Math.min(1f, over / (float) WandItem.OVERCHARGE_TICKS);
				boolean danger = over >= WandItem.OVERCHARGE_TICKS && (over / 3) % 2 == 0;
				g.fill(cx - 20, cy, cx - 20 + (int) (40 * o), cy + 3, danger ? 0xFFFF2020 : 0xFFFF8020);
			}
		}
	}
}
