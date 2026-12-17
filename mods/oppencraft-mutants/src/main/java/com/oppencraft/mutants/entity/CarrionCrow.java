package com.oppencraft.mutants.entity;

import com.oppencraft.mutants.MutantConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import com.oppencraft.mutants.ModSounds;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Flies in a flock: circles overhead, then dives at you one after another. */
public class CarrionCrow extends Mutant {
    public static final int FLAP = 0, GLIDE = 1, DIVE = 2;
    private int phase, timer, diveTimer = 40;
    private double angle;
    private Vec3 wander;

    public CarrionCrow(EntityType<? extends CarrionCrow> type, Level level) {
        super(type, level);
        setNoGravity(true);
        angle = random.nextDouble() * Math.PI * 2;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Mutant.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private void steer(Vec3 point, double speed, double accel) {
        Vec3 to = point.subtract(position());
        double len = to.length();
        Vec3 want = len < 0.01 ? Vec3.ZERO : to.scale(Math.min(speed, len * 0.3) / len);
        Vec3 v = getDeltaMovement();
        v = v.add(want.subtract(v).scale(accel));
        setDeltaMovement(v);
        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        if (h > 0.02) {
            float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90F;
            setYRot(Mth.rotLerp(0.35F, getYRot(), yaw)); yBodyRot = getYRot(); yHeadRot = getYRot();
        }
        setXRot(Mth.clamp((float) (-Mth.atan2(v.y, Math.max(0.05, h)) * Mth.RAD_TO_DEG), -70F, 70F));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive()) {
            phase = 0;
            if (wander == null || tickCount % 120 == 0 || position().distanceToSqr(wander) < 9) {
                double a = random.nextDouble() * Math.PI * 2, r = 8 + random.nextDouble() * 16;
                int x = Mth.floor(getX() + Math.cos(a) * r), z = Mth.floor(getZ() + Math.sin(a) * r);
                int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                wander = new Vec3(x + 0.5, ground + 9 + random.nextInt(8), z + 0.5);
            }
            setState(GLIDE);
            steer(wander, 0.3, 0.08);
            return;
        }
        double side = (getId() & 1) == 0 ? 1 : -1;
        if (phase == 0) {            // circle above the target
            angle += 0.05 * side;
            double r = 7 + (getId() % 4);
            Vec3 p = new Vec3(t.getX() + Math.cos(angle) * r, t.getY() + 8 + (getId() % 3) * 1.5, t.getZ() + Math.sin(angle) * r);
            setState(position().y < p.y - 2 ? FLAP : GLIDE);
            steer(p, 0.5, 0.12);
            if (--diveTimer <= 0 && hasLineOfSight(t)) {
                phase = 1; timer = 0; setState(DIVE);
                playSound(ModSounds.CROW_SCREECH.get(), 1.2F, 0.95F + random.nextFloat() * 0.15F);
            }
        } else if (phase == 1) {     // dive
            timer++;
            setState(DIVE);
            steer(t.getEyePosition().add(t.getDeltaMovement().scale(3)), 1.0, 0.22);
            if (getBoundingBox().inflate(0.35).intersects(t.getBoundingBox())) {
                doHurtTarget(t); swingNow();
                phase = 2; timer = 0;
            } else if (timer > 55 || (horizontalCollision && timer > 10)) { phase = 2; timer = 0; }
        } else {                     // climb away
            timer++;
            setState(FLAP);
            Vec3 away = position().subtract(t.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
            away = away.normalize().scale(6);
            steer(new Vec3(getX() + away.x, t.getY() + 10, getZ() + away.z), 0.55, 0.15);
            if (timer > 28) { phase = 0; diveTimer = 50 + random.nextInt(90); angle = Math.atan2(getZ() - t.getZ(), getX() - t.getX()); }
        }
    }

    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance()) {
            if (isDeadOrDying()) setDeltaMovement(getDeltaMovement().add(0, -0.06, 0));
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.96));
        }
        calculateEntityAnimation(false);
    }

    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }
    @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }
    @Override public boolean onClimbable() { return false; }

    @Override protected double radsPerHit() { return MutantConfig.RAD_CROW.get(); }
    @Override protected float blendSpeed(int s) { return 0.2F; }
    @Override protected SoundEvent getAmbientSound() { return ModSounds.CROW_CAW.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ModSounds.CROW_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.CROW_DEATH.get(); }
    @Override public float getVoicePitch() { return 0.9F + random.nextFloat() * 0.2F; }
    @Override protected float getSoundVolume() { return 0.7F; }
    @Override protected int getBaseExperienceReward() { return 3; }
}
