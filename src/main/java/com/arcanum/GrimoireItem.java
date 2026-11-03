package com.arcanum;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Remembers spells. Use it with a scroll in the other hand to learn the scroll (consumed);
 * with a wand in the other hand to inscribe the next learned spell that fits it, at the table's XP cost.
 */
public class GrimoireItem extends Item {
	public GrimoireItem() {
		super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack book = player.getItemInHand(hand);
		ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		if (level.isClientSide) return InteractionResultHolder.success(book);
		List<String> learned = new ArrayList<>(book.getOrDefault(Arcanum.SPELLS, List.of()));

		Spell scroll = SpellScrollItem.spell(other);
		if (scroll != null) {
			if (learned.contains(scroll.id())) return fail(player, book, Component.translatable("arcanum.grimoire.known"));
			learned.add(scroll.id());
			book.set(Arcanum.SPELLS, List.copyOf(learned));
			if (!player.getAbilities().instabuild) other.shrink(1);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
			player.displayClientMessage(Component.translatable("arcanum.grimoire.learned", scroll.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
			return InteractionResultHolder.success(book);
		}

		if (other.getItem() instanceof WandItem) {
			List<String> onWand = WandItem.spellIds(other);
			Component last = Component.translatable("arcanum.grimoire.nothing");
			for (String id : learned) {
				Spell s = Spell.byId(id);
				if (s == null || onWand.contains(id)) continue;
				Component problem = ArcaneTableMenu.problem(other, SpellScrollItem.of(s), player);
				if (problem != null) {
					last = problem;
					continue;
				}
				if (!player.getAbilities().instabuild) player.giveExperienceLevels(-s.inscribeCost());
				List<String> ids = new ArrayList<>(onWand);
				ids.add(id);
				other.set(Arcanum.SPELLS, List.copyOf(ids));
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 1.2f);
				player.displayClientMessage(Component.translatable("arcanum.grimoire.copied", s.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
				return InteractionResultHolder.success(book);
			}
			return fail(player, book, last);
		}
		return fail(player, book, Component.translatable("arcanum.grimoire.hint"));
	}

	private static InteractionResultHolder<ItemStack> fail(Player player, ItemStack book, Component msg) {
		player.displayClientMessage(msg.copy().withStyle(ChatFormatting.RED), true);
		return InteractionResultHolder.fail(book);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		List<String> learned = stack.getOrDefault(Arcanum.SPELLS, List.of());
		tooltip.add(Component.translatable("arcanum.grimoire.count", learned.size()).withStyle(ChatFormatting.GOLD));
		for (String id : learned) {
			Spell s = Spell.byId(id);
			if (s != null) tooltip.add(Component.literal("   ").append(s.displayName()));
		}
		tooltip.add(Component.translatable("arcanum.grimoire.hint").withStyle(ChatFormatting.DARK_AQUA));
	}
}
