package com.oppencraft.mutants.entity;

import com.oppencraft.mutants.MutantConfig;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import com.oppencraft.mutants.ModSounds;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Armoured boar: paws the ground, then charges in a straight line and throws whatever it hits. */
public class Tusker extends Mutant {
    public static final int IDLE = 0, WINDUP = 1, CHARGE = 2, STUN = 3;
    private int chargeCooldown = 40;

    public Tusker(EntityType<? extends Tusker> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 36).add(Attributes.ARMOR, 10)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.ATTACK_KNOCKBACK, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new ChargeGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Mutant.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (chargeCooldown > 0) chargeCooldown--;
    }

    @Override protected double radsPerHit() { return MutantConfig.RAD_TUSKER.get(); }
    @Override protected SoundEvent getAmbientSound() { return ModSounds.TUSKER_GRUNT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ModSounds.TUSKER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.TUSKER_DEATH.get(); }
    @Override public float getVoicePitch() { return 0.9F + random.nextFloat() * 0.15F; }
    @Override protected int getBaseExperienceReward() { return 10; }

    private final class ChargeGoal extends Goal {
        private int phase, ticks;
        private double dirX, dirZ;
        private boolean done;

        ChargeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            if (t == null || !t.isAlive() || chargeCooldown > 0 || !onGround()) return false;
            double d = distanceTo(t);
            return d > 5 && d < 22 && hasLineOfSight(t);
        }

        @Override public boolean canContinueToUse() { return !done && isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() {
            phase = 0; ticks = 0; done = false;
            getNavigation().stop();
            setState(WINDUP);
            playSound(ModSounds.TUSKER_GRUNT.get(), 1.4F, 0.75F);
        }

        @Override
        public void stop() { setState(IDLE); chargeCooldown = 90 + random.nextInt(70); }

        private void face() {
            float yaw = (float) (Mth.atan2(dirZ, dirX) * Mth.RAD_TO_DEG) - 90F;
            setYRot(yaw); yBodyRot = yaw; yHeadRot = yaw;
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            ticks++;
            if (phase == 0) {
                if (t == null) { done = true; return; }
                double dx = t.getX() - getX(), dz = t.getZ() - getZ(), d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                dirX = dx / d; dirZ = dz / d;
                face();
                getNavigation().stop();
                if (ticks >= 28) { phase = 1; ticks = 0; setState(CHARGE); playSound(ModSounds.TUSKER_SQUEAL.get(), 1.4F, 0.9F); }
            } else if (phase == 1) {
                if (t != null && t.isAlive()) {
                    double dx = t.getX() - getX(), dz = t.getZ() - getZ(), d = Math.sqrt(dx * dx + dz * dz);
                    if (d > 0.5) {
                        double want = Math.atan2(dz, dx), have = Math.atan2(dirZ, dirX);
                        double diff = Mth.wrapDegrees((float) Math.toDegrees(want - have));
                        double turn = Math.toRadians(Mth.clamp(diff, -2.2, 2.2));
                        have += turn; dirX = Math.cos(have); dirZ = Math.sin(have);
                        if (Math.abs(diff) > 100 && d > 3 && ticks > 8) { done = true; return; }   // ran past
                    }
                }
                face();
                double speed = Math.min(0.5, 0.2 + ticks * 0.05);
                setDeltaMovement(dirX * speed, getDeltaMovement().y, dirZ * speed);
                boolean hit = false;
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.55, 0.1, 0.55),
                        e -> e != Tusker.this && e.isAlive() && !(e instanceof Mutant))) {
                    if (strike(e, 12F, 1.9, 0.55)) hit = true;
                }
                if (hit) { swingNow(); playSound(ModSounds.TUSKER_GRUNT.get(), 1.2F, 1.2F); done = true; }
                else if (horizontalCollision && ticks > 5) {
                    phase = 2; ticks = 0; setState(STUN);
                    setDeltaMovement(-dirX * 0.25, 0.25, -dirZ * 0.25);
                    playSound(SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 1.0F, 0.6F);
                } else if (ticks > 70) done = true;
            } else {
                if (ticks > 45) done = true;
            }
        }
    }
}
