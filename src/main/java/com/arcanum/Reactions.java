package com.arcanum;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Elemental combos: a spell landing on a target still marked (5 s) by another element triggers a reaction. */
final class Reactions {
	private Reactions() {}

	private record Mark(Element element, long until) {}
	private static final Map<Entity, Mark> MARKS = new WeakHashMap<>();

	/** Marks the target with this element and returns the damage multiplier of any reaction it sets off. */
	static float apply(ServerLevel level, Player player, Entity target, Element el) {
		long now = level.getGameTime();
		Mark mark = MARKS.put(target, new Mark(el, now + 100));
		if (mark == null || mark.until < now || mark.element == el) return 1;
		Element a = mark.element;
		Vec3 c = target.position().add(0, target.getBbHeight() / 2, 0);

		if (a == Element.FROST && el == Element.LIGHTNING) {
			MARKS.remove(target);
			Fx.impact(level, c, Element.LIGHTNING, 2);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 60, 0.6, 0.8, 0.6, 0.4);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1f, 1.6f);
			announce(player, "electrocute");
			return 2.5f;
		}
		if (a == Element.FROST && el == Element.FIRE || a == Element.FIRE && el == Element.FROST) {
			MARKS.remove(target);
			level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 80, 1.5, 1, 1.5, 0.15);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1f, 1.4f);
			for (LivingEntity e : Spell.enemies(level, player, c, 4)) {
				if (e == target) continue;
				e.hurt(level.damageSources().indirectMagic(player, player), 10);
				Spell.push(e, c, 1, 0.4);
			}
			announce(player, "steam");
			return 1.5f;
		}
		if (a == Element.WATER && el == Element.LIGHTNING) {
			MARKS.remove(target);
			for (int k = 0; k < 10; k++) Arcanum.schedule(k * 10, () -> {
				Spell.ring(level, c.add(0, -target.getBbHeight() / 2 + 0.1, 0), 4, ParticleTypes.ELECTRIC_SPARK, 40);
				for (LivingEntity e : Spell.enemies(level, player, c, 4)) e.hurt(level.damageSources().indirectMagic(player, player), 3);
			});
			level.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1f, 1.2f);
			announce(player, "electrified");
			return 1.3f;
		}
		return 1;
	}

	private static void announce(Player player, String key) {
		player.displayClientMessage(Component.translatable("arcanum.reaction." + key).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
	}
}
