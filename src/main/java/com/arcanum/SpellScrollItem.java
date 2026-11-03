package com.arcanum;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

public class SpellScrollItem extends Item {
	public SpellScrollItem() {
		super(new Item.Properties().rarity(Rarity.UNCOMMON));
	}

	public static Spell spell(ItemStack stack) {
		String id = stack.get(Arcanum.SCROLL_SPELL);
		return id == null ? null : Spell.byId(id);
	}

	public static ItemStack of(Spell spell) {
		ItemStack stack = new ItemStack(Arcanum.SPELL_SCROLL);
		stack.set(Arcanum.SCROLL_SPELL, spell.id());
		return stack;
	}

	@Override
	public Component getName(ItemStack stack) {
		Spell s = spell(stack);
		return s == null ? super.getName(stack) : Component.translatable("item.arcanum.spell_scroll.named", s.displayName());
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		Spell s = spell(stack);
		if (s == null) return;
		if (s.secret()) tooltip.add(Component.translatable("arcanum.secret").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		tooltip.add(Component.translatable("spell.arcanum." + s.id() + ".desc").withStyle(s.secret() ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY, ChatFormatting.ITALIC));
		s.addStats(tooltip);
		tooltip.add(Component.translatable("arcanum.scroll_hint", s.inscribeCost()).withStyle(ChatFormatting.DARK_PURPLE));
	}
}
