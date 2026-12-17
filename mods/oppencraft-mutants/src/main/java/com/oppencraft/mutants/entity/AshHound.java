package com.oppencraft.mutants.entity;

import com.oppencraft.mutants.MutantConfig;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import com.oppencraft.mutants.ModSounds;
import net.minecraft.world.damagesource.DamageSource;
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

/** Pack hunter: runs you down, circles just out of reach, then leaps in to bite. */
public class AshHound extends Mutant {
    public static final int IDLE = 0, PROWL = 1, CHASE = 2, LUNGE = 3;

    public AshHound(EntityType<? extends AshHound> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 2);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new HuntGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Mutant.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override protected double radsPerHit() { return MutantConfig.RAD_HOUND.get(); }
    @Override protected float blendSpeed(int s) { return s == LUNGE ? 0.5F : 0.2F; }
    @Override protected SoundEvent getAmbientSound() { return getTarget() != null ? (random.nextFloat() < 0.35F ? ModSounds.HOUND_BARK.get() : ModSounds.HOUND_GROWL.get()) : (random.nextFloat() < 0.12F ? ModSounds.HOUND_HOWL.get() : ModSounds.HOUND_GROWL.get()); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ModSounds.HOUND_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.HOUND_DEATH.get(); }
    @Override public float getVoicePitch() { return 0.92F + random.nextFloat() * 0.16F; }
    @Override public int getAmbientSoundInterval() { return 160; }

    private final class HuntGoal extends Goal {
        private int cooldown, lungeTicks, repath;
        private double angle;
        private boolean hitDone;

        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }

        @Override public boolean canUse() { LivingEntity t = getTarget(); return t != null && t.isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() {
            cooldown = 20 + random.nextInt(40);
            LivingEntity t = getTarget();
            angle = t == null ? 0 : Math.atan2(getZ() - t.getZ(), getX() - t.getX());
            repath = 0; lungeTicks = 0;
        }

        @Override
        public void stop() { setState(IDLE); getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30, 30);
            double dist = distanceTo(t);
            if (lungeTicks > 0) {
                lungeTicks--;
                if (!hitDone && getBoundingBox().inflate(0.45).intersects(t.getBoundingBox())) {
                    doHurtTarget(t); swingNow(); hitDone = true;
                }
                if (lungeTicks <= 0 || (onGround() && lungeTicks < 10)) { lungeTicks = 0; cooldown = 30 + random.nextInt(45); }
                return;
            }
            if (cooldown > 0) cooldown--;
            if (dist > 11) {
                setState(CHASE);
                if (--repath <= 0) { repath = 8; getNavigation().moveTo(t, 1.45); }
                return;
            }
            if (cooldown <= 0 && dist < 7.5 && dist > 2.0 && onGround() && hasLineOfSight(t)) {
                double dx = t.getX() + t.getDeltaMovement().x * 4 - getX(), dz = t.getZ() + t.getDeltaMovement().z * 4 - getZ();
                double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                double speed = Math.min(1.5, 0.45 + dist * 0.13);
                setDeltaMovement(dx / d * speed, 0.36 + Math.max(0, t.getY() - getY()) * 0.12, dz / d * speed);
                hasImpulse = true;
                getNavigation().stop();
                setState(LUNGE); lungeTicks = 18; hitDone = false;
                playSound(ModSounds.HOUND_ATTACK.get(), 1.2F, 0.95F + random.nextFloat() * 0.15F);
            } else if (dist < 2.3 && cooldown <= 12) {
                doHurtTarget(t); swingNow();
                cooldown = 25 + random.nextInt(20);
            } else {
                setState(PROWL);
                angle += ((getId() & 1) == 0 ? 0.055 : -0.055);
                double r = 5.5 + (getId() % 3) * 0.6;
                if (--repath <= 0) {
                    repath = 5;
                    getNavigation().moveTo(t.getX() + Math.cos(angle) * r, t.getY(), t.getZ() + Math.sin(angle) * r, 1.15);
                }
            }
        }
    }
}
