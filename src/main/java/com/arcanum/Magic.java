package com.arcanum;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A player's magic: current mana, magic circle (1..7) and progress toward the next circle.
 * Stored as a player attachment and also sent to the client as-is (it doubles as the sync packet).
 */
public record Magic(int mana, int circle, int xp) implements CustomPacketPayload {
	public static final int MAX_CIRCLE = 7;
	public static final String[] ROMAN = {"0", "I", "II", "III", "IV", "V", "VI", "VII"};

	public static final Codec<Magic> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.INT.fieldOf("mana").forGetter(Magic::mana),
		Codec.INT.fieldOf("circle").forGetter(Magic::circle),
		Codec.INT.fieldOf("xp").forGetter(Magic::xp)).apply(i, Magic::new));
	public static final Type<Magic> TYPE = new Type<>(Arcanum.id("magic_sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, Magic> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, Magic::mana, ByteBufCodecs.VAR_INT, Magic::circle, ByteBufCodecs.VAR_INT, Magic::xp, Magic::new);

	public static Magic initial() {
		return new Magic(maxMana(1), 1, 0);
	}

	public static int maxMana(int circle) {
		return 40 + 30 * circle;
	}

	public int maxMana() {
		return maxMana(circle);
	}

	/** Circle XP needed to go from this circle to the next. */
	public int xpNeeded() {
		return 80 * circle * circle;
	}

	public boolean canCast(Spell s) {
		return circle >= s.requiredCircle();
	}

	/** Each circle above the spell's requirement cuts mana cost and cast time by 10%, and each wand tier above the first by 8% more, down to 30%. */
	public double efficiency(Spell s, int tier) {
		return Math.min(1, Math.max(0.3, 1 - 0.1 * (circle - s.requiredCircle()) - 0.08 * (tier - 1)));
	}

	public int manaCost(Spell s, int tier) {
		return (int) Math.round(s.mana * efficiency(s, tier));
	}

	public int castTicks(Spell s, int tier) {
		return Math.max(4, (int) Math.round(s.castTicks * efficiency(s, tier)));
	}

	public static Magic of(Player player) {
		return player.getAttachedOrCreate(Arcanum.MAGIC);
	}

	public static void set(ServerPlayer player, Magic magic) {
		player.setAttached(Arcanum.MAGIC, magic);
		ServerPlayNetworking.send(player, magic);
	}

	/** Each mana crystal within 4 blocks (up to 4) adds 2 mana per regen tick. */
	public static void regen(ServerPlayer player) {
		Magic m = of(player);
		BlockPos at = player.blockPosition();
		long crystals = BlockPos.betweenClosedStream(at.offset(-4, -2, -4), at.offset(4, 2, 4))
			.filter(p -> player.level().getBlockState(p).is(Arcanum.MANA_CRYSTAL)).limit(4).count();
		set(player, new Magic(Math.min(m.maxMana(), m.mana + 1 + m.circle / 2 + 2 * (int) crystals), m.circle, m.xp));
	}

	/** Pay for a cast and earn circle XP (the spell's base mana), advancing circles as needed. */
	public static void afterCast(ServerPlayer player, Spell spell, int cost) {
		Magic m = of(player);
		int circle = m.circle, xp = m.xp + spell.mana;
		// Circle VII is never earned by XP alone: it takes an Archmage's Heart (ArchmageHeartItem).
		while (circle < MAX_CIRCLE - 1 && xp >= 80 * circle * circle) {
			xp -= 80 * circle * circle;
			circle++;
			celebrate(player, circle);
		}
		if (circle == MAX_CIRCLE - 1 && xp >= 80 * circle * circle) {
			if (m.xp < 80 * circle * circle)
				player.displayClientMessage(Component.translatable("arcanum.heart.needed").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
			xp = 80 * circle * circle;
		}
		if (circle == MAX_CIRCLE) xp = 0;
		set(player, new Magic(Math.max(0, m.mana - cost), circle, xp));
	}

	static void celebrate(ServerPlayer player, int circle) {
		ServerLevel level = player.serverLevel();
		Vec3 feet = player.position().add(0, 0.1, 0);
		for (int r = 2; r <= 5; r++) Spell.ring(level, feet, r, ParticleTypes.END_ROD, 12 * r);
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 100, 0.5, 1, 0.5, 0.6);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
		player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("arcanum.levelup.sub")));
		player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("arcanum.circle", ROMAN[circle])));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
