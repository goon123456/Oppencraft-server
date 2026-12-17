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

/** Leaves you alone until you come close or hurt it; then it rears up and gores. Calms down if you get away. */
public class RotElk extends Mutant {
    public static final int IDLE = 0, ALERT = 1, REAR = 2;
    private int angryTicks;

    public RotElk(EntityType<? extends RotElk> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 70).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.FOLLOW_RANGE, 26).add(Attributes.ARMOR, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new GoreGoal());
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 14));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Mutant.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, p -> p.distanceToSqr(this) < 49.0));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity t = getTarget();
        if (t != null) {
            if (++angryTicks > 500 || distanceToSqr(t) > 28 * 28) { setTarget(null); angryTicks = 0; }
        } else {
            angryTicks = 0;
            if (tickCount % 10 == 0 && getState() != REAR) {
                Player p = level().getNearestPlayer(this, 14);
                setState(p != null && !p.isCreative() && !p.isSpectator() ? ALERT : IDLE);
            }
        }
    }

    @Override protected double radsPerHit() { return MutantConfig.RAD_ELK.get(); }
    @Override protected float blendSpeed(int s) { return s == REAR ? 0.3F : 0.15F; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.HORSE_BREATHE; }
    @Override protected SoundEvent getHurtSound(DamageSource d) { return ModSounds.ELK_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.ELK_DEATH.get(); }
    @Override public float getVoicePitch() { return 0.9F + random.nextFloat() * 0.12F; }
    @Override protected int getBaseExperienceReward() { return 10; }

    private final class GoreGoal extends Goal {
        private int rear, cooldown, repath;

        GoreGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { LivingEntity t = getTarget(); return t != null && t.isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { rear = 0; cooldown = 10; repath = 0; setState(IDLE); }
        @Override public void stop() { setState(IDLE); getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30, 30);
            double dist = distanceTo(t);
            if (rear > 0) {
                getNavigation().stop();
                if (--rear == 0) {
                    if (dist < 4.4) strike(t, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), 1.4, 0.45);
                    swingNow();
                    setState(IDLE); cooldown = 28 + random.nextInt(16);
                }
                return;
            }
            if (cooldown > 0) cooldown--;
            if (dist < 3.4 && cooldown <= 0) {
                rear = 14; setState(REAR);
                playSound(ModSounds.ELK_BELLOW.get(), 1.4F, 0.95F + random.nextFloat() * 0.1F);
            } else if (--repath <= 0) {
                repath = 6; getNavigation().moveTo(t, 1.5);
            }
        }
    }
}
