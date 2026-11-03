package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.Element;
import com.arcanum.Fx;
import com.arcanum.Magic;
import com.arcanum.Spell;
import com.arcanum.WandItem;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Glowing rotating magic circles drawn under (and, from circle IV, in front of) every player incanting with a wand. */
public final class CastCircleRenderer {
	/** SIGIL + element ordinal: the element's emblem; POLY + tier - 1: a star polygon with tier + 2 points. */
	private static final int RUNES = 0, STAR = 1, CORE = 2, HALO = 3, SIGIL = 4, POLY = 14;
	private static final ResourceLocation[] TEX = new ResourceLocation[POLY + 9];

	static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.matrixStack() == null) return;
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
		for (AbstractClientPlayer p : mc.level.players()) {
			if (!p.isUsingItem() || !(p.getUseItem().getItem() instanceof WandItem)) continue;
			Spell s = WandItem.selected(p.getUseItem());
			if (s == null) continue;
			float t = p.getTicksUsingItem() + pt, progress = Math.min(1, t / Magic.of(p).castTicks(s, WandItem.tierOf(p.getUseItem())));
			float grow = 1 - (1 - progress) * (1 - progress) * (1 - progress);
			// Fades in while incanting, then pulses once the spell is ready.
			float glow = progress < 1 ? 0.3f + 0.7f * progress : 1 + 0.2f * (float) Math.sin(t * 0.6);
			int[] pal = Fx.palette(s.element);
			int tier = s.tier + (s.secret() ? 2 : 0), sigil = SIGIL + s.element.ordinal(), poly = POLY + tier - 1;
			float r = (1.3f + tier * 0.3f) * grow;

			Vec3 feet = p.getPosition(pt).subtract(cam);
			pose.pushPose();
			pose.translate(feet.x, feet.y + 0.03, feet.z);
			layer(pose, buf, RUNES, r, t * 1.2f, pal[1], glow);
			layer(pose, buf, CORE, r * 0.45f, -t * 3, pal[0], glow);
			layer(pose, buf, poly, r * 0.8f, -t * 0.7f, pal[1], glow);
			layer(pose, buf, sigil, r * 0.6f, t * 0.5f, pal[0], glow);
			if (tier >= 3) layer(pose, buf, STAR, r * 1.12f, t * 0.3f, pal[2] | 0x303030, glow * 0.6f);
			if (tier >= 5) layer(pose, buf, HALO, r * 1.35f, t * 0.4f, pal[1], glow * 0.8f);
			if (tier >= 8) layer(pose, buf, HALO, r * 2.1f, -t * 0.25f, pal[2] | 0x202020, glow * 0.7f);
			if (tier >= 8) { // secret spells: a second circle floats above the caster's head
				pose.translate(0, 2.6 + 0.1 * Math.sin(t * 0.1), 0);
				layer(pose, buf, poly, r * 0.5f, t * 2, pal[0], glow);
				layer(pose, buf, RUNES, r * 0.7f, -t, pal[1], glow);
			}
			pose.popPose();

			if (tier >= 4) { // a smaller circle stands in front of the wand, facing where the caster looks
				Vec3 front = p.getEyePosition(pt).add(p.getViewVector(pt).scale(1.6)).subtract(cam);
				float fr = (0.4f + tier * 0.1f) * grow;
				pose.pushPose();
				pose.translate(front.x, front.y, front.z);
				pose.mulPose(Axis.YP.rotationDegrees(-p.getViewYRot(pt)));
				pose.mulPose(Axis.XP.rotationDegrees(p.getViewXRot(pt) + 90));
				layer(pose, buf, sigil, fr, t * 2.5f, pal[1], glow);
				layer(pose, buf, CORE, fr * 0.55f, -t * 4, pal[0], glow);
				pose.popPose();
			}
		}
		buf.endBatch();
	}

	/** One textured disc of radius r in the local XZ plane, spun by `spin` degrees, tinted (additive blending). */
	private static void layer(PoseStack pose, MultiBufferSource buf, int tex, float r, float spin, int rgb, float glow) {
		if (r < 0.01f) return;
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(spin));
		pose.translate(0, tex * 0.004, 0); // stacked layers must not z-fight
		Matrix4f m = pose.last().pose();
		VertexConsumer vc = buf.getBuffer(RenderType.eyes(tex(tex)));
		float red = Math.min(1, (rgb >> 16 & 255) / 255f * glow), green = Math.min(1, (rgb >> 8 & 255) / 255f * glow), blue = Math.min(1, (rgb & 255) / 255f * glow);
		float[][] c = {{-r, -r, 0, 0}, {-r, r, 0, 1}, {r, r, 1, 1}, {r, -r, 1, 0}};
		for (int pass = 0; pass < 2; pass++) // both windings so it shows from above and below
			for (int i = 0; i < 4; i++) {
				float[] v = c[pass == 0 ? i : 3 - i];
				vc.addVertex(m, v[0], 0, v[1]).setColor(red, green, blue, 1f).setUv(v[2], v[3])
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
			}
		pose.popPose();
	}

	// ---- Procedural textures: white glowing strokes on black, drawn as distance fields ----

	/** Baked on first use, so the hitch is spread over the first casts of each element and tier. */
	private static ResourceLocation tex(int k) {
		if (TEX[k] == null) {
			TEX[k] = Arcanum.id("dynamic/circle_" + k);
			DynamicTexture tex = new DynamicTexture(draw(k));
			tex.setFilter(true, false);
			Minecraft.getInstance().getTextureManager().register(TEX[k], tex);
		}
		return TEX[k];
	}

	/** Shapes in [-1, 1]²: rings {cx, cy, r, w} and segments {x1, y1, x2, y2, w}. */
	private static final class Shapes {
		final List<float[]> rings = new ArrayList<>(), segs = new ArrayList<>();

		void ring(float cx, float cy, float r, float w) {
			rings.add(new float[] {cx, cy, r, w});
		}

		void seg(double x1, double y1, double x2, double y2, float w) {
			segs.add(new float[] {(float) x1, (float) y1, (float) x2, (float) y2, w});
		}

		void polygon(int n, float r, double start, int step, float w) {
			for (int i = 0; i < n; i++) {
				double a = start + i * Math.PI * 2 / n, b = start + (i + step) * Math.PI * 2 / n;
				seg(Math.cos(a) * r, Math.sin(a) * r, Math.cos(b) * r, Math.sin(b) * r, w);
			}
		}

		void arc(float r, double a0, double a1, float w) {
			arc(0, 0, r, a0, a1, w, 6);
		}

		void arc(double cx, double cy, double r, double a0, double a1, float w, int n) {
			for (int i = 0; i < n; i++) {
				double a = a0 + (a1 - a0) * i / n, b = a0 + (a1 - a0) * (i + 1) / n;
				seg(cx + Math.cos(a) * r, cy + Math.sin(a) * r, cx + Math.cos(b) * r, cy + Math.sin(b) * r, w);
			}
		}

		/** Closed curve of radius rad(θ) around the centre. */
		void wave(int n, DoubleUnaryOperator rad, float w) {
			for (int i = 0; i < n; i++) {
				double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n, ra = rad.applyAsDouble(a), rb = rad.applyAsDouble(b);
				seg(Math.cos(a) * ra, Math.sin(a) * ra, Math.cos(b) * rb, Math.sin(b) * rb, w);
			}
		}

		/** `count` random glyphs on a band of radius rm: strokes between points of a 3x3 grid, facing the centre. */
		void runes(int count, float rm, float h, float w, long seed) {
			Random rnd = new Random(seed);
			for (int g = 0; g < count; g++) {
				double th = g * Math.PI * 2 / count, cx = Math.cos(th) * rm, cy = Math.sin(th) * rm;
				double tx = -Math.sin(th) * h / 2, ty = Math.cos(th) * h / 2, ux = Math.cos(th) * h / 2, uy = Math.sin(th) * h / 2;
				int strokes = 2 + rnd.nextInt(3);
				for (int i = 0; i < strokes; i++) {
					int p = rnd.nextInt(9), q = rnd.nextInt(9);
					if (p == q) q = (q + 4) % 9;
					double a1 = p % 3 - 1, b1 = p / 3 - 1, a2 = q % 3 - 1, b2 = q / 3 - 1;
					seg(cx + tx * a1 + ux * b1, cy + ty * a1 + uy * b1, cx + tx * a2 + ux * b2, cy + ty * a2 + uy * b2, w);
				}
				if (rnd.nextInt(3) == 0) ring((float) cx, (float) cy, h * 0.18f, w * 0.8f);
			}
		}
	}

	private static NativeImage draw(int kind) {
		Shapes s = new Shapes();
		if (kind >= POLY) { // n-pointed star, n = tier + 2: a triangle at circle I up to an 11-point star for forbidden spells
			int n = kind - POLY + 3;
			s.ring(0, 0, 0.92f, 0.006f);
			s.polygon(n, 0.92f, Math.PI / 2, n < 5 ? 1 : (n - 1) / 2, 0.005f);
			if (n >= 5) s.polygon(n, 0.92f, Math.PI / 2, 1, 0.003f);
			for (int i = 0; i < n; i++) {
				double a = Math.PI / 2 + i * Math.PI * 2 / n;
				s.ring((float) Math.cos(a) * 0.92f, (float) Math.sin(a) * 0.92f, 0.05f, 0.005f);
			}
		} else if (kind >= SIGIL) sigil(s, Element.values()[kind - SIGIL]);
		switch (kind) {
			case RUNES -> {
				s.ring(0, 0, 0.96f, 0.009f);
				s.ring(0, 0, 0.925f, 0.003f);
				s.ring(0, 0, 0.72f, 0.007f);
				s.ring(0, 0, 0.69f, 0.003f);
				s.runes(28, 0.822f, 0.15f, 0.0045f, 7);
				for (int i = 0; i < 36; i++) {
					double a = i * Math.PI / 18;
					s.seg(Math.cos(a) * 0.69, Math.sin(a) * 0.69, Math.cos(a) * (i % 3 == 0 ? 0.6 : 0.64), Math.sin(a) * (i % 3 == 0 ? 0.6 : 0.64), 0.003f);
				}
			}
			case STAR -> {
				s.ring(0, 0, 0.9f, 0.007f);
				s.polygon(3, 0.9f, Math.PI / 2, 1, 0.006f);
				s.polygon(3, 0.9f, -Math.PI / 2, 1, 0.006f);
				s.ring(0, 0, 0.45f, 0.005f);
				s.ring(0, 0, 0.12f, 0.006f);
				for (int i = 0; i < 6; i++) {
					double a = Math.PI / 2 + i * Math.PI / 3;
					s.ring((float) Math.cos(a) * 0.9f, (float) Math.sin(a) * 0.9f, 0.06f, 0.005f);
				}
			}
			case CORE -> {
				s.ring(0, 0, 0.95f, 0.008f);
				s.ring(0, 0, 0.85f, 0.003f);
				for (int i = 0; i < 12; i++) {
					double a = i * Math.PI / 6;
					s.seg(Math.cos(a) * 0.85, Math.sin(a) * 0.85, Math.cos(a) * 0.74, Math.sin(a) * 0.74, 0.005f);
				}
				s.polygon(4, 0.85f, 0, 1, 0.005f);
				s.polygon(4, 0.85f, Math.PI / 4, 1, 0.005f);
				s.ring(0, 0, 0.3f, 0.006f);
				for (int i = 0; i < 8; i++) {
					double a = i * Math.PI / 4 + Math.PI / 8;
					s.seg(Math.cos(a) * 0.3, Math.sin(a) * 0.3, Math.cos(a) * 0.12, Math.sin(a) * 0.12, 0.004f);
				}
				s.ring(0, 0, 0.1f, 0.008f);
			}
			case HALO -> {
				s.ring(0, 0, 0.985f, 0.004f);
				for (int i = 0; i < 48; i++) s.arc(0.94f, i * Math.PI / 24, (i + 0.55) * Math.PI / 24, 0.006f);
				s.runes(8, 0.82f, 0.11f, 0.004f, 31);
				for (int i = 0; i < 8; i++) {
					double a = (i + 0.5) * Math.PI / 4;
					s.ring((float) Math.cos(a) * 0.82f, (float) Math.sin(a) * 0.82f, 0.035f, 0.005f);
				}
			}
		}
		return raster(s);
	}

	/** Each element's emblem, drawn in the middle of the circle. */
	private static void sigil(Shapes s, Element e) {
		s.ring(0, 0, 0.95f, 0.006f);
		switch (e) {
			case ARCANE -> {
				s.polygon(8, 0.85f, 0, 3, 0.005f);
				s.ring(0, 0, 0.3f, 0.005f);
			}
			case FIRE -> { // flame tongues licking outward
				s.ring(0, 0, 0.45f, 0.006f);
				for (int i = 0; i < 7; i++) {
					double a = i * Math.PI * 2 / 7;
					s.seg(Math.cos(a - 0.3) * 0.45, Math.sin(a - 0.3) * 0.45, Math.cos(a + 0.12) * 0.9, Math.sin(a + 0.12) * 0.9, 0.006f);
					s.seg(Math.cos(a + 0.3) * 0.45, Math.sin(a + 0.3) * 0.45, Math.cos(a + 0.12) * 0.9, Math.sin(a + 0.12) * 0.9, 0.006f);
					s.seg(Math.cos(a) * 0.45, Math.sin(a) * 0.45, Math.cos(a + 0.05) * 0.68, Math.sin(a + 0.05) * 0.68, 0.004f);
				}
				s.polygon(3, 0.3f, Math.PI / 2, 1, 0.005f);
			}
			case FROST -> { // six-armed snowflake
				s.polygon(6, 0.25f, 0, 1, 0.005f);
				for (int i = 0; i < 6; i++) {
					double a = i * Math.PI / 3, c = Math.cos(a), d = Math.sin(a);
					s.seg(c * 0.25, d * 0.25, c * 0.9, d * 0.9, 0.006f);
					for (double k : new double[] {0.5, 0.72})
						for (int side = -1; side <= 1; side += 2) {
							double b = a + side * 0.6, l = 0.32 * (1.1 - k);
							s.seg(c * k, d * k, c * k + Math.cos(b) * l, d * k + Math.sin(b) * l, 0.005f);
						}
				}
			}
			case LIGHTNING -> { // zigzag bolts
				s.ring(0, 0, 0.2f, 0.006f);
				double[] rad = {0.2, 0.42, 0.5, 0.72, 0.8, 0.95}, off = {0, 0.18, -0.08, 0.16, -0.06, 0.1};
				for (int i = 0; i < 5; i++) {
					double a = Math.PI / 2 + i * Math.PI * 2 / 5;
					for (int j = 0; j < rad.length - 1; j++)
						s.seg(Math.cos(a + off[j]) * rad[j], Math.sin(a + off[j]) * rad[j],
							Math.cos(a + off[j + 1]) * rad[j + 1], Math.sin(a + off[j + 1]) * rad[j + 1], 0.006f);
				}
			}
			case EARTH -> { // nested stone squares
				s.polygon(4, 0.9f, Math.PI / 4, 1, 0.007f);
				s.polygon(4, 0.64f, 0, 1, 0.006f);
				s.polygon(4, 0.45f, Math.PI / 4, 1, 0.006f);
				s.polygon(4, 0.18f, 0, 1, 0.006f);
				for (int i = 0; i < 4; i++) {
					double a = Math.PI / 4 + i * Math.PI / 2;
					s.seg(Math.cos(a) * 0.45, Math.sin(a) * 0.45, Math.cos(a) * 0.9, Math.sin(a) * 0.9, 0.004f);
				}
			}
			case NATURE -> { // six overlapping petals
				for (int i = 0; i < 6; i++) {
					double a = i * Math.PI / 3;
					s.ring((float) Math.cos(a) * 0.42f, (float) Math.sin(a) * 0.42f, 0.42f, 0.004f);
				}
				s.ring(0, 0, 0.42f, 0.005f);
				s.ring(0, 0, 0.1f, 0.008f);
			}
			case WATER -> { // rippling rings
				s.wave(96, a -> 0.78 + 0.07 * Math.sin(a * 8), 0.006f);
				s.wave(72, a -> 0.55 + 0.05 * Math.sin(a * 6 + 1), 0.005f);
				s.wave(48, a -> 0.32 + 0.04 * Math.sin(a * 4 + 2), 0.005f);
				s.ring(0, 0, 0.1f, 0.007f);
			}
			case AIR -> { // swirling spiral arms
				for (int arm = 0; arm < 4; arm++)
					for (int i = 0; i < 24; i++) {
						double t0 = i / 24.0, t1 = (i + 1) / 24.0, b = arm * Math.PI / 2;
						double r0 = 0.1 + 0.82 * t0, r1 = 0.1 + 0.82 * t1, a0 = b + t0 * 3.2, a1 = b + t1 * 3.2;
						s.seg(Math.cos(a0) * r0, Math.sin(a0) * r0, Math.cos(a1) * r1, Math.sin(a1) * r1, 0.006f);
					}
				s.ring(0, 0, 0.1f, 0.006f);
			}
			case LIGHT -> { // sunburst
				s.ring(0, 0, 0.3f, 0.007f);
				s.ring(0, 0, 0.2f, 0.004f);
				for (int i = 0; i < 16; i++) {
					double a = i * Math.PI / 8, l = i % 2 == 0 ? 0.92 : 0.7;
					s.seg(Math.cos(a) * 0.36, Math.sin(a) * 0.36, Math.cos(a) * l, Math.sin(a) * l, i % 2 == 0 ? 0.007f : 0.004f);
				}
			}
			case VOID -> { // an eye: two lids meeting at x = ±0.75, a pupil, and a ring of tears
				double rr = Math.sqrt(0.75 * 0.75 + 0.5 * 0.5), a0 = Math.asin(0.5 / rr);
				s.arc(0, -0.5, rr, a0, Math.PI - a0, 0.007f, 24);
				s.arc(0, 0.5, rr, -a0, -Math.PI + a0, 0.007f, 24);
				s.ring(0, 0, 0.24f, 0.007f);
				s.ring(0, 0, 0.06f, 0.04f);
				for (int i = 0; i < 12; i++) {
					double a = i * Math.PI / 6;
					s.ring((float) Math.cos(a) * 0.82f, (float) Math.sin(a) * 0.82f, 0.03f, 0.005f);
				}
			}
		}
	}

	private static NativeImage raster(Shapes s) {
		int n = 512;
		float aa = 3f / n;
		NativeImage img = new NativeImage(n, n, false);
		for (int py = 0; py < n; py++)
			for (int px = 0; px < n; px++) {
				float x = (px + 0.5f) / n * 2 - 1, y = (py + 0.5f) / n * 2 - 1, e = 9;
				for (float[] r : s.rings) {
					float dx = x - r[0], dy = y - r[1];
					e = Math.min(e, Math.abs((float) Math.sqrt(dx * dx + dy * dy) - r[2]) - r[3]);
				}
				for (float[] g : s.segs) {
					if (x < Math.min(g[0], g[2]) - 0.06f || x > Math.max(g[0], g[2]) + 0.06f
						|| y < Math.min(g[1], g[3]) - 0.06f || y > Math.max(g[1], g[3]) + 0.06f) continue;
					float vx = g[2] - g[0], vy = g[3] - g[1], wx = x - g[0], wy = y - g[1];
					float t = Math.max(0, Math.min(1, (wx * vx + wy * vy) / Math.max(1e-6f, vx * vx + vy * vy)));
					float dx = wx - vx * t, dy = wy - vy * t;
					e = Math.min(e, (float) Math.sqrt(dx * dx + dy * dy) - g[4]);
				}
				float core = Math.max(0, Math.min(1, 1 - e / aa)), halo = 0.45f * (float) Math.exp(-Math.max(0, e) / 0.025f);
				int v = (int) (255 * Math.min(1, core + halo * (1 - core)));
				img.setPixelRGBA(px, py, v << 24 | v << 16 | v << 8 | v);
			}
		return img;
	}
}
