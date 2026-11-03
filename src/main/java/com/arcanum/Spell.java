package com.arcanum;

import dev.chocoboy.cascade.engine.emitter.ShapeSpec;
import dev.chocoboy.cascade.engine.math.Vec3f;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public enum Spell {
	BOLT(Element.ARCANE, 1, 10, 10, 10, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			beam(level, hand, hit.getLocation(), ParticleTypes.END_ROD, ParticleTypes.WITCH);
			Vec3 p = hit.getLocation();
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 30, 0.1, 0.1, 0.1, 0.15);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2f, 1.4f);
			if (hit instanceof EntityHitResult e) hit(level, player, e.getEntity(), 8f);
		}
	},
	FROST(Element.FROST, 2, 16, 14, 15, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.SNOWFLAKE, ParticleTypes.ITEM_SNOWBALL);
			level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, 60, 0.3, 0.3, 0.3, 0.12);
			ring(level, p, 2, ParticleTypes.ITEM_SNOWBALL, 24);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5f, 1.6f);
			if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity t) {
				hit(level, player, t, 6f);
				t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3));
				t.setTicksFrozen(t.getTicksRequiredToFreeze() + 100);
			}
		}
	},
	LEAP(Element.AIR, 2, 14, 8, 20, 8) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			player.setDeltaMovement(player.getLookAngle().scale(1.8).add(0, 0.5, 0));
			player.hurtMarked = true; // makes the server push the new velocity to the client
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
			level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 30, 0.4, 0.1, 0.4, 0.05);
			ring(level, player.position().add(0, 0.1, 0), 1.2, ParticleTypes.END_ROD, 20);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1f, 1.5f);
		}
	},
	FLAME(Element.FIRE, 3, 32, 22, 30, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			beam(level, hand, hit.getLocation(), ParticleTypes.FLAME, ParticleTypes.SMALL_FLAME);
			Vec3 p = hit.getLocation();
			if (hit instanceof EntityHitResult e) {
				hit(level, player, e.getEntity(), 10f);
				e.getEntity().igniteForSeconds(6);
			}
			level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 120, 0.3, 0.3, 0.3, 0.35);
			ring(level, p, 4, ParticleTypes.LAVA, 24);
			level.explode(player, p.x, p.y, p.z, 3f * blast(), true, Level.ExplosionInteraction.TNT);
		}
	},
	BLINK(Element.VOID, 2, 22, 14, 40, 24) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			// Land in the air block in front of the face that was hit, never inside it.
			Vec3 dest = hit instanceof BlockHitResult b && b.getType() != HitResult.Type.MISS
				? Vec3.atBottomCenterOf(b.getBlockPos().relative(b.getDirection()))
				: hit.getLocation().subtract(player.getLookAngle());
			beam(level, hand, dest, ParticleTypes.REVERSE_PORTAL, ParticleTypes.PORTAL);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1, player.getZ(), 60, 0.3, 0.6, 0.3, 0.1);
			if (player instanceof ServerPlayer sp) sp.connection.teleport(dest.x, dest.y, dest.z, sp.getYRot(), sp.getXRot());
			player.resetFallDistance();
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, dest.x, dest.y + 1, dest.z, 60, 0.3, 0.6, 0.3, 0.1);
			level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 1.2f);
		}
	},
	WARD(Element.LIGHT, 3, 36, 26, 200, 8) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 3));
			player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 1));
			player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0));
			Vec3 c = player.position().add(0, 1, 0);
			for (int i = 0; i < 120; i++) {
				Vec3 d = new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian()).normalize().scale(1.6);
				level.sendParticles(ParticleTypes.END_ROD, c.x + d.x, c.y + d.y, c.z + d.z, 1, 0, 0, 0, 0);
			}
			level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y, c.z, 60, 0.4, 0.6, 0.4, 0.5);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(6), e -> e != player)) {
				e.setDeltaMovement(e.position().subtract(player.position()).normalize().scale(1.5).add(0, 0.4, 0));
				e.hurtMarked = true;
				hit(level, player, e, 4f);
			}
			level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5f, 1.4f);
		}
	},
	STORM(Element.LIGHTNING, 5, 65, 34, 60, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.END_ROD);
			lightning(level, player, p);
			List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(10),
				e -> e != player && e.isAlive());
			for (LivingEntity t : targets.subList(0, Math.min(6, targets.size()))) {
				beam(level, p, t.position().add(0, t.getBbHeight() / 2, 0), ParticleTypes.ELECTRIC_SPARK, ParticleTypes.ELECTRIC_SPARK);
				Fx.beam(level, p, t.position().add(0, t.getBbHeight() / 2, 0), Element.LIGHTNING, 0.12f);
				lightning(level, player, t.position());
				hit(level, player, t, 12f);
			}
			ring(level, p, 6, ParticleTypes.ELECTRIC_SPARK, 60);
			level.explode(player, p.x, p.y, p.z, 4f * blast(), false, Level.ExplosionInteraction.TNT);
		}
	},
	BLACK_HOLE(Element.VOID, 6, 95, 44, 100, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation().add(0, 1.5, 0);
			beam(level, hand, p, ParticleTypes.REVERSE_PORTAL, ParticleTypes.SQUID_INK);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 2f, 0.5f);
			for (int t = 0; t < 60; t += 2) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					level.sendParticles(ParticleTypes.PORTAL, p.x, p.y, p.z, 40, 2, 2, 2, 1);
					level.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 6, 0.2, 0.2, 0.2, 0.01);
					ring(level, p, 3.5 - tick * 0.05, ParticleTypes.SOUL_FIRE_FLAME, 30);
					for (Entity e : level.getEntities(player, new AABB(p, p).inflate(14), e -> !e.isSpectator())) {
						Vec3 d = p.subtract(e.position());
						if (d.lengthSqr() < 1) continue;
						e.setDeltaMovement(e.getDeltaMovement().scale(0.5).add(d.normalize().scale(0.35)));
						e.hurtMarked = true;
						if (tick % 10 == 0 && e instanceof LivingEntity l && d.length() < 4)
							hit(level, player, l, 3f);
					}
				});
			}
			Arcanum.schedule(62, () -> {
				level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 2, 0.5, 0.5, 0.5, 0);
				Fx.nova(level, p, Element.VOID, 8);
				level.explode(player, p.x, p.y, p.z, 6f * blast(), false, Level.ExplosionInteraction.TNT);
			});
		}
	},
	METEOR(Element.FIRE, 6, 120, 56, 120, 64) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.DRAGON_BREATH, ParticleTypes.REVERSE_PORTAL);
			ring(level, p, 8, ParticleTypes.SOUL_FIRE_FLAME, 80);
			ring(level, p, 5, ParticleTypes.DRAGON_BREATH, 50);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 1.5f, 0.6f);
			for (int i = 0; i < 9; i++) {
				// The first meteor is the big one in the centre; the rest fall around it at staggered heights.
				double angle = i * Math.PI * 2 / 8, r = i == 0 ? 0 : 4 + level.random.nextDouble() * 5;
				LargeFireball meteor = new LargeFireball(level, player, new Vec3(0, -1, 0), i == 0 ? 7 : 3);
				meteor.setPos(p.x + Math.cos(angle) * r, p.y + 30 + level.random.nextDouble() * 20, p.z + Math.sin(angle) * r);
				level.addFreshEntity(meteor);
				Fx.trail(level, meteor, Element.FIRE, i == 0 ? 1.6f : 0.9f, 200);
			}
		}
	},
	VOID_RAY(Element.VOID, 7, 150, 64, 160, 64) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation(), dir = p.subtract(hand).normalize();
			double len = hand.distanceTo(p);
			beam(level, hand, p, ParticleTypes.END_ROD, ParticleTypes.DRAGON_BREATH);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3f, 0.7f);
			for (Entity e : level.getEntities(player, new AABB(hand, p).inflate(2), e -> e instanceof LivingEntity)) {
				Vec3 rel = e.position().add(0, e.getBbHeight() / 2, 0).subtract(hand);
				double t = rel.dot(dir);
				if (t >= 0 && t <= len && rel.subtract(dir.scale(t)).length() < 2)
					hit(level, player, e, 20f);
			}
			// Explosions ripple along the ray, starting a safe distance from the caster.
			for (double d = 6; d <= len; d += 4) {
				Vec3 q = hand.add(dir.scale(d));
				Arcanum.schedule((int) (d / 4), () -> {
					level.sendParticles(ParticleTypes.SONIC_BOOM, q.x, q.y, q.z, 1, 0, 0, 0, 0);
					Fx.impact(level, q, Element.VOID, 2);
					level.explode(player, q.x, q.y, q.z, 4f * blast(), false, Level.ExplosionInteraction.TNT);
				});
			}
		}
	},
	EMBER(Element.FIRE, 1, 8, 8, 10, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 look = player.getLookAngle();
			for (int i = 0; i < 3; i++) {
				Vec3 dir = look.add(level.random.nextGaussian() * 0.06, level.random.nextGaussian() * 0.06, level.random.nextGaussian() * 0.06);
				SmallFireball ember = new SmallFireball(level, player, dir);
				ember.setPos(hand.x, hand.y, hand.z);
				level.addFreshEntity(ember);
				Fx.trail(level, ember, Element.FIRE, 0.35f, 60);
			}
			level.sendParticles(ParticleTypes.FLAME, hand.x, hand.y, hand.z, 20, 0.1, 0.1, 0.1, 0.08);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1f, 1.3f);
		}
	},
	STONE_SPIKE(Element.EARTH, 2, 16, 14, 16, 24) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			column(level, p, 3, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), 12);
			for (LivingEntity t : enemies(level, player, p, 2)) {
				hit(level, player, t, 9f);
				t.setDeltaMovement(t.getDeltaMovement().add(0, 0.9, 0));
				t.hurtMarked = true;
			}
			level.playSound(null, p.x, p.y, p.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 2f, 0.6f);
		}
	},
	SPARK(Element.LIGHTNING, 1, 10, 8, 14, 28) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.ELECTRIC_SPARK);
			if (hit instanceof EntityHitResult e) hit(level, player, e.getEntity(), 6f);
			List<LivingEntity> near = enemies(level, player, p, 6);
			for (LivingEntity t : near.subList(0, Math.min(3, near.size()))) {
				beam(level, p, t.position().add(0, t.getBbHeight() / 2, 0), ParticleTypes.ELECTRIC_SPARK, ParticleTypes.WAX_OFF);
				hit(level, player, t, 4f);
			}
			level.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6f, 1.8f);
		}
	},
	HEAL(Element.NATURE, 2, 20, 18, 60, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			for (Player ally : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(6))) {
				ally.heal(ally == player ? 8f : 4f);
				ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
				level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 2, ally.getZ(), 5, 0.4, 0.2, 0.4, 0);
			}
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1, player.getZ(), 40, 0.8, 0.8, 0.8, 0);
			ring(level, player.position().add(0, 0.1, 0), 2, ParticleTypes.COMPOSTER, 30);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.6f);
		}
	},
	GUST(Element.AIR, 1, 8, 6, 20, 10) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 look = player.getLookAngle();
			for (Entity e : level.getEntities(player, player.getBoundingBox().inflate(10), e -> !e.isSpectator())) {
				Vec3 to = e.position().subtract(player.position());
				if (to.length() > 10 || to.normalize().dot(look) < 0.6) continue;
				e.setDeltaMovement(look.scale(2.2).add(0, 0.4, 0));
				e.hurtMarked = true;
				if (e instanceof LivingEntity) hit(level, player, e, 2f);
			}
			for (double d = 1; d < 10; d += 0.5)
				level.sendParticles(ParticleTypes.CLOUD, hand.x + look.x * d, hand.y + look.y * d, hand.z + look.z * d, 3, d * 0.08, d * 0.08, d * 0.08, 0.02);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.2f, 2f);
		}
	},
	WATER_JET(Element.WATER, 1, 9, 8, 12, 24) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.SPLASH, ParticleTypes.BUBBLE);
			if (hit instanceof EntityHitResult e) {
				hit(level, player, e.getEntity(), 5f);
				e.getEntity().clearFire();
				e.getEntity().setDeltaMovement(player.getLookAngle().scale(1.5).add(0, 0.3, 0));
				e.getEntity().hurtMarked = true;
			}
			// Douses fires around the impact.
			for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(p).offset(-2, -2, -2), BlockPos.containing(p).offset(2, 2, 2)))
				if (level.getBlockState(b).getBlock() instanceof BaseFireBlock) level.removeBlock(b, false);
			level.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 80, 0.5, 0.3, 0.5, 0.3);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.5f, 1f);
		}
	},
	ILLUMINATE(Element.LIGHT, 1, 8, 10, 100, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0));
			for (LivingEntity e : enemies(level, player, player.position(), 32)) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0));
			level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.5, player.getZ(), 80, 0.2, 0.2, 0.2, 0.4);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 2f);
		}
	},
	FIRE_NOVA(Element.FIRE, 3, 34, 22, 60, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 c = player.position().add(0, 0.3, 0);
			for (int r = 1; r <= 8; r++) {
				int radius = r;
				Arcanum.schedule(r, () -> ring(level, c, radius, radius % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.LAVA, 12 * radius));
			}
			for (LivingEntity e : enemies(level, player, c, 8)) {
				hit(level, player, e, 10f);
				e.igniteForSeconds(5);
				push(e, c, 1.4, 0.5);
			}
			for (int i = 0; i < 16; i++) {
				double a = i * Math.PI * 2 / 16;
				fire(level, ground(level, c.x + Math.cos(a) * 5, c.y, c.z + Math.sin(a) * 5));
			}
			level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2f, 0.6f);
		}
	},
	ICE_SPIKES(Element.FROST, 3, 32, 22, 50, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.SNOWFLAKE, ParticleTypes.ITEM_SNOWBALL);
			for (int i = 0; i < 10; i++) {
				BlockPos base = ground(level, p.x + level.random.nextGaussian() * 2.5, p.y, p.z + level.random.nextGaussian() * 2.5);
				if (base == null) continue;
				int h = 2 + level.random.nextInt(3);
				for (int y = 0; y < h; y++) {
					BlockPos b = base.above(y);
					if (level.getBlockState(b).canBeReplaced()) level.setBlockAndUpdate(b, Blocks.PACKED_ICE.defaultBlockState());
				}
			}
			for (LivingEntity e : enemies(level, player, p, 5)) {
				hit(level, player, e, 10f);
				e.setTicksFrozen(e.getTicksRequiredToFreeze() + 140);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 3));
			}
			level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + 1, p.z, 150, 2.5, 1.5, 2.5, 0.05);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2f, 0.6f);
		}
	},
	STONE_WALL(Element.EARTH, 3, 28, 16, 80, 16) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation(), look = player.getLookAngle();
			Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
			for (int i = -3; i <= 3; i++) {
				BlockPos base = ground(level, p.x + side.x * i, p.y, p.z + side.z * i);
				if (base == null) continue;
				for (int y = 0; y < 3; y++) {
					BlockPos b = base.above(y);
					if (level.getBlockState(b).canBeReplaced()) level.setBlockAndUpdate(b, Blocks.COBBLESTONE.defaultBlockState());
				}
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, 15, 0.3, 1, 0.3, 0.1);
			}
			level.playSound(null, p.x, p.y, p.z, SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 2f, 0.5f);
		}
	},
	ENTANGLE(Element.NATURE, 3, 30, 20, 60, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.COMPOSTER, ParticleTypes.HAPPY_VILLAGER);
			for (LivingEntity e : enemies(level, player, p, 5)) {
				hit(level, player, e, 4f);
				e.setDeltaMovement(Vec3.ZERO);
				e.hurtMarked = true;
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 6));
				e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
				ring(level, e.position().add(0, 0.2, 0), 0.8, ParticleTypes.COMPOSTER, 16);
			}
			level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, p.x, p.y + 1, p.z, 80, 3, 1, 3, 0);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.GRASS_BREAK, SoundSource.PLAYERS, 2f, 0.5f);
		}
	},
	TIDAL_WAVE(Element.WATER, 4, 42, 24, 50, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 dir = new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z).normalize(), side = new Vec3(-dir.z, 0, dir.x);
			Vec3 start = player.position();
			for (int d = 1; d <= 14; d++) {
				Vec3 c = start.add(dir.scale(d));
				Arcanum.schedule(d, () -> {
					for (double s = -2.5; s <= 2.5; s += 0.5)
						level.sendParticles(ParticleTypes.SPLASH, c.x + side.x * s, c.y + 0.5, c.z + side.z * s, 6, 0.1, 0.6, 0.1, 0.2);
					level.sendParticles(ParticleTypes.BUBBLE_POP, c.x, c.y + 1, c.z, 20, 2, 0.8, 2, 0.1);
					for (LivingEntity e : enemies(level, player, c, 2.5)) {
						hit(level, player, e, 6f);
						e.clearFire();
						e.setDeltaMovement(dir.scale(1.4).add(0, 0.35, 0));
						e.hurtMarked = true;
					}
				});
			}
			level.playSound(null, start.x, start.y, start.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 2f, 0.6f);
		}
	},
	THUNDER_STRIKE(Element.LIGHTNING, 4, 40, 20, 30, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			lightning(level, player, p);
			Arcanum.schedule(8, () -> lightning(level, player, p));
			for (LivingEntity e : enemies(level, player, p, 3)) hit(level, player, e, 10f);
			ring(level, p, 3, ParticleTypes.ELECTRIC_SPARK, 40);
		}
	},
	SMITE(Element.LIGHT, 4, 40, 22, 30, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			holyStrike(level, player, hit.getLocation(), 12f, 2.5);
		}
	},
	CYCLONE(Element.AIR, 4, 44, 24, 60, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			level.playSound(null, p.x, p.y, p.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 2f, 0.8f);
			for (int t = 0; t < 40; t += 2) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					spiral(level, p, tick, 3, ParticleTypes.CLOUD);
					for (Entity e : level.getEntities(player, new AABB(p, p).inflate(6, 8, 6), e -> !e.isSpectator())) {
						Vec3 in = p.subtract(e.position()).multiply(1, 0, 1);
						Vec3 swirl = new Vec3(-in.z, 0, in.x).normalize().scale(0.3);
						e.setDeltaMovement(in.scale(0.08).add(swirl).add(0, 0.25, 0));
						e.hurtMarked = true;
					}
				});
			}
		}
	},
	CURSE(Element.VOID, 2, 22, 14, 40, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.SOUL, ParticleTypes.SQUID_INK);
			for (LivingEntity e : enemies(level, player, p, 3)) {
				hit(level, player, e, 4f);
				e.addEffect(new MobEffectInstance(MobEffects.WITHER, 160, 1));
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
				e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
			}
			level.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y + 1, p.z, 40, 1, 1, 1, 0.02);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 1f, 1.5f);
		}
	},
	INFERNO(Element.FIRE, 6, 100, 46, 120, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.FLAME, ParticleTypes.LAVA);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 3f, 0.4f);
			for (int t = 0; t < 60; t += 5) {
				Arcanum.schedule(t, () -> {
					double x = p.x + level.random.nextGaussian() * 4, z = p.z + level.random.nextGaussian() * 4;
					level.sendParticles(ParticleTypes.FLAME, x, p.y + 1, z, 60, 0.5, 1, 0.5, 0.15);
					level.explode(player, x, p.y, z, 2f * blast(), true, Level.ExplosionInteraction.TNT);
				});
			}
			for (int i = 0; i < 30; i++) fire(level, ground(level, p.x + level.random.nextGaussian() * 5, p.y, p.z + level.random.nextGaussian() * 5));
			for (LivingEntity e : enemies(level, player, p, 7)) e.igniteForSeconds(10);
			ring(level, p, 7, ParticleTypes.LAVA, 60);
		}
	},
	BLIZZARD(Element.FROST, 5, 70, 38, 120, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			level.playSound(null, p.x, p.y, p.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 2f, 0.5f);
			for (int t = 0; t < 100; t += 5) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + 5, p.z, 120, 8, 2, 8, 0.05);
					level.sendParticles(ParticleTypes.ITEM_SNOWBALL, p.x, p.y + 1, p.z, 40, 8, 1, 8, 0.05);
					if (tick % 10 != 0) return;
					for (LivingEntity e : enemies(level, player, p, 8)) {
						hit(level, player, e, 3f);
						e.setTicksFrozen(e.getTicksRequiredToFreeze() + 60);
						e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
					}
					freeze(level, BlockPos.containing(p.x + level.random.nextGaussian() * 5, p.y, p.z + level.random.nextGaussian() * 5), 2);
				});
			}
		}
	},
	EARTHQUAKE(Element.EARTH, 6, 100, 46, 120, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 c = player.position();
			level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_EMERGE, SoundSource.PLAYERS, 2f, 0.6f);
			for (int r = 4; r <= 13; r += 3) {
				int radius = r;
				Arcanum.schedule(r * 2, () -> {
					int n = radius * 2;
					for (int i = 0; i < n; i++) {
						double a = i * Math.PI * 2 / n;
						double x = c.x + Math.cos(a) * radius, z = c.z + Math.sin(a) * radius;
						level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), x, c.y + 0.2, z, 8, 0.4, 0.2, 0.4, 0.2);
						if (i % 3 == 0) level.explode(player, x, c.y, z, 2.2f * blast(), false, Level.ExplosionInteraction.TNT);
					}
					for (LivingEntity e : enemies(level, player, c, radius + 1)) {
						if (e.distanceToSqr(c) < (radius - 2) * (radius - 2)) continue;
						hit(level, player, e, 8f);
						e.setDeltaMovement(e.getDeltaMovement().add(0, 0.9, 0));
						e.hurtMarked = true;
					}
				});
			}
		}
	},
	MAELSTROM(Element.WATER, 5, 65, 36, 100, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.SPLASH, ParticleTypes.BUBBLE);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 3f, 0.4f);
			for (int t = 0; t < 80; t += 2) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					for (double r = 1; r <= 7; r += 2) ring(level, p.add(0, 0.2 + r * 0.15, 0), r, tick % 4 == 0 ? ParticleTypes.SPLASH : ParticleTypes.BUBBLE_POP, (int) (8 * r));
					for (Entity e : level.getEntities(player, new AABB(p, p).inflate(10), e -> !e.isSpectator())) {
						Vec3 in = p.subtract(e.position());
						if (in.lengthSqr() < 0.5) continue;
						Vec3 swirl = new Vec3(-in.z, 0, in.x).normalize().scale(0.25);
						e.setDeltaMovement(e.getDeltaMovement().scale(0.5).add(in.normalize().scale(0.25)).add(swirl));
						e.hurtMarked = true;
						if (e instanceof LivingEntity l) {
							l.clearFire();
							if (tick % 10 == 0 && in.length() < 4) hit(level, player, l, 4f);
						}
					}
				});
			}
		}
	},
	VERDANT_BLOOM(Element.NATURE, 4, 48, 28, 200, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 c = player.position();
			for (Player ally : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(8))) {
				ally.heal(12f);
				ally.removeEffect(MobEffects.POISON);
				ally.removeEffect(MobEffects.WITHER);
				ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
				level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 2, ally.getZ(), 8, 0.5, 0.3, 0.5, 0);
			}
			for (LivingEntity e : enemies(level, player, c, 8)) e.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 1));
			// Bone meal everything around: grass, flowers and crops spring up.
			ItemStack meal = new ItemStack(Items.BONE_MEAL, 64);
			for (int i = 0; i < 40; i++) {
				BlockPos b = ground(level, c.x + level.random.nextGaussian() * 4, c.y, c.z + level.random.nextGaussian() * 4);
				if (b == null) continue;
				BoneMealItem.growCrop(meal, level, b);
				BoneMealItem.growCrop(meal, level, b.below());
				meal.setCount(64);
			}
			for (int r = 2; r <= 8; r += 2) ring(level, c.add(0, 0.1, 0), r, ParticleTypes.HAPPY_VILLAGER, 10 * r);
			level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, c.x, c.y + 2, c.z, 150, 6, 2, 6, 0);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.BONE_MEAL_USE, SoundSource.PLAYERS, 2f, 0.7f);
		}
	},
	SUNBEAM(Element.LIGHT, 5, 62, 32, 80, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			for (int t = 0; t < 10; t++) {
				int tick = t;
				Arcanum.schedule(t, () -> column(level, p.add(0, 20 - tick * 2, 0), 2, ParticleTypes.END_ROD, 6));
			}
			Arcanum.schedule(10, () -> {
				holyStrike(level, player, p, 16f, 4);
				level.explode(player, p.x, p.y, p.z, 2.5f * blast(), false, Level.ExplosionInteraction.TNT);
			});
		}
	},
	TORNADO(Element.AIR, 5, 70, 36, 120, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 start = hit.getLocation(), dir = new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z).normalize();
			level.playSound(null, start.x, start.y, start.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 3f, 0.5f);
			for (int t = 0; t < 100; t += 2) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					Vec3 c = start.add(dir.scale(tick * 0.12));
					spiral(level, c, tick, 8, ParticleTypes.CLOUD);
					level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y + 2, c.z, 2, 1, 2, 1, 0);
					for (Entity e : level.getEntities(player, new AABB(c, c).inflate(4, 10, 4), e -> !e.isSpectator())) {
						Vec3 in = c.subtract(e.position()).multiply(1, 0, 1);
						e.setDeltaMovement(in.scale(0.15).add(new Vec3(-in.z, 0, in.x).normalize().scale(0.45)).add(0, 0.35, 0));
						e.hurtMarked = true;
						if (tick % 10 == 0 && e instanceof LivingEntity) hit(level, player, e, 2f);
					}
				});
			}
		}
	},
	ABSOLUTE_ZERO(Element.FROST, 6, 115, 54, 200, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 c = player.position();
			freeze(level, player.blockPosition(), 12);
			for (LivingEntity e : enemies(level, player, c, 12)) {
				hit(level, player, e, 20f);
				e.setTicksFrozen(e.getTicksRequiredToFreeze() + 300);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 5));
			}
			for (int r = 1; r <= 12; r++) {
				int radius = r;
				Arcanum.schedule(r, () -> {
					ring(level, c.add(0, 0.3, 0), radius, ParticleTypes.SNOWFLAKE, 12 * radius);
					ring(level, c.add(0, 1.5, 0), radius, ParticleTypes.ITEM_SNOWBALL, 6 * radius);
				});
			}
			level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3f, 0.3f);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 3f, 0.5f);
		}
	},
	JUDGMENT(Element.LIGHT, 7, 145, 62, 200, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			ring(level, p.add(0, 0.2, 0), 7, ParticleTypes.END_ROD, 80);
			for (int i = 0; i <= 8; i++) {
				double a = i * Math.PI * 2 / 8, r = i == 8 ? 0 : 6;
				Vec3 q = p.add(Math.cos(a) * r, 0, Math.sin(a) * r);
				Arcanum.schedule(i * 5, () -> {
					holyStrike(level, player, q, 18f, 3);
					level.explode(player, q.x, q.y, q.z, 3f * blast(), false, Level.ExplosionInteraction.TNT);
				});
			}
			Arcanum.schedule(45, () -> player.heal(10f));
		}
	},
	TEMPEST(Element.LIGHTNING, 7, 155, 68, 240, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			level.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 4f, 0.6f);
			for (int t = 0; t < 100; t += 4) {
				Arcanum.schedule(t, () -> {
					List<LivingEntity> targets = enemies(level, player, p, 16);
					Vec3 at = !targets.isEmpty() && level.random.nextBoolean()
						? targets.get(level.random.nextInt(targets.size())).position()
						: p.add(level.random.nextGaussian() * 8, 0, level.random.nextGaussian() * 8);
					lightning(level, player, at);
					for (LivingEntity e : enemies(level, player, at, 2)) hit(level, player, e, 6f);
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 40, 1, 1, 1, 0.3);
				});
			}
		}
	},
	CATACLYSM(Element.EARTH, 7, 160, 72, 240, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			level.playSound(null, p.x, p.y, p.z, SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 3f, 0.5f);
			level.explode(player, p.x, p.y, p.z, 4f * blast(), false, Level.ExplosionInteraction.TNT);
			// The ground tears apart: surface blocks are flung into the air and rain back down.
			for (int i = 0; i < 50; i++) {
				BlockPos top = ground(level, p.x + level.random.nextGaussian() * 4, p.y, p.z + level.random.nextGaussian() * 4);
				if (top == null) continue;
				BlockPos b = top.below();
				BlockState state = level.getBlockState(b);
				float hardness = state.getDestroySpeed(level, b);
				if (state.isAir() || hardness < 0 || hardness > 30 || level.getBlockEntity(b) != null) continue;
				FallingBlockEntity rock = FallingBlockEntity.fall(level, b, state);
				rock.setDeltaMovement(level.random.nextGaussian() * 0.3, 0.8 + level.random.nextDouble() * 0.6, level.random.nextGaussian() * 0.3);
			}
			for (int i = 0; i < 4; i++) {
				double a = i * Math.PI / 2;
				Vec3 q = p.add(Math.cos(a) * 5, 0, Math.sin(a) * 5);
				Arcanum.schedule(10 + i * 4, () -> level.explode(player, q.x, q.y, q.z, 3f * blast(), false, Level.ExplosionInteraction.TNT));
			}
			for (LivingEntity e : enemies(level, player, p, 9)) {
				hit(level, player, e, 14f);
				e.setDeltaMovement(e.getDeltaMovement().add(0, 1.2, 0));
				e.hurtMarked = true;
			}
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), p.x, p.y + 1, p.z, 300, 5, 1, 5, 0.3);
		}
	},
	// ---- Secret ultimates (circle VII, archmage staff only) ----
	SUPERNOVA(Element.FIRE, 7, 220, 100, 900, 56) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 ground = hit.getLocation(), sun = ground.add(0, 7, 0);
			beam(level, hand, sun, ParticleTypes.FLAME, ParticleTypes.LAVA);
			level.playSound(null, sun.x, sun.y, sun.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 4f, 0.5f);
			// Phase 1: a small sun swells for 3 s, drawing in and scorching everything around it.
			for (int t = 0; t < 60; t += 2) {
				double r = 0.6 + t * 0.05;
				Arcanum.schedule(t, () -> {
					sphere(level, sun, r, ParticleTypes.FLAME, 60);
					if ((int) (r * 20) % 10 == 2) Fx.implode(level, sun, Element.FIRE, (float) r + 3);
					sphere(level, sun, r * 0.6, ParticleTypes.LAVA, 8);
					ring(level, ground.add(0, 0.2, 0), r * 3, ParticleTypes.SMALL_FLAME, 40);
					for (LivingEntity e : enemies(level, player, sun, 18)) {
						e.setDeltaMovement(e.getDeltaMovement().add(sun.subtract(e.position()).normalize().scale(0.12)));
						e.hurtMarked = true;
						if (e.distanceToSqr(sun) < (r + 4) * (r + 4)) e.igniteForSeconds(4);
					}
				});
			}
			// Phase 2: it collapses into a blinding point.
			Arcanum.schedule(60, () -> level.playSound(null, sun.x, sun.y, sun.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 4f, 0.6f));
			for (int t = 60; t < 72; t++) {
				double r = 3.6 * (72 - t) / 12.0;
				Arcanum.schedule(t, () -> sphere(level, sun, r, ParticleTypes.END_ROD, 50));
			}
			// Phase 3: detonation, then a burning shockwave rolls outward.
			Arcanum.schedule(72, () -> {
				level.sendParticles(ParticleTypes.FLASH, sun.x, sun.y, sun.z, 3, 0, 0, 0, 0);
				Fx.nova(level, sun, Element.FIRE, 22);
				level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, sun.x, sun.y - 3, sun.z, 6, 3, 2, 3, 0);
				level.explode(player, ground.x, ground.y, ground.z, 8f * blast(), true, Level.ExplosionInteraction.TNT);
				level.playSound(null, sun.x, sun.y, sun.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 6f, 0.4f);
			});
			java.util.Set<Entity> burnt = new java.util.HashSet<>();
			for (int r = 2; r <= 22; r++) {
				int radius = r;
				Arcanum.schedule(72 + r, () -> {
					ring(level, ground.add(0, 0.4, 0), radius, ParticleTypes.FLAME, 10 * radius);
					ring(level, ground.add(0, 1.2, 0), radius, ParticleTypes.LARGE_SMOKE, 3 * radius);
					for (int k = 0; k < radius / 3; k++) {
						double a = level.random.nextDouble() * Math.PI * 2;
						fire(level, ground(level, ground.x + Math.cos(a) * radius, ground.y, ground.z + Math.sin(a) * radius));
					}
					for (LivingEntity e : enemies(level, player, ground, radius))
						if (burnt.add(e)) {
							hit(level, player, e, 30f * (1 - radius / 30f));
							e.igniteForSeconds(10);
							push(e, ground, 1.6, 0.7);
						}
				});
			}
			for (int i = 0; i < 6; i++) {
				double a = i * Math.PI / 3;
				Vec3 q = ground.add(Math.cos(a) * 9, 0, Math.sin(a) * 9);
				Arcanum.schedule(80 + i * 3, () -> level.explode(player, q.x, q.y, q.z, 4f * blast(), true, Level.ExplosionInteraction.TNT));
			}
		}
	},
	SINGULARITY(Element.VOID, 7, 240, 110, 900, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation().add(0, 3, 0);
			beam(level, hand, p, ParticleTypes.REVERSE_PORTAL, ParticleTypes.SQUID_INK);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 4f, 0.5f);
			// For 5 s the singularity devours its surroundings: creatures, items and the ground itself.
			for (int t = 0; t < 100; t += 2) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					sphere(level, p, 1.2, ParticleTypes.SQUID_INK, 30);
					sphere(level, p, 1.5, ParticleTypes.REVERSE_PORTAL, 20);
					// Two tilted, counter-rotating accretion rings.
					for (int i = 0; i < 48; i++) {
						double a = i * Math.PI * 2 / 48 + tick * 0.15, b = -a * 1.3;
						level.sendParticles(ParticleTypes.PORTAL, p.x + Math.cos(a) * 5, p.y + Math.sin(a) * 1.5, p.z + Math.sin(a) * 5, 1, 0, 0, 0, 0);
						level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x + Math.cos(b) * 3, p.y - Math.sin(b) * 1.2, p.z + Math.sin(b) * 3, 1, 0, 0, 0, 0);
					}
					for (Entity e : level.getEntities(player, new AABB(p, p).inflate(24), e -> !e.isSpectator())) {
						Vec3 d = p.subtract(e.position());
						double dist = d.length();
						if (dist < 0.8) continue;
						e.setDeltaMovement(e.getDeltaMovement().scale(0.6).add(d.normalize().scale(Math.min(0.9, 4 / dist))));
						e.hurtMarked = true;
						if (tick % 10 == 0 && e instanceof LivingEntity l && dist < 4) hit(level, player, l, 5f);
					}
					if (tick % 4 == 0) tear(level, p, 12);
					if (tick % 10 == 0) Fx.implode(level, p, Element.VOID, 7);
					if (tick % 20 == 0) level.playSound(null, p.x, p.y, p.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 4f, 0.5f);
				});
			}
			// Implosion, a heartbeat of silence, then everything is released at once.
			Arcanum.schedule(100, () -> {
				for (int r = 8; r > 0; r--) sphere(level, p, r, ParticleTypes.REVERSE_PORTAL, 20 * r);
				for (Entity e : level.getEntities(player, new AABB(p, p).inflate(10), e -> !e.isSpectator())) {
					e.setDeltaMovement(p.subtract(e.position()).scale(0.4));
					e.hurtMarked = true;
				}
			});
			Arcanum.schedule(110, () -> {
				level.sendParticles(ParticleTypes.SONIC_BOOM, p.x, p.y, p.z, 12, 3, 3, 3, 0);
				Fx.nova(level, p, Element.VOID, 14);
				level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 8, 4, 3, 4, 0);
				for (LivingEntity e : enemies(level, player, p, 10)) hit(level, player, e, 30f);
				level.explode(player, p.x, p.y, p.z, 10f * blast(), false, Level.ExplosionInteraction.TNT);
				level.playSound(null, p.x, p.y, p.z, SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 4f, 0.6f);
			});
		}
	},
	CHRONOSTASIS(Element.ARCANE, 7, 200, 80, 900, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 c = player.position();
			// Everything nearby (mobs, arrows, falling blocks) is pinned in place; velocities are restored when time resumes.
			java.util.Map<Entity, Vec3[]> frozen = new java.util.HashMap<>();
			for (Entity e : level.getEntities(player, new AABB(c, c).inflate(28), e -> !e.isSpectator() && !(e instanceof Player p && p.isCreative())))
				frozen.put(e, new Vec3[] {e.position(), e.getDeltaMovement()});
			player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 2));
			player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 1));
			level.playSound(null, c.x, c.y, c.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 4f, 0.5f);
			dev.chocoboy.cascade.Vfx.dome(level, c, 28, Fx.palette(Element.ARCANE)[1], 120);
			for (int r = 1; r <= 28; r += 3) {
				int radius = r;
				Arcanum.schedule(r / 3, () -> ring(level, c.add(0, 0.3, 0), radius, ParticleTypes.ENCHANT, 8 * radius));
			}
			for (int t = 0; t < 120; t++) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					Vec3 o = player.position().add(0, 0.2, 0);
					// A clock face under the caster: twelve marks, a fast hand and a slow hand.
					if (tick % 4 == 0) for (int h = 0; h < 12; h++) {
						double a = h * Math.PI / 6;
						level.sendParticles(ParticleTypes.END_ROD, o.x + Math.cos(a) * 3, o.y, o.z + Math.sin(a) * 3, 1, 0, 0, 0, 0);
					}
					for (double d = 0; d < 2.6; d += 0.25) {
						double fast = tick * 0.3, slow = tick * 0.025;
						level.sendParticles(ParticleTypes.WITCH, o.x + Math.cos(fast) * d, o.y, o.z + Math.sin(fast) * d, 1, 0, 0, 0, 0);
						if (d < 1.6) level.sendParticles(ParticleTypes.ENCHANTED_HIT, o.x + Math.cos(slow) * d, o.y, o.z + Math.sin(slow) * d, 1, 0, 0, 0, 0);
					}
					if (tick % 10 == 0) level.playSound(null, o.x, o.y, o.z, SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 2f, tick % 20 == 0 ? 0.6f : 0.9f);
					for (var f : frozen.entrySet()) {
						Entity e = f.getKey();
						if (!e.isAlive()) continue;
						Vec3 at = f.getValue()[0];
						e.teleportTo(at.x, at.y, at.z);
						e.setDeltaMovement(Vec3.ZERO);
						e.resetFallDistance();
						e.hurtMarked = true;
						if (e instanceof LivingEntity l) {
							l.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 5, 255, false, false));
							if (tick % 10 == 0) level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + l.getBbHeight() / 2, at.z, 6, 0.3, 0.4, 0.3, 0);
						}
					}
				});
			}
			// Time resumes: every frozen creature is struck by an arcane blade, one after another.
			Arcanum.schedule(120, () -> {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 4f, 0.5f);
				int i = 0;
				for (var f : frozen.entrySet()) {
					Entity e = f.getKey();
					if (!e.isAlive()) continue;
					e.setDeltaMovement(f.getValue()[1]);
					e.hurtMarked = true;
					if (!(e instanceof LivingEntity l)) continue;
					Arcanum.schedule(i++ * 2, () -> {
						Vec3 to = l.position().add(0, l.getBbHeight() / 2, 0);
						beam(level, player.position().add(0, 1.2, 0), to, ParticleTypes.END_ROD, ParticleTypes.WITCH);
						Fx.beam(level, player.position().add(0, 1.2, 0), to, Element.ARCANE, 0.15f);
						Fx.impact(level, to, Element.ARCANE, 1.5f);
						level.sendParticles(ParticleTypes.SWEEP_ATTACK, to.x, to.y, to.z, 3, 0.3, 0.3, 0.3, 0);
						hit(level, player, l, 28f);
						level.playSound(null, to.x, to.y, to.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5f, 0.8f);
					});
				}
			});
		}
	},
	RAGNAROK(Element.LIGHTNING, 7, 230, 100, 900, 64) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 target = hit.getLocation();
			// The caster ascends as a storm god for 10 s, then calls down a final hammer blow.
			level.setWeatherParameters(0, 1200, true, true);
			player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1));
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 260, 0));
			player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 260, 3));
			player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 260, 0));
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 5f, 0.5f);
			for (int t = 0; t < 200; t += 2) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					Vec3 me = player.position();
					for (int k = 0; k < 4; k++) {
						double a = tick * 0.25 + k * Math.PI / 2;
						level.sendParticles(ParticleTypes.ELECTRIC_SPARK, me.x + Math.cos(a) * 1.4, me.y + 1 + Math.sin(tick * 0.2 + k) * 0.8, me.z + Math.sin(a) * 1.4, 2, 0, 0, 0, 0);
					}
					if (tick % 10 != 0) return;
					// Chain lightning: from the caster to the nearest enemy, then hop to the next, up to 6 links.
					List<LivingEntity> foes = enemies(level, player, me, 24);
					Vec3 from = me.add(0, 1, 0);
					for (int n = 0; n < 6 && !foes.isEmpty(); n++) {
						Vec3 f = from;
						LivingEntity next = foes.stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(f))).get();
						foes.remove(next);
						Vec3 to = next.position().add(0, next.getBbHeight() / 2, 0);
						beam(level, from, to, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.END_ROD);
						Fx.beam(level, from, to, Element.LIGHTNING, 0.15f);
						if (n == 0) lightning(level, player, next.position());
						hit(level, player, next, 8f);
						from = to;
					}
				});
			}
			Arcanum.schedule(150, () -> {
				ring(level, target.add(0, 0.2, 0), 10, ParticleTypes.ELECTRIC_SPARK, 100);
				level.playSound(null, target.x, target.y, target.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 4f, 0.8f);
			});
			for (int t = 150; t < 200; t += 5) {
				int tick = t;
				Arcanum.schedule(t, () -> column(level, target, 30 - (200 - tick) * 0.4, ParticleTypes.END_ROD, 3));
			}
			Arcanum.schedule(200, () -> {
				for (int i = 0; i < 9; i++) {
					double a = i * Math.PI * 2 / 8, r = i == 8 ? 0 : 7;
					lightning(level, player, target.add(Math.cos(a) * r, 0, Math.sin(a) * r));
				}
				column(level, target, 40, ParticleTypes.ELECTRIC_SPARK, 4);
				Fx.beam(level, target.add(0, 40, 0), target, Element.LIGHTNING, 1.5f);
				Fx.nova(level, target, Element.LIGHTNING, 16);
				level.sendParticles(ParticleTypes.FLASH, target.x, target.y + 2, target.z, 2, 0, 0, 0, 0);
				level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, target.x, target.y, target.z, 5, 3, 1, 3, 0);
				for (LivingEntity e : enemies(level, player, target, 12)) {
					hit(level, player, e, 35f);
					push(e, target, 2, 1);
				}
				level.explode(player, target.x, target.y, target.z, 7f * blast(), false, Level.ExplosionInteraction.TNT);
			});
		}
	},
	// ---- Secret world-scale spells (~100 blocks across, they cost a full mana bar) ----
	APOCALYPSE(Element.FIRE, 7, 250, 140, 1200, 120) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.FLAME, ParticleTypes.LAVA);
			for (int r = 10; r <= 50; r += 10) far(level, ParticleTypes.FLAME, p, r, 8 * r);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 8f, 0.5f);
			// For 10 s the sky rains meteors over a 100-block-wide area; every tenth one is a giant.
			for (int t = 0; t < 200; t += 3) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					double a = level.random.nextDouble() * Math.PI * 2, r = Math.sqrt(level.random.nextDouble()) * 50;
					boolean giant = tick % 30 == 0;
					LargeFireball meteor = new LargeFireball(level, player, new Vec3(level.random.nextGaussian() * 0.1, -1, level.random.nextGaussian() * 0.1), giant ? 7 : 4);
					meteor.setPos(p.x + Math.cos(a) * r, p.y + 60 + level.random.nextDouble() * 20, p.z + Math.sin(a) * r);
					level.addFreshEntity(meteor);
					Fx.trail(level, meteor, Element.FIRE, giant ? 1.6f : 1f, 200);
					if (tick % 20 == 0) far(level, ParticleTypes.LAVA, p, 50, 120);
				});
			}
		}
	},
	DELUGE(Element.WATER, 7, 250, 140, 1200, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 dir = player.getLookAngle().multiply(1, 0, 1).normalize(), side = new Vec3(-dir.z, 0, dir.x), origin = player.position();
			level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 6f, 0.5f);
			java.util.Set<Entity> struck = new java.util.HashSet<>();
			// A 100-block-wide, 14-block-high wave rolls 100 blocks forward, hugging the terrain.
			for (int d = 4; d <= 100; d++) {
				int dist = d;
				Arcanum.schedule(d - 4, () -> {
					Vec3 front = origin.add(dir.scale(dist));
					for (int i = 0; i < 160; i++) {
						Vec3 q = front.add(side.scale(level.random.nextDouble() * 100 - 50));
						int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(q.x), (int) Math.floor(q.z));
						double h = level.random.nextDouble() * 14;
						farAt(level, h > 12 ? ParticleTypes.CLOUD : ParticleTypes.SPLASH, q.x, base + h, q.z, 4, 0.3, 0.3, 0.3, 0.05);
						if (i % 8 == 0) farAt(level, ParticleTypes.BUBBLE_POP, q.x, base + 1, q.z, 3, 0.5, 0.5, 0.5, 0.1);
						// The wave flattens plants, leaves, snow and fire in its path.
						BlockPos b = BlockPos.containing(q.x, base - 1, q.z);
						BlockState s = level.getBlockState(b);
						if (i % 4 == 0 && (s.canBeReplaced() || s.is(net.minecraft.tags.BlockTags.LEAVES)) && !s.getFluidState().isSource())
							level.destroyBlock(b, false);
					}
					AABB slab = new AABB(front.subtract(side.scale(50)), front.add(side.scale(50))).inflate(2, 20, 2);
					for (Entity e : level.getEntities(player, slab, e -> !e.isSpectator())) {
						e.setDeltaMovement(dir.scale(1.6).add(0, 0.35, 0));
						e.hurtMarked = true;
						e.clearFire();
						if (e instanceof LivingEntity l && struck.add(l)) {
							hit(level, player, l, 22f);
							l.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
						}
					}
					if (dist % 10 == 0) level.playSound(null, front.x, front.y, front.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 8f, 0.5f);
				});
			}
		}
	},
	ICE_AGE(Element.FROST, 7, 250, 140, 1200, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 c = player.position();
			level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 8f, 0.4f);
			java.util.Set<Entity> frozen = new java.util.HashSet<>();
			// A frost front spreads out to 50 blocks: water freezes, lava hardens, snow covers the land.
			for (int r = 1; r <= 50; r++) {
				int radius = r;
				Arcanum.schedule(r, () -> {
					far(level, ParticleTypes.SNOWFLAKE, c.add(0, 0.5, 0), radius, 6 * radius);
					far(level, ParticleTypes.ITEM_SNOWBALL, c.add(0, 2.5, 0), radius, 2 * radius);
					for (double a = 0; a < Math.PI * 2; a += 0.8 / radius) {
						int x = (int) Math.floor(c.x + Math.cos(a) * radius), z = (int) Math.floor(c.z + Math.sin(a) * radius);
						BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z), below = top.below();
						BlockState s = level.getBlockState(below);
						if (s.is(Blocks.WATER) && s.getFluidState().isSource()) level.setBlockAndUpdate(below, Blocks.ICE.defaultBlockState());
						else if (s.is(Blocks.LAVA) && s.getFluidState().isSource()) level.setBlockAndUpdate(below, Blocks.OBSIDIAN.defaultBlockState());
						else if (s.getBlock() instanceof BaseFireBlock) level.removeBlock(below, false);
						else if (level.getBlockState(top).isAir() && Blocks.SNOW.defaultBlockState().canSurvive(level, top))
							level.setBlockAndUpdate(top, Blocks.SNOW.defaultBlockState());
					}
					for (LivingEntity e : enemies(level, player, c, radius))
						if (e.distanceToSqr(c) <= radius * radius && frozen.add(e)) {
							hit(level, player, e, 24f);
							e.setTicksFrozen(e.getTicksRequiredToFreeze() + 400);
							e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 300, 6));
							farAt(level, ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + 1, e.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
						}
					if (radius % 10 == 0) level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 6f, 0.3f + radius / 100f);
				});
			}
		}
	},
	ANNIHILATION(Element.VOID, 7, 250, 160, 1200, 96) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			BlockPos c = BlockPos.containing(p);
			// The caster is shielded from their own blasts and the fall into the crater.
			player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 4));
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0));
			level.playSound(null, p.x, p.y, p.z, SoundEvents.WARDEN_EMERGE, SoundSource.PLAYERS, 8f, 0.5f);
			// 3 s of charge: a black star swallows the light...
			for (int t = 0; t < 60; t += 4) {
				int tick = t;
				Arcanum.schedule(t, () -> {
					Fx.implode(level, p, Element.VOID, 14 - tick / 6f);
					sphere(level, p, 1 + tick / 20.0, ParticleTypes.SQUID_INK, 40);
					if (tick % 20 == 0) level.playSound(null, p.x, p.y, p.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 8f, 0.4f + tick / 100f);
				});
			}
			Arcanum.schedule(60, () -> {
				Fx.nova(level, p, Element.VOID, 40);
				level.playSound(null, p.x, p.y, p.z, SoundEvents.WITHER_DEATH, SoundSource.PLAYERS, 10f, 0.4f);
			});
			// ...then a 40-block sphere of the world is erased, one shell per tick, with blasts along its edge.
			for (int r = 1; r <= 40; r++) {
				int radius = r;
				Arcanum.schedule(60 + r, () -> {
					int out2 = radius * radius, in2 = (radius - 1) * (radius - 1);
					for (BlockPos b : BlockPos.betweenClosed(c.offset(-radius, -radius, -radius), c.offset(radius, radius, radius))) {
						double d2 = b.distSqr(c);
						if (d2 > out2 || d2 <= in2) continue;
						BlockState s = level.getBlockState(b);
						if (!s.isAir() && s.getDestroySpeed(level, b) >= 0) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
					}
					for (LivingEntity e : enemies(level, player, p, radius)) hit(level, player, e, 200f);
					far(level, ParticleTypes.REVERSE_PORTAL, p, radius, 8 * radius);
					if (radius % 4 == 0) {
						Fx.shape(level, p, ParticleTypes.PORTAL, ShapeSpec.sphere(radius), 90);
						for (int i = 0; i < 4; i++) {
							Vec3 q = p.add(new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian()).normalize().scale(radius));
							level.explode(player, q.x, q.y, q.z, 6f * blast(), true, Level.ExplosionInteraction.TNT);
						}
					}
				});
			}
		}
	},
	ARCANE_MISSILES(Element.ARCANE, 2, 18, 12, 20, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			List<LivingEntity> near = enemies(level, player, hit.getLocation(), 12);
			for (int i = 0; i < Math.min(5, near.size()); i++) {
				LivingEntity t = near.get(i);
				Arcanum.schedule(i * 3, () -> {
					if (!t.isAlive()) return;
					beam(level, hand, t.position().add(0, t.getBbHeight() / 2, 0), ParticleTypes.WITCH, ParticleTypes.END_ROD);
					Fx.impact(level, t.position(), Element.ARCANE, 0.8f);
					hit(level, player, t, 5f);
					level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5f, 1.6f);
				});
			}
		}
	},
	ARCANE_SURGE(Element.ARCANE, 5, 70, 34, 100, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 c = player.position();
			for (LivingEntity t : enemies(level, player, c, 10)) {
				hit(level, player, t, 12f);
				push(t, c, 2.5, 0.7);
			}
			player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 400, 2));
			player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400, 2));
			for (int k = 1; k <= 3; k++) ring(level, c.add(0, 0.2 * k, 0), 3 * k, ParticleTypes.ENCHANT, 40 * k);
			Fx.nova(level, c, Element.ARCANE, 10);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 2f, 0.7f);
		}
	},
	FIREBALL(Element.FIRE, 2, 18, 14, 20, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			LargeFireball ball = new LargeFireball(level, player, player.getLookAngle(), (int) (2 * blast()));
			ball.setPos(hand.x, hand.y, hand.z);
			level.addFreshEntity(ball);
			Fx.trail(level, ball, Element.FIRE, 0.7f, 100);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 1.5f, 1f);
		}
	},
	LAVA_GEYSER(Element.FIRE, 4, 46, 26, 80, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			for (int k = 0; k < 4; k++)
				Arcanum.schedule(k * 5, () -> {
					column(level, p, 10, ParticleTypes.FLAME, 4);
					level.sendParticles(ParticleTypes.LAVA, p.x, p.y + 1, p.z, 30, 0.6, 2, 0.6, 0.2);
					for (LivingEntity t : enemies(level, player, p, 3.5)) {
						hit(level, player, t, 5f);
						t.igniteForSeconds(8);
						t.setDeltaMovement(t.getDeltaMovement().add(0, 0.8, 0));
						t.hurtMarked = true;
					}
					level.playSound(null, p.x, p.y, p.z, SoundEvents.LAVA_POP, SoundSource.PLAYERS, 2f, 0.6f);
				});
			for (int i = 0; i < 6; i++) fire(level, ground(level, p.x + level.random.nextGaussian() * 2, p.y, p.z + level.random.nextGaussian() * 2));
			Fx.impact(level, p, Element.FIRE, 2.5f);
		}
	},
	CHAIN_LIGHTNING(Element.LIGHTNING, 3, 30, 18, 30, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 from = hand;
			Vec3 at = hit.getLocation();
			List<LivingEntity> done = new java.util.ArrayList<>();
			for (int jump = 0; jump < 7; jump++) {
				LivingEntity next = enemies(level, player, at, jump == 0 ? 3 : 8).stream().filter(e -> !done.contains(e))
					.min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(done.isEmpty() ? hit.getLocation() : done.get(done.size() - 1).position()))).orElse(null);
				if (next == null) break;
				Vec3 to = next.position().add(0, next.getBbHeight() / 2, 0);
				beam(level, from, to, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.WAX_OFF);
				hit(level, player, next, 8f);
				done.add(next);
				from = to;
				at = next.position();
			}
			level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.2f, 1.4f);
		}
	},
	FISSURE(Element.EARTH, 4, 44, 24, 60, 24) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
			for (int d = 2; d <= 20; d += 2) {
				Vec3 q = player.position().add(look.scale(d));
				Arcanum.schedule(d, () -> {
					column(level, q, 3, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), 10);
					for (LivingEntity t : enemies(level, player, q, 2)) {
						hit(level, player, t, 10f);
						t.setDeltaMovement(t.getDeltaMovement().add(0, 1.1, 0));
						t.hurtMarked = true;
					}
					level.playSound(null, q.x, q.y, q.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 2f, 0.5f);
				});
			}
		}
	},
	THORN_STORM(Element.NATURE, 5, 66, 34, 80, 40) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			for (LivingEntity t : enemies(level, player, p, 8)) {
				hit(level, player, t, 10f);
				t.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 2));
				t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 2));
			}
			sphere(level, p, 6, ParticleTypes.HAPPY_VILLAGER, 120);
			level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, p.x, p.y + 2, p.z, 200, 6, 2, 6, 0);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.SWEET_BERRY_BUSH_BREAK, SoundSource.PLAYERS, 2f, 0.6f);
		}
	},
	WORLD_TREE(Element.NATURE, 7, 160, 70, 300, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 c = player.position();
			// Allies: every player nearby and the caster's own pets get a full heal and a minute of strong buffs.
			for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(16),
					e -> e.isAlive() && (e instanceof Player || e instanceof OwnableEntity o && o.getOwner() == player))) {
				ally.heal(ally.getMaxHealth());
				ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 2));
				ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1200, 4));
				ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1200, 2));
				ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 1));
				ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 1));
				ally.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 1200, 1));
				level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 2, ally.getZ(), 8, 0.5, 0.3, 0.5, 0);
			}
			// Enemies: everything else is crippled for 15 s.
			for (LivingEntity t : enemies(level, player, c, 16)) {
				if (t instanceof Player || t instanceof OwnableEntity o && o.getOwner() == player) continue;
				hit(level, player, t, 20f);
				t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 300, 9));
				t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 300, 2));
				t.addEffect(new MobEffectInstance(MobEffects.WITHER, 300, 1));
				t.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 300, 2));
				t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200, 0));
				t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0));
			}
			for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(c).offset(-8, -2, -8), BlockPos.containing(c).offset(8, 2, 8)))
				if (level.random.nextInt(4) == 0) BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, b);
			Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
			int tx = (int) Math.floor(c.x + look.x * 14), tz = (int) Math.floor(c.z + look.z * 14);
			giantTree(level, new BlockPos(tx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz), tz));
			column(level, c, 20, ParticleTypes.HAPPY_VILLAGER, 3);
			Fx.nova(level, c, Element.NATURE, 16);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2f, 0.5f);
		}
	},
	BUBBLE_PRISON(Element.WATER, 3, 30, 20, 60, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			for (LivingEntity t : enemies(level, player, p, 4)) {
				hit(level, player, t, 8f);
				t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 1));
				sphere(level, t.position().add(0, t.getBbHeight() / 2, 0), 1.2, ParticleTypes.BUBBLE_POP, 40);
			}
			level.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 100, 2, 0.5, 2, 0.2);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.PLAYERS, 2f, 1f);
		}
	},
	WIND_BLADE(Element.AIR, 3, 28, 14, 20, 32) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 a = hand, b = hit.getLocation(), d = b.subtract(a);
			for (LivingEntity t : enemies(level, player, a.add(d.scale(0.5)), d.length() / 2 + 2)) {
				Vec3 q = t.position().add(0, t.getBbHeight() / 2, 0).subtract(a);
				double k = Math.max(0, Math.min(1, q.dot(d) / d.lengthSqr()));
				if (q.subtract(d.scale(k)).length() > 2) continue;
				hit(level, player, t, 10f);
				push(t, player.position(), 1.2, 0.3);
			}
			beam(level, a, b, ParticleTypes.SWEEP_ATTACK, ParticleTypes.CLOUD);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 2f, 0.6f);
		}
	},
	GLACIAL_LANCE(Element.FROST, 4, 42, 22, 40, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			beam(level, hand, p, ParticleTypes.SNOWFLAKE, ParticleTypes.ITEM_SNOWBALL);
			if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity t) {
				hit(level, player, t, 18f);
				t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 4));
				t.setTicksFrozen(t.getTicksRequiredToFreeze() + 200);
			}
			freeze(level, BlockPos.containing(p), 3);
			sphere(level, p, 2, ParticleTypes.SNOWFLAKE, 60);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2f, 0.7f);
		}
	},
	HOLY_RAIN(Element.LIGHT, 6, 110, 50, 160, 48) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			Vec3 p = hit.getLocation();
			for (int i = 0; i < 10; i++) {
				Vec3 q = p.add(level.random.nextGaussian() * 5, 0, level.random.nextGaussian() * 5);
				Arcanum.schedule(i * 4, () -> {
					holyStrike(level, player, q, 14f, 3);
					Fx.impact(level, q, Element.LIGHT, 1.5f);
				});
			}
		}
	},
	SOUL_DRAIN(Element.VOID, 5, 60, 30, 60, 4) {
		@Override
		void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit) {
			List<LivingEntity> near = enemies(level, player, player.position(), 8);
			for (LivingEntity t : near) {
				hit(level, player, t, 10f);
				t.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
				beam(level, t.position().add(0, t.getBbHeight() / 2, 0), player.position().add(0, 1, 0), ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SQUID_INK);
			}
			player.heal(near.size() * 4f);
			ring(level, player.position().add(0, 0.1, 0), 8, ParticleTypes.SOUL_FIRE_FLAME, 60);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 1.5f, 0.8f);
		}
	};

	/** Base mana cost and incantation time (ticks), before the caster's circle bonus. */
	public final Element element;
	public final int tier, mana, castTicks, cooldown;
	final double range;

	Spell(Element element, int tier, int mana, int castTicks, int cooldown, double range) {
		this.element = element;
		this.tier = tier;
		this.mana = mana;
		this.castTicks = castTicks;
		this.cooldown = cooldown;
		this.range = range;
	}

	/** Magic circle needed to cast it: one tier per circle. */
	public int requiredCircle() {
		return tier;
	}

	/** Forbidden spells: hidden recipe (the scroll's description is a riddle), obfuscated name, archmage staff only. */
	public boolean secret() {
		return switch (this) {
			case SUPERNOVA, SINGULARITY, CHRONOSTASIS, RAGNAROK, APOCALYPSE, DELUGE, ICE_AGE, ANNIHILATION -> true;
			default -> false;
		};
	}

	public void addStats(List<Component> tooltip) {
		tooltip.add(Component.translatable("arcanum.element", element.displayName()).withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("arcanum.req_circle", Magic.ROMAN[requiredCircle()]).withStyle(ChatFormatting.LIGHT_PURPLE));
		tooltip.add(Component.translatable("arcanum.cost", mana, castTicks / 20.0, cooldown / 20.0).withStyle(ChatFormatting.DARK_AQUA));
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component displayName() {
		Component name = Component.translatable("spell.arcanum." + id()).withStyle(element.color);
		if (!secret()) return name;
		Component glyph = Component.literal("x").withStyle(ChatFormatting.OBFUSCATED, ChatFormatting.DARK_RED);
		return Component.empty().append(glyph).append(" ").append(name.copy().withStyle(ChatFormatting.BOLD)).append(" ").append(glyph);
	}

	/** XP levels it costs to inscribe this spell into a wand. */
	public int inscribeCost() {
		return tier * 3;
	}

	public static Spell byId(String id) {
		for (Spell s : values()) if (s.id().equals(id)) return s;
		return null;
	}

	abstract void effect(ServerLevel level, Player player, Vec3 hand, HitResult hit);

	void cast(ServerLevel level, Player player) {
		Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
		Vec3 end = eye.add(look.scale(range));
		HitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		end = hit.getLocation();
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(level, player, eye, end, new AABB(eye, end).inflate(1),
			e -> e instanceof LivingEntity && e.isAlive() && e != player);
		if (entity != null) hit = entity;

		ring(level, player.position().add(0, 0.1, 0), 1.5, ParticleTypes.ENCHANT, 40);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1f, 1.2f);
		Vec3 hand = eye.add(look.scale(0.8)).add(0, -0.25, 0);
		float scale = (0.6f + tier * 0.35f) * (secret() ? 1.6f : 1);
		Fx.muzzle(level, hand, element);
		if (range > 8) {
			Fx.beam(level, hand, hit.getLocation(), element, 0.08f + tier * 0.03f);
			Fx.impact(level, hit.getLocation(), element, scale);
		} else Fx.impact(level, player.position(), element, scale);
		effect(level, player, hand, hit);
	}

	/** Straight particle line with a second particle spiralling around it. */
	static void beam(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions core, ParticleOptions spiral) {
		Vec3 dir = to.subtract(from);
		double len = dir.length();
		if (len < 0.01) return;
		dir = dir.normalize();
		Vec3 a = dir.cross(new Vec3(0, 1, 0));
		a = a.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : a.normalize();
		Vec3 b = dir.cross(a);
		for (double d = 0; d < len; d += 0.3) {
			Vec3 p = from.add(dir.scale(d));
			Vec3 off = a.scale(Math.cos(d * 2.5) * 0.35).add(b.scale(Math.sin(d * 2.5) * 0.35));
			level.sendParticles(core, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			level.sendParticles(spiral, p.x + off.x, p.y + off.y, p.z + off.z, 1, 0, 0, 0, 0);
		}
		Element e = Fx.of(core);
		if (e != null) Fx.beam(level, from, to, e, 0.2f);
	}

	static void ring(ServerLevel level, Vec3 c, double radius, ParticleOptions particle, int count) {
		for (int i = 0; i < count; i++) {
			double t = i * Math.PI * 2 / count;
			level.sendParticles(particle, c.x + Math.cos(t) * radius, c.y, c.z + Math.sin(t) * radius, 1, 0, 0.05, 0, 0);
		}
		Fx.shape(level, c, particle, ShapeSpec.ring((float) radius), Math.min(count, 90));
	}

	/** Every spell hits 3x its listed damage, forbidden ones 6x. */
	float power() {
		return secret() ? 6 : 3;
	}

	/** Explosion size multiplier, kept lower than damage so the server survives it. */
	float blast() {
		return secret() ? 2 : 1.5f;
	}

	/** Damage multiplier of each player's last cast (wand tier and overcharge), so delayed hits keep it too. */
	static final Map<java.util.UUID, Float> CAST_POWER = new HashMap<>();

	void hit(ServerLevel level, Player player, Entity e, float damage) {
		float mult = CAST_POWER.getOrDefault(player.getUUID(), 1f) * Reactions.apply(level, player, e, element);
		e.hurt(level.damageSources().indirectMagic(player, player), damage * power() * mult);
	}

	static List<LivingEntity> enemies(ServerLevel level, Player player, Vec3 c, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius), e -> e != player && e.isAlive());
	}

	static void push(Entity e, Vec3 from, double power, double up) {
		Vec3 d = e.position().subtract(from).multiply(1, 0, 1);
		e.setDeltaMovement((d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize()).scale(power).add(0, up, 0));
		e.hurtMarked = true;
	}

	/** First free block resting on solid ground near (x, y, z), searching a few blocks up and down; null if none. */
	static BlockPos ground(ServerLevel level, double x, double y, double z) {
		BlockPos.MutableBlockPos m = BlockPos.containing(x, y + 3, z).mutable();
		for (int i = 0; i < 10; i++, m.move(Direction.DOWN))
			if (level.getBlockState(m).canBeReplaced() && level.getBlockState(m.below()).isSolid()) return m.immutable();
		return null;
	}

	static void fire(ServerLevel level, BlockPos pos) {
		if (pos != null && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
	}

	/** Water turns to ice, lava to obsidian, fire goes out. */
	static void freeze(ServerLevel level, BlockPos center, int radius) {
		for (BlockPos b : BlockPos.betweenClosed(center.offset(-radius, -3, -radius), center.offset(radius, 3, radius))) {
			BlockState state = level.getBlockState(b);
			boolean source = state.getFluidState().isSource();
			if (source && state.is(Blocks.WATER)) level.setBlockAndUpdate(b, Blocks.ICE.defaultBlockState());
			else if (source && state.is(Blocks.LAVA)) level.setBlockAndUpdate(b, Blocks.OBSIDIAN.defaultBlockState());
			else if (state.getBlock() instanceof BaseFireBlock) level.removeBlock(b, false);
		}
	}

	/** Particles visible from far away (vanilla only sends them to players within 32 blocks). */
	static void farAt(ServerLevel level, ParticleOptions particle, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
		for (ServerPlayer sp : level.players()) level.sendParticles(sp, particle, true, x, y, z, count, dx, dy, dz, speed);
	}

	static void far(ServerLevel level, ParticleOptions particle, Vec3 c, double radius, int count) {
		for (int i = 0; i < count; i++) {
			double t = i * Math.PI * 2 / count;
			farAt(level, particle, c.x + Math.cos(t) * radius, c.y, c.z + Math.sin(t) * radius, 1, 0, 0.05, 0, 0);
		}
	}

	static void sphere(ServerLevel level, Vec3 c, double radius, ParticleOptions particle, int count) {
		for (int i = 0; i < count; i++) {
			Vec3 d = new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian()).normalize().scale(radius);
			level.sendParticles(particle, c.x + d.x, c.y + d.y, c.z + d.z, 1, 0, 0, 0, 0);
		}
		Fx.shape(level, c, particle, ShapeSpec.sphere((float) radius), Math.min(count, 90));
	}

	/** Rips one random surface block near c and flings it toward c (same block rules as CATACLYSM). */
	static void tear(ServerLevel level, Vec3 c, double radius) {
		BlockPos top = ground(level, c.x + level.random.nextGaussian() * radius / 2, c.y - 3, c.z + level.random.nextGaussian() * radius / 2);
		if (top == null) return;
		BlockPos b = top.below();
		BlockState state = level.getBlockState(b);
		float hardness = state.getDestroySpeed(level, b);
		if (state.isAir() || hardness < 0 || hardness > 30 || level.getBlockEntity(b) != null) return;
		FallingBlockEntity rock = FallingBlockEntity.fall(level, b, state);
		rock.setDeltaMovement(c.subtract(rock.position()).normalize().scale(0.6).add(0, 0.5, 0));
	}

	static void column(ServerLevel level, Vec3 base, double height, ParticleOptions particle, int perBlock) {
		for (double y = 0; y < height; y += 1.0 / perBlock)
			level.sendParticles(particle, base.x, base.y + y, base.z, 1, 0.15, 0, 0.15, 0);
		Fx.shape(level, base, particle, ShapeSpec.line(Vec3f.ZERO, new Vec3f(0, (float) height, 0)), (int) Math.min(90, height * 4));
	}

	/** Funnel of particles that widens with height and rotates over time. */
	static void spiral(ServerLevel level, Vec3 c, int tick, double height, ParticleOptions particle) {
		for (double y = 0; y < height; y += 0.4) {
			double a = tick * 0.4 + y * 1.3, r = 0.5 + y * 0.45;
			for (int k = 0; k < 3; k++) {
				double b = a + k * Math.PI * 2 / 3;
				level.sendParticles(particle, c.x + Math.cos(b) * r, c.y + y, c.z + Math.sin(b) * r, 1, 0, 0, 0, 0);
			}
		}
	}

	/** Pillar of holy light: damages and burns enemies, twice as hard against the undead. */
	void holyStrike(ServerLevel level, Player player, Vec3 p, float damage, double radius) {
		column(level, p, 14, ParticleTypes.END_ROD, 4);
		ring(level, p.add(0, 0.2, 0), radius, ParticleTypes.END_ROD, 30);
		level.sendParticles(ParticleTypes.GLOW, p.x, p.y + 1, p.z, 60, radius / 2, 1, radius / 2, 0.1);
		for (LivingEntity e : enemies(level, player, p, radius)) {
			hit(level, player, e, e.getType().is(EntityTypeTags.UNDEAD) ? damage * 2 : damage);
			e.igniteForSeconds(4);
		}
		level.playSound(null, p.x, p.y, p.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2f, 1.5f);
	}

	/** A ~100-block-wide branching tree (tapered trunk, surface roots, forked limbs ending in leaf clumps), grown one layer every 8 ticks; only fills air and plants. */
	static void giantTree(ServerLevel level, BlockPos base) {
		RandomSource rnd = level.random;
		int h = 56;
		BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
		Map<BlockPos, BlockState> plan = new HashMap<>(); // offsets from base; logs overwrite leaves, never the reverse
		for (int y = -3; y <= h; y++) { // trunk tapers upward and flares at the foot
			double r = 3 + 3 * (1 - y / (double) h) + Math.max(0, 6 - y) * 0.9;
			for (int x = (int) -r; x <= r; x++)
				for (int z = (int) -r; z <= r; z++)
					if (x * x + z * z <= r * r) plan.put(new BlockPos(x, y, z), log);
		}
		for (int k = 0; k < 7; k++) { // surface roots
			double a = k * Math.PI * 2 / 7 + rnd.nextDouble() * 0.5;
			limb(plan, log, new Vec3(0, 1, 0), new Vec3(Math.cos(a) * 17, -2, Math.sin(a) * 17), 2.5, 0.8);
		}
		for (int k = 0; k < 14; k++) { // main limbs: low ones long and flat, high ones short and steep
			double a = k * 2.4 + rnd.nextDouble() * 0.3, p = 0.35 + k / 13.0 * 0.35 + rnd.nextDouble() * 0.1;
			double len = 36 - k / 14.0 * 12 + rnd.nextDouble() * 4;
			Vec3 s = new Vec3(0, h * (0.45 + 0.5 * k / 13), 0);
			Vec3 e = s.add(Math.cos(a) * Math.cos(p) * len, Math.sin(p) * len, Math.sin(a) * Math.cos(p) * len);
			limb(plan, log, s, e, 2.5, 1.2);
			leafBlob(plan, rnd, s.add(e).scale(0.5).add(0, 3, 0), 6);
			for (int f = 2 + rnd.nextInt(2); f > 0; f--) { // forks
				double fa = a + (rnd.nextDouble() - 0.5) * 1.6, fp = p + rnd.nextDouble() * 0.3, fl = 10 + rnd.nextDouble() * 6;
				Vec3 t = e.add(Math.cos(fa) * Math.cos(fp) * fl, Math.sin(fp) * fl, Math.sin(fa) * Math.cos(fp) * fl);
				limb(plan, log, e, t, 1.2, 0.8);
				leafBlob(plan, rnd, t, 7 + rnd.nextDouble() * 3);
			}
		}
		leafBlob(plan, rnd, new Vec3(0, h + 4, 0), 13);
		TreeMap<Integer, List<Map.Entry<BlockPos, BlockState>>> layers = new TreeMap<>();
		for (Map.Entry<BlockPos, BlockState> en : plan.entrySet()) layers.computeIfAbsent(en.getKey().getY(), y -> new ArrayList<>()).add(en);
		int bottom = layers.firstKey();
		layers.forEach((y, blocks) -> Arcanum.schedule((y - bottom + 1) * 8, () -> { // ~35 s from roots to crown
			BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
			for (Map.Entry<BlockPos, BlockState> en : blocks) {
				BlockPos o = en.getKey();
				place(level, m.set(base.getX() + o.getX(), base.getY() + y, base.getZ() + o.getZ()), en.getValue());
				// on slopes, the bottom trunk layer roots down into the ground so the tree never floats
				for (int d = 1; y == -3 && d < 24 && level.getBlockState(m.move(Direction.DOWN)).canBeReplaced(); d++) place(level, m, log);
			}
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, base.getX(), base.getY() + y, base.getZ(), 40, 12, 0.5, 12, 0);
			if (y % 3 == 0) level.playSound(null, base.getX(), base.getY() + y, base.getZ(), SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 4f, 0.5f);
		}));
	}

	private static void limb(Map<BlockPos, BlockState> plan, BlockState log, Vec3 a, Vec3 b, double r0, double r1) {
		Vec3 d = b.subtract(a);
		double len = d.length(), ax = Math.abs(d.x), ay = Math.abs(d.y), az = Math.abs(d.z);
		BlockState s = log.setValue(RotatedPillarBlock.AXIS, ay >= Math.max(ax, az) ? Direction.Axis.Y : ax > az ? Direction.Axis.X : Direction.Axis.Z);
		for (double t = 0; t <= len; t += 0.5) {
			Vec3 c = a.add(d.scale(t / len));
			double r = r0 + (r1 - r0) * t / len;
			for (int x = (int) Math.floor(c.x - r); x <= c.x + r; x++)
				for (int y = (int) Math.floor(c.y - r); y <= c.y + r; y++)
					for (int z = (int) Math.floor(c.z - r); z <= c.z + r; z++)
						if (c.distanceToSqr(x + 0.5, y + 0.5, z + 0.5) <= r * r) plan.put(new BlockPos(x, y, z), s);
		}
	}

	private static void leafBlob(Map<BlockPos, BlockState> plan, RandomSource rnd, Vec3 c, double r) {
		BlockState leaf = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		BlockState bloom = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		for (int x = (int) Math.floor(c.x - r); x <= c.x + r; x++)
			for (int y = (int) Math.floor(c.y - r * 0.7); y <= c.y + r * 0.7; y++)
				for (int z = (int) Math.floor(c.z - r); z <= c.z + r; z++) {
					double dy = (y + 0.5 - c.y) / 0.7; // squashed clumps read as foliage, not balls
					double dd = Math.sqrt(c.distanceToSqr(x + 0.5, c.y, z + 0.5) + dy * dy);
					if (dd <= r * (0.75 + 0.25 * rnd.nextDouble())) plan.putIfAbsent(new BlockPos(x, y, z), rnd.nextInt(4) == 0 ? bloom : leaf);
				}
	}

	private static void place(ServerLevel level, BlockPos p, BlockState state) {
		if (level.isInWorldBounds(p) && level.getBlockState(p).canBeReplaced()) level.setBlock(p, state, 2);
	}

	static void lightning(ServerLevel level, Player player, Vec3 pos) {
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
		if (bolt == null) return;
		bolt.setPos(pos.x, pos.y, pos.z);
		if (player instanceof ServerPlayer sp) bolt.setCause(sp);
		level.addFreshEntity(bolt);
		Fx.beam(level, pos.add(0, 30, 0), pos, Element.LIGHTNING, 0.5f);
		Fx.impact(level, pos, Element.LIGHTNING, 2f);
	}
}
