package com.oppencraft.mutants.entity;

import com.oppencraft.mutants.MutantConfig;
import com.oppencraft.mutants.ModRegistry;
import com.oppencraft.mutants.Radiation;
import javax.annotation.Nullable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/** Shared base: a synced animation state with smooth client-side blending, radiation on hit, config strength. */
public abstract class Mutant extends Monster {
    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Mutant.class, EntityDataSerializers.BYTE);
    public static final int MAX_STATES = 8;
    private static final ResourceLocation HEALTH_MOD = ModRegistry.id("config_health");
    private static final ResourceLocation DAMAGE_MOD = ModRegistry.id("config_damage");

    /** client: how strongly each state's pose is blended in (0..1), previous and current tick */
    private final float[] w = new float[MAX_STATES], wO = new float[MAX_STATES];
    /** ticks since the state last changed (both sides) */
    public int stateTime;
    private byte lastState;

    protected Mutant(EntityType<? extends Mutant> type, Level level) {
        super(type, level);
        w[0] = wO[0] = 1;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(STATE, (byte) 0);
    }

    public int getState() { return entityData.get(STATE); }

    public void setState(int s) {
        if (getState() != s) entityData.set(STATE, (byte) s);
    }

    public float stateWeight(int s, float partial) { return wO[s] + (w[s] - wO[s]) * partial; }

    /** how fast poses blend (per tick) */
    protected float blendSpeed(int state) { return 0.25F; }

    /** rads given to a player per hit */
    protected abstract double radsPerHit();

    @Override
    public void tick() {
        super.tick();
        byte s = (byte) getState();
        if (s != lastState) { lastState = s; stateTime = 0; } else stateTime++;
        if (level().isClientSide) {
            for (int i = 0; i < MAX_STATES; i++) {
                wO[i] = w[i];
                float target = i == s ? 1 : 0;
                w[i] += (target - w[i]) * blendSpeed(i == s ? s : i);
                if (Math.abs(target - w[i]) < 0.005F) w[i] = target;
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) irradiate(target, 1.0);
        return hit;
    }

    protected void irradiate(Entity target, double scale) {
        if (target instanceof Player p) Radiation.add(p, radsPerHit() * scale);
    }

    /** hurts with this mob as the attacker, plus radiation; used by special attacks */
    protected boolean strike(LivingEntity target, float damage, double knock, double lift) {
        boolean hit = target.hurt(damageSources().mobAttack(this), (float) (damage * MutantConfig.DAMAGE_MULT.get()));
        if (hit) {
            irradiate(target, 1.0);
            double dx = target.getX() - getX(), dz = target.getZ() - getZ();
            double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
            double res = 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            target.push(dx / d * knock * res, lift * res, dz / d * knock * res);
            target.hurtMarked = true;
        }
        return hit;
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType reason, @Nullable SpawnGroupData data) {
        data = super.finalizeSpawn(level, diff, reason, data);
        applyConfigStrength();
        return data;
    }

    protected void applyConfigStrength() {
        scale(Attributes.MAX_HEALTH, HEALTH_MOD, MutantConfig.HEALTH_MULT.get());
        scale(Attributes.ATTACK_DAMAGE, DAMAGE_MOD, MutantConfig.DAMAGE_MULT.get());
        setHealth(getMaxHealth());
    }

    private void scale(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, ResourceLocation id, double mult) {
        AttributeInstance inst = getAttribute(attr);
        if (inst == null) return;
        inst.removeModifier(id);
        if (Math.abs(mult - 1.0) > 1e-6) inst.addPermanentModifier(new AttributeModifier(id, mult - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    protected void swingNow() { swing(InteractionHand.MAIN_HAND); }

    @Override
    protected boolean shouldDespawnInPeaceful() { return true; }

    @Override
    public int getMaxSpawnClusterSize() { return 6; }

    @Override
    protected int getBaseExperienceReward() { return 6; }
}
