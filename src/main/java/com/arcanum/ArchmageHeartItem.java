package com.arcanum;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Dropped by the Fallen Archmage: the only way from circle VI (with full XP) to circle VII. */
public class ArchmageHeartItem extends Item {
	public ArchmageHeartItem() {
		super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
		Magic m = Magic.of(sp);
		if (m.circle() != Magic.MAX_CIRCLE - 1 || m.xp() < m.xpNeeded()) {
			sp.displayClientMessage(Component.translatable("arcanum.heart.not_ready").withStyle(ChatFormatting.RED), true);
			return InteractionResultHolder.fail(stack);
		}
		Magic.set(sp, new Magic(Magic.maxMana(Magic.MAX_CIRCLE), Magic.MAX_CIRCLE, 0));
		Magic.celebrate(sp, Magic.MAX_CIRCLE);
		stack.consume(1, player);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.arcanum.archmage_heart.desc").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
	}
}
