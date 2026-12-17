package com.oppencraft.mutants.entity;

import com.oppencraft.mutants.MutantConfig;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import com.oppencraft.mutants.ModSounds;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Mini-boss: slow and very tough. Roars, swipes everything in front of it, and rears up to slam the ground. */
public class TwoHead extends Mutant {
    public static final int IDLE = 0, ROAR = 1, REAR = 2, SLAM = 3;
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.oppencraft_mutants.two_head"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    public TwoHead(EntityType<? extends TwoHead> type, Level level) {
        super(type, level);
        xpReward = 60;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 16).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 12).add(Attributes.ARMOR_TOUGHNESS, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new BossGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Mutant.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0 && level() instanceof ServerLevel sl) {
            boolean on = MutantConfig.BOSS_BAR.get() && getTarget() != null;
            for (ServerPlayer p : sl.players()) {
                double d = p.distanceToSqr(this);
                if (on && d < 40 * 40) bar.addPlayer(p);
                else if (!on || d > 56 * 56) bar.removePlayer(p);
            }
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bar.removePlayer(p);
    }

    @Override protected double radsPerHit() { return MutantConfig.RAD_BEAR.get(); }
    @Override protected float blendSpeed(int s) { return s == SLAM ? 0.6F : 0.18F; }
    @Override protected SoundEvent getAmbientSound() { return ModSounds.BEAR_GROWL.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ModSounds.BEAR_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.BEAR_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.RAVAGER_STEP, 0.6F, 0.7F); }
    @Override public float getVoicePitch() { return 0.85F + random.nextFloat() * 0.1F; }
    @Override protected float getSoundVolume() { return 1.6F; }
    @Override public boolean removeWhenFarAway(double distSqr) { return distSqr > 160 * 160; }

    private void slam() {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
        Vec3 c = position().add(look.scale(2.5));
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(7.5, 3, 7.5),
                e -> e != this && e.isAlive() && !(e instanceof Mutant))) {
            double d = Math.sqrt(e.distanceToSqr(c));
            if (d > 7) continue;
            strike(e, (float) (14.0 * (1.0 - d / 9.0)), 1.3 * (1.0 - d / 9.0), 0.75);
        }
        BlockState below = sl.getBlockState(BlockPos.containing(c.x, getY() - 0.5, c.z));
        if (!below.isAir()) sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), c.x, getY() + 0.2, c.z, 160, 2.6, 0.2, 2.6, 0.3);
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, getY() + 0.3, c.z, 24, 2.2, 0.1, 2.2, 0.02);
        playSound(ModSounds.GROUND_SLAM.get(), 2.0F, 0.9F);
    }

    private final class BossGoal extends Goal {
        private int busy, swipeCd, swipeHit, slamCd, roarCd, repath;
        private boolean roared;

        BossGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { LivingEntity t = getTarget(); return t != null && t.isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { busy = 0; swipeCd = 15; swipeHit = 0; slamCd = 80; repath = 0; }
        @Override public void stop() { setState(IDLE); getNavigation().stop(); roared = false; roarCd = 0; }

        private void roar() {
            setState(ROAR); busy = 40; roarCd = 500;
            getNavigation().stop();
            playSound(ModSounds.BEAR_ROAR.get(), 3.0F, 1.0F);
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 20, 30);
            double dist = distanceTo(t);
            if (swipeCd > 0) swipeCd--;
            if (slamCd > 0) slamCd--;
            if (roarCd > 0) roarCd--;
            if (swipeHit > 0 && --swipeHit == 0) {
                Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.6, 1.0, 3.6),
                        e -> e != TwoHead.this && e.isAlive() && !(e instanceof Mutant))) {
                    Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
                    if (to.lengthSqr() > 0.01 && to.normalize().dot(look) < 0.15) continue;
                    strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), 1.6, 0.4);
                }
            }
            if (busy > 0) {
                busy--;
                getNavigation().stop();
                int s = getState();
                if (s == ROAR && busy == 28) {
                    for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(14), e -> e instanceof Player)) {
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                    }
                }
                if (busy == 0) {
                    if (s == REAR) { slam(); setState(SLAM); busy = 16; }
                    else setState(IDLE);
                }
                return;
            }
            if (!roared) { roared = true; roar(); return; }
            if (slamCd <= 0 && dist < 7.5) {
                setState(REAR); busy = 24; slamCd = 170 + random.nextInt(90);
                playSound(ModSounds.BEAR_GROWL.get(), 2.0F, 0.8F);
                return;
            }
            if (roarCd <= 0 && dist > 12) { roar(); return; }
            if (dist < 3.6 + t.getBbWidth() && swipeCd <= 0) {
                swingNow(); swipeHit = 7; swipeCd = 30;
                playSound(ModSounds.BEAR_GROWL.get(), 1.5F, 1.15F);
            }
            if (--repath <= 0) { repath = 8; getNavigation().moveTo(t, 1.15); }
        }
    }
}
