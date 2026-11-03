package com.arcanum;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** School of magic a spell belongs to; drives its colour in tooltips and the spell wheel. */
public enum Element {
	ARCANE(ChatFormatting.LIGHT_PURPLE),
	FIRE(ChatFormatting.RED),
	FROST(ChatFormatting.AQUA),
	LIGHTNING(ChatFormatting.YELLOW),
	EARTH(ChatFormatting.GOLD),
	NATURE(ChatFormatting.GREEN),
	WATER(ChatFormatting.BLUE),
	AIR(ChatFormatting.DARK_AQUA),
	LIGHT(ChatFormatting.WHITE),
	VOID(ChatFormatting.DARK_PURPLE);

	public final ChatFormatting color;

	Element(ChatFormatting color) {
		this.color = color;
	}

	public int rgb() {
		return 0xFF000000 | color.getColor();
	}

	public Component displayName() {
		return Component.translatable("element.arcanum." + name().toLowerCase(Locale.ROOT)).withStyle(color);
	}
}
