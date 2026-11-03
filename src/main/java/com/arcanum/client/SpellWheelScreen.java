package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.Magic;
import com.arcanum.SelectSpellPayload;
import com.arcanum.Spell;
import com.arcanum.WandItem;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Hold the wheel key, point at a spell, release (or click) to select it. */
public class SpellWheelScreen extends Screen {
	private static final int RADIUS = 80;
	private final List<String> spells;
	private final int current;
	private int hovered = -1;

	public SpellWheelScreen(ItemStack wand) {
		super(Component.translatable("key.arcanum.wheel"));
		this.spells = WandItem.spellIds(wand);
		this.current = Math.floorMod(wand.getOrDefault(Arcanum.SELECTED, 0), spells.size());
	}

	private double angleOf(int i) {
		return -Math.PI / 2 + i * Math.PI * 2 / spells.size();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int cx = width / 2, cy = height / 2, n = spells.size();
		double dx = mouseX - cx, dy = mouseY - cy;
		hovered = -1;
		if (dx * dx + dy * dy > 20 * 20) {
			double a = Math.atan2(dy, dx) + Math.PI / 2;
			hovered = Math.floorMod((int) Math.round(a / (Math.PI * 2 / n)), n);
		}

		// Rotating dotted circle.
		double spin = (System.currentTimeMillis() % 20000) / 20000.0 * Math.PI * 2;
		for (int i = 0; i < 90; i++) {
			double a = spin + i * Math.PI * 2 / 90;
			int x = cx + (int) (Math.cos(a) * RADIUS), y = cy + (int) (Math.sin(a) * RADIUS);
			g.fill(x, y, x + 2, y + 2, i % 3 == 0 ? 0xFFE0B0FF : 0x88A070E0);
		}
		// Dotted line from the centre to the hovered spell.
		if (hovered >= 0) {
			double a = angleOf(hovered);
			for (int r = 12; r < RADIUS - 12; r += 4) {
				int x = cx + (int) (Math.cos(a) * r), y = cy + (int) (Math.sin(a) * r);
				g.fill(x, y, x + 2, y + 2, 0xFFFFD0FF);
			}
		}

		for (int i = 0; i < n; i++) {
			Spell s = Spell.byId(spells.get(i));
			Component name = s == null ? Component.literal(spells.get(i)) : s.displayName();
			double a = angleOf(i);
			int x = cx + (int) (Math.cos(a) * RADIUS), y = cy + (int) (Math.sin(a) * RADIUS);
			int w = font.width(name) + 12;
			int bg = i == hovered ? 0xEE8A2BE2 : 0xCC1C1430, border = i == current ? 0xFFFFD700 : s == null ? 0xFF8A5CF6 : s.element.rgb();
			g.fill(x - w / 2, y - 9, x + w / 2, y + 9, bg);
			g.renderOutline(x - w / 2, y - 9, w, 18, border);
			g.drawCenteredString(font, name, x, y - 4, i == hovered ? 0xFFFFFF : 0xD8C8F0);
		}

		Spell focus = Spell.byId(spells.get(hovered >= 0 ? hovered : current));
		if (focus != null) {
			g.drawCenteredString(font, focus.displayName(), cx, cy - 10, 0xFFE0B0FF);
			Magic m = Magic.of(minecraft.player);
			int tier = WandItem.tierOf(minecraft.player.getMainHandItem());
			if (m.canCast(focus)) g.drawCenteredString(font, Component.translatable("arcanum.cost_short", m.manaCost(focus, tier), m.castTicks(focus, tier) / 20.0), cx, cy + 2, 0xFF80C0FF);
			else g.drawCenteredString(font, Component.translatable("arcanum.err.circle", Magic.ROMAN[focus.requiredCircle()]), cx, cy + 2, 0xFFFF6060);

			// Description panel under the wheel, pushed up on small screens.
			List<FormattedCharSequence> lines = font.split(Component.translatable("spell.arcanum." + focus.id() + ".desc"), 220);
			int h = 18 + lines.size() * 10, top = Math.min(cy + RADIUS + 22, height - h - 4);
			g.fill(cx - 118, top - 6, cx + 118, top + h - 6, 0xD8120C20);
			g.renderOutline(cx - 118, top - 6, 236, h, 0xFF000000 | focus.element.rgb());
			g.drawCenteredString(font, Component.translatable("arcanum.element", focus.element.displayName()).append("  ·  ")
				.append(Component.translatable("arcanum.req_circle", Magic.ROMAN[focus.requiredCircle()])), cx, top, 0xFFA8A0C8);
			for (int i = 0; i < lines.size(); i++) g.drawCenteredString(font, lines.get(i), cx, top + 12 + i * 10, 0xFFE8E0F0);
		}
	}

	private void select() {
		if (hovered >= 0) ClientPlayNetworking.send(new SelectSpellPayload(hovered));
		onClose();
	}

	@Override
	public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
		if (ArcanumClient.WHEEL_KEY.matches(keyCode, scanCode)) {
			select();
			return true;
		}
		return super.keyReleased(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		select();
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
