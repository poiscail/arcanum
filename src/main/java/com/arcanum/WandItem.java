package com.arcanum;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class WandItem extends Item {
	public final int tier;

	public WandItem(int tier, Rarity rarity, Spell starter) {
		super(new Item.Properties().stacksTo(1).rarity(rarity).fireResistant().component(Arcanum.SPELLS, List.of(starter.id())));
		this.tier = tier;
	}

	public int slots() {
		return tier * 2;
	}

	/** Highest spell circle this wand can hold: II, IV, VI, then VII (secret spells) for the archmage staff. */
	public int maxCircle() {
		return Math.min(Magic.MAX_CIRCLE, tier * 2);
	}

	public static List<String> spellIds(ItemStack stack) {
		return stack.getOrDefault(Arcanum.SPELLS, List.of());
	}

	public static Spell selected(ItemStack stack) {
		List<String> ids = spellIds(stack);
		if (ids.isEmpty()) return null;
		return Spell.byId(ids.get(Math.floorMod(stack.getOrDefault(Arcanum.SELECTED, 0), ids.size())));
	}

	public static int tierOf(ItemStack stack) {
		return stack.getItem() instanceof WandItem w ? w.tier : 1;
	}

	/** Why this player can't start casting the spell right now, or null if they can. */
	static Component problem(Player player, Spell spell, int tier) {
		if (spell == null) return Component.translatable("arcanum.no_spell");
		if (player.getAbilities().instabuild) return null;
		Magic m = Magic.of(player);
		if (!m.canCast(spell)) return Component.translatable("arcanum.err.circle", Magic.ROMAN[spell.requiredCircle()]);
		if (m.mana() < m.manaCost(spell, tier)) return Component.translatable("arcanum.no_mana", m.manaCost(spell, tier));
		return null;
	}

	// Hold right click to incant: a magic circle grows under the caster and the spell fires once it completes.
	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		Component problem = problem(player, selected(stack), tier);
		if (problem != null) {
			if (!level.isClientSide) player.displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
			return InteractionResultHolder.fail(stack);
		}
		if (!level.isClientSide)
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 0.8f);
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 72000;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.BOW;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)) return;
		Spell spell = selected(stack);
		if (spell == null) return;
		Magic m = Magic.of(player);
		int elapsed = getUseDuration(stack, entity) - remaining, total = m.castTicks(spell, tier);
		if (elapsed < total) {
			drawCircle(server, player, m.circle(), elapsed, total);
			return;
		}
		if (elapsed == total)
			server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 1.4f);
		if (elapsed < total + BACKFIRE_TICKS) {
			drawCircle(server, player, m.circle() + (elapsed - total) / 8, elapsed, total);
			return;
		}
		// Held too long: the gathered magic blows up in the caster's face.
		player.stopUsingItem();
		Fx.impact(server, player.position().add(0, 1, 0), spell.element, 2);
		server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1f, 0.7f);
		player.hurt(server.damageSources().magic(), 4 + spell.tier * 2);
		Magic.set(player, new Magic(0, m.circle(), m.xp()));
		player.getCooldowns().addCooldown(this, spell.cooldown);
		player.displayClientMessage(Component.translatable("arcanum.backfire").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
	}

	/** Ticks of holding past the incantation for a full overcharge (x2 damage, x2 mana), and before it backfires. */
	public static final int OVERCHARGE_TICKS = 40, BACKFIRE_TICKS = 60;

	// The spell fires on release once the incantation is complete; releasing early cancels it.
	@Override
	public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)) return;
		Spell spell = selected(stack);
		if (spell == null) return;
		Magic m = Magic.of(player);
		int over = getUseDuration(stack, entity) - remaining - m.castTicks(spell, tier);
		if (over < 0) return;
		Component problem = problem(player, spell, tier); // mana may have changed while incanting
		if (problem != null) {
			player.displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
			return;
		}
		float charge = Math.min(1f, over / (float) OVERCHARGE_TICKS);
		Spell.CAST_POWER.put(player.getUUID(), (1 + 0.15f * (tier - 1)) * (1 + charge));
		spell.cast(server, player);
		if (charge >= 0.25f)
			player.displayClientMessage(Component.translatable("arcanum.overcharge", Math.round(100 * charge)).withStyle(ChatFormatting.GOLD), true);
		if (player.getAbilities().instabuild) return;
		Magic.afterCast(player, spell, Math.round(m.manaCost(spell, tier) * (1 + charge)));
		player.getCooldowns().addCooldown(this, spell.cooldown);
	}

	/** Sparks around the incantation circle: one orbiting star per magic circle, plus rising enchant glyphs. */
	private static void drawCircle(ServerLevel level, Player player, int circle, int elapsed, int total) {
		if (elapsed % 2 != 0) return;
		Vec3 feet = player.position().add(0, 0.05, 0); // the circle itself is drawn client side (CastCircleRenderer)
		for (int k = 0; k < circle; k++) {
			double a = elapsed * 0.15 + k * Math.PI * 2 / circle;
			level.sendParticles(ParticleTypes.END_ROD, feet.x + Math.cos(a) * 1.1, feet.y + 0.1, feet.z + Math.sin(a) * 1.1, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.ENCHANT, feet.x, feet.y + 1.2, feet.z, 6, 0.6, 0.6, 0.6, 0.6);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return tier >= 3;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		List<String> ids = spellIds(stack);
		Spell sel = selected(stack);
		tooltip.add(Component.translatable("arcanum.tier", tier).withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("arcanum.max_circle", Magic.ROMAN[maxCircle()]).withStyle(ChatFormatting.LIGHT_PURPLE));
		if (tier > 1) tooltip.add(Component.translatable("arcanum.tier_bonus", 8 * (tier - 1), 15 * (tier - 1)).withStyle(ChatFormatting.AQUA));
		for (String id : ids) {
			Spell s = Spell.byId(id);
			if (s == null) continue;
			boolean on = s == sel;
			tooltip.add(Component.literal(on ? "▶ " : "   ").append(s.displayName()).withStyle(on ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_GRAY));
		}
		tooltip.add(Component.translatable("arcanum.slots", ids.size(), slots()).withStyle(ChatFormatting.GRAY));
		if (sel != null) {
			tooltip.add(Component.translatable("spell.arcanum." + sel.id() + ".desc").withStyle(ChatFormatting.GRAY));
			sel.addStats(tooltip);
		}
		tooltip.add(Component.translatable("arcanum.wheel_hint", Component.keybind("key.arcanum.wheel")).withStyle(ChatFormatting.DARK_AQUA));
		tooltip.add(Component.translatable("arcanum.overcharge_hint").withStyle(ChatFormatting.DARK_AQUA));
	}
}
