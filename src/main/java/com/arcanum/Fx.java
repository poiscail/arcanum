package com.arcanum;

import dev.chocoboy.cascade.Vfx;
import dev.chocoboy.cascade.VfxEmitter;
import dev.chocoboy.cascade.engine.effect.SpriteId;
import dev.chocoboy.cascade.engine.emitter.ShapeSpec;
import dev.chocoboy.cascade.engine.math.Vec3f;
import dev.chocoboy.cascade.engine.tween.Easings;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Glowing Cascade effects (bloom, gradients, trails) layered over the vanilla particles. Server side: Cascade sends them to clients. */
public final class Fx {
	/** Hot core → element colour → dark edge, used by every gradient. */
	public static int[] palette(Element e) {
		return switch (e) {
			case ARCANE -> new int[]{0xFFFFFF, 0xE070FF, 0x6020B0};
			case FIRE -> new int[]{0xFFF4B0, 0xFF7A1A, 0x901000};
			case FROST -> new int[]{0xFFFFFF, 0x90E8FF, 0x2860F0};
			case LIGHTNING -> new int[]{0xFFFFFF, 0xFFF060, 0x5090FF};
			case EARTH -> new int[]{0xFFE0A0, 0xC08040, 0x4A2C10};
			case NATURE -> new int[]{0xF0FFB0, 0x60E040, 0x105A20};
			case WATER -> new int[]{0xE0FFFF, 0x40B0FF, 0x10309A};
			case AIR -> new int[]{0xFFFFFF, 0xC0FFF0, 0x50A8A8};
			case LIGHT -> new int[]{0xFFFFFF, 0xFFF0B0, 0xFFB030};
			case VOID -> new int[]{0xFFB0FF, 0x8020D0, 0x140020};
		};
	}

	private static VfxEmitter glow(Element e, ShapeSpec shape, int count, int life, float speed, float size) {
		return Vfx.emitter().shape(shape).count(count).lifetime(life).speed(speed)
			.size(size, 0, Easings.EASE_IN_QUAD).alpha(1, 0, Easings.LINEAR)
			.gradient(Easings.LINEAR, palette(e)).sprite(SpriteId.GLOW);
	}

	/** Small flash at the wand tip. */
	static void muzzle(ServerLevel level, Vec3 p, Element e) {
		glow(e, ShapeSpec.sphere(0.15f), 14, 10, 0.06f, 0.35f).play(level, p);
	}

	/** Glowing ray from a to b, with sparks drifting off it. */
	static void beam(ServerLevel level, Vec3 a, Vec3 b, Element e, float width) {
		Vfx.beam().color(palette(e)[1]).width(width).arc(0.15f).segments(24).duration(12).play(level, a, b);
		Vec3 d = b.subtract(a);
		glow(e, ShapeSpec.line(Vec3f.ZERO, new Vec3f((float) d.x, (float) d.y, (float) d.z)), (int) Math.min(120, d.length() * 3), 18, 0.04f, 0.18f)
			.turbulence(0.03f, 0.6f).play(level, a);
	}

	/** Flash + trailing sparks + ground shock ring + floating embers; scale ~1 for small spells, ~5 for world-enders. */
	static void impact(ServerLevel level, Vec3 p, Element e, float scale) {
		glow(e, ShapeSpec.point(), 3, 8 + (int) (scale * 2), 0, 1.2f * scale).play(level, p);
		glow(e, ShapeSpec.sphere(0.2f * scale), (int) (30 * scale), 22, 0.28f * (float) Math.sqrt(scale), 0.16f)
			.sprite(SpriteId.SPARK).stretch(2).trail(6).drag(0.08f).gravity(0, -0.015f, 0).play(level, p);
		glow(e, ShapeSpec.ring(0.4f * scale), (int) (40 * scale), 16, 0.35f * scale, 0.3f)
			.drag(0.12f).play(level, p.add(0, 0.15, 0));
		glow(e, ShapeSpec.sphere(0.8f * scale), (int) (14 * scale), 50, 0.02f, 0.12f)
			.gravity(0, 0.01f, 0).turbulence(0.04f, 0.4f).play(level, p);
		if (scale >= 2.5f) Vfx.light(level, p, palette(e)[1], 4 * scale, 30);
		if (scale >= 3.5f) Vfx.shake(level, p, scale / 6, 12);
	}

	/** Climax of a big spell: huge impact, a glowing dome, light and a strong screen shake. */
	static void nova(ServerLevel level, Vec3 p, Element e, float radius) {
		impact(level, p, e, Math.min(8, radius / 3));
		Vfx.dome(level, p, radius, palette(e)[1], 40);
		Vfx.light(level, p, palette(e)[0], radius * 1.5f, 60);
		Vfx.shake(level, p, Math.min(2.5f, radius / 10), 30);
	}

	/** Spark funnel pulled into p (charging up, black holes). */
	static void implode(ServerLevel level, Vec3 p, Element e, float radius) {
		glow(e, ShapeSpec.sphere(radius), (int) (20 * radius), 14, 0.3f, 0.14f)
			.implode().sprite(SpriteId.SPARK).stretch(2).play(level, p);
	}

	/** Element a vanilla particle stands for, so the shared shape helpers in Spell can add matching glow; null = none. */
	static Element of(ParticleOptions p) {
		ParticleType<?> t = p.getType();
		if (t == ParticleTypes.FLAME || t == ParticleTypes.LAVA || t == ParticleTypes.SMALL_FLAME) return Element.FIRE;
		if (t == ParticleTypes.SNOWFLAKE || t == ParticleTypes.ITEM_SNOWBALL) return Element.FROST;
		if (t == ParticleTypes.ELECTRIC_SPARK) return Element.LIGHTNING;
		if (t == ParticleTypes.END_ROD || t == ParticleTypes.GLOW || t == ParticleTypes.TOTEM_OF_UNDYING) return Element.LIGHT;
		if (t == ParticleTypes.PORTAL || t == ParticleTypes.REVERSE_PORTAL || t == ParticleTypes.SOUL_FIRE_FLAME
			|| t == ParticleTypes.DRAGON_BREATH || t == ParticleTypes.SQUID_INK) return Element.VOID;
		if (t == ParticleTypes.ENCHANT || t == ParticleTypes.WITCH || t == ParticleTypes.ENCHANTED_HIT) return Element.ARCANE;
		if (t == ParticleTypes.SPLASH || t == ParticleTypes.BUBBLE_POP || t == ParticleTypes.BUBBLE) return Element.WATER;
		if (t == ParticleTypes.CLOUD || t == ParticleTypes.SWEEP_ATTACK) return Element.AIR;
		if (t == ParticleTypes.HAPPY_VILLAGER || t == ParticleTypes.SPORE_BLOSSOM_AIR) return Element.NATURE;
		if (t == ParticleTypes.BLOCK) return Element.EARTH;
		return null;
	}

	/** Soft glowing copy of a particle shape (ring, column, sphere) in the particle's element colours. */
	static void shape(ServerLevel level, Vec3 at, ParticleOptions p, ShapeSpec shape, int count) {
		Element e = of(p);
		if (e != null) glow(e, shape, count, 24, 0.015f, 0.28f).turbulence(0.02f, 0.5f).play(level, at);
	}

	/** Glowing trail behind a projectile until it dies or {@code ticks} run out. */
	static void trail(ServerLevel level, Entity e, Element el, float size, int ticks) {
		if (!e.isAlive() || ticks <= 0) return;
		glow(el, ShapeSpec.sphere(size * 0.4f), 5, 16, 0.02f, size).play(level, e.position());
		glow(el, ShapeSpec.point(), 2, 10, 0.08f, size * 0.4f).sprite(SpriteId.SPARK).play(level, e.position());
		Arcanum.schedule(2, () -> trail(level, e, el, size, ticks - 2));
	}
}
