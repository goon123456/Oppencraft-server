package com.oppencraft.airdrops.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class CargoPlaneEntity extends Entity {
    private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(CargoPlaneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> RAMP_OPEN = SynchedEntityData.defineId(CargoPlaneEntity.class, EntityDataSerializers.BOOLEAN);
    public long flightId;
    private int unmanagedTicks;

    public CargoPlaneEntity(EntityType<? extends CargoPlaneEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(SPEED, 1.6F);
        b.define(RAMP_OPEN, false);
    }

    public void setFlight(float yawDeg, float speed, boolean rampOpen) {
        setYRot(yawDeg);
        entityData.set(SPEED, speed);
        entityData.set(RAMP_OPEN, rampOpen);
        unmanagedTicks = 0;
    }

    public float speed() { return entityData.get(SPEED); }
    public boolean rampOpen() { return entityData.get(RAMP_OPEN); }

    public Vec3 heading() {
        double r = Math.toRadians(getYRot());
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && ++unmanagedTicks > 40 && !getTags().contains("showcase")) {
            discard();
        }
    }

    @Override public boolean hurt(DamageSource s, float a) { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 640 * 640; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(20, 8, 20); }
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
}
