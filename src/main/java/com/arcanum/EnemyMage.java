package com.arcanum;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Renegade mage: keeps its distance and hurls elemental bolts. The FALLEN_ARCHMAGE type is the mage tower's boss:
 * tougher, faster, shows a boss bar, and sometimes unleashes a nova around itself. Built on the evoker for its
 * casting pose, with all of the evoker's own goals (fangs, vexes, wololo) replaced.
 */
public class EnemyMage extends Evoker implements RangedAttackMob {
	private static final Element[] BOLTS = {Element.FIRE, Element.FROST, Element.LIGHTNING, Element.ARCANE, Element.VOID};
	private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);

	public EnemyMage(EntityType<? extends EnemyMage> type, Level level) {
		super(type, level);
		xpReward = boss() ? 250 : 15;
	}

	public boolean boss() {
		return getType() == Arcanum.FALLEN_ARCHMAGE;
	}

	public static AttributeSupplier.Builder mageAttributes() {
		return Evoker.createAttributes().add(Attributes.FOLLOW_RANGE, 24);
	}

	public static AttributeSupplier.Builder archmageAttributes() {
		return Evoker.createAttributes().add(Attributes.MAX_HEALTH, 220).add(Attributes.ARMOR, 8)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.FOLLOW_RANGE, 32);
	}

	@Override
	protected void registerGoals() {
		int interval = boss() ? 25 : 50;
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new RangedAttackGoal(this, 0.7, interval, 20f));
		goalSelector.addGoal(8, new RandomStrollGoal(this, 0.6));
		goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(10, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, Raider.class).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
	}

	@Override
	public void performRangedAttack(LivingEntity target, float pull) {
		if (!(level() instanceof ServerLevel level)) return;
		Element el = BOLTS[random.nextInt(BOLTS.length)];
		Vec3 hand = getEyePosition().add(getLookAngle().scale(0.8)).add(0, -0.3, 0);
		Vec3 to = target.position().add(0, target.getBbHeight() / 2, 0);
		Fx.muzzle(level, hand, el);
		Fx.beam(level, hand, to, el, boss() ? 0.25f : 0.12f);
		Fx.impact(level, to, el, boss() ? 1.4f : 0.7f);
		target.hurt(damageSources().indirectMagic(this, this), boss() ? 10 : 4);
		switch (el) {
			case FIRE -> target.igniteForSeconds(3);
			case FROST -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
			case VOID -> target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0), this);
			default -> {}
		}
		setIsCastingSpell(IllagerSpell.FANGS);
		spellCastingTickCount = 12;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1f, boss() ? 0.7f : 1.2f);

		if (boss() && random.nextInt(4) == 0) {
			Vec3 c = position().add(0, 1, 0);
			Fx.nova(level, c, Element.VOID, 6);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y, c.z, 80, 3, 0.5, 3, 0.05);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6), e -> e != this && !isAlliedTo(e))) {
				e.hurt(damageSources().indirectMagic(this, this), 8);
				Spell.push(e, c, 1.5, 0.5);
			}
		}
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (spellCastingTickCount <= 0 && getCurrentSpell() != IllagerSpell.NONE) setIsCastingSpell(IllagerSpell.NONE);
		if (boss()) bossBar.setProgress(getHealth() / getMaxHealth());
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (boss()) bossBar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossBar.removePlayer(player);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return !boss() && super.removeWhenFarAway(distance);
	}

	@Override
	public boolean canJoinRaid() {
		return false;
	}
}
