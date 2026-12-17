package com.oppencraft.airdrops.entity;

import com.oppencraft.airdrops.ModRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The burning signal flare: shoots up, hangs and slowly sinks while it burns bright red. */
public class SignalFlareEntity extends Entity {
    public static final int LIFE = 260;

    public SignalFlareEntity(EntityType<? extends SignalFlareEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public SignalFlareEntity(Level level, double x, double y, double z) {
        this(ModRegistry.SIGNAL_FLARE.get(), level);
        setPos(x, y, z);
        setDeltaMovement(new Vec3((level.random.nextDouble() - 0.5) * 0.05, 2.6, (level.random.nextDouble() - 0.5) * 0.05));
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        if (v.y > -0.06) v = new Vec3(v.x * 0.98, v.y * 0.90 - 0.02, v.z * 0.98); // climbs, slows, then sinks gently
        else v = new Vec3(v.x * 0.98 + 0.002, -0.06, v.z * 0.98);
        setDeltaMovement(v);
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        if (level().isClientSide) {
            for (int i = 0; i < 3; i++) {
                level().addAlwaysVisibleParticle(ModRegistry.FLARE_SPARK.get(), true, getX(), getY(), getZ(),
                        (random.nextDouble() - 0.5) * 0.08, -0.05 - random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.08);
            }
            if (tickCount % 2 == 0) {
                level().addAlwaysVisibleParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, true, getX(), getY() + 0.2, getZ(), 0, 0.02, 0);
            }
        } else if (tickCount > LIFE) {
            discard();
        }
    }

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {}
    @Override public boolean hurt(DamageSource s, float a) { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 512 * 512; }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
}
