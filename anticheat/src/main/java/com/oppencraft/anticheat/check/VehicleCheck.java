package com.oppencraft.anticheat.check;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.AABB;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;
import com.oppencraft.anticheat.compat.ModCompat;

/**
 * Boat-fly / horse-fly. Only plain Minecraft rideables are checked: modded vehicles (the OppenCraft
 * aircraft, Create seats, cannons, ships) are allowed to fly and are never looked at.
 */
public final class VehicleCheck {
    private VehicleCheck() {}

    public static void onVehicleMove(ServerPlayer p, Entity v, double fromY) {
        if (!ACConfig.CHECK_VEHICLE.get() || !Violations.shouldCheck(p)) return;
        var key = BuiltInRegistries.ENTITY_TYPE.getKey(v.getType());
        if (key == null || !key.getNamespace().equals("minecraft")) return;
        if (!(v instanceof Boat || v instanceof AbstractHorse || v instanceof Pig || v instanceof Strider || v instanceof Camel)) return;
        PlayerData d = PlayerData.of(p);
        double dy = v.getY() - fromY;
        AABB b = v.getBoundingBox();
        boolean supported = !v.level().noCollision(v, new AABB(b.minX, b.minY - 0.3, b.minZ, b.maxX, b.minY + 0.01, b.maxZ))
                || v.isInWater() || v.isInLava() || v.level().containsAnyLiquid(b.inflate(0, 0.3, 0).move(0, -0.3, 0));
        if (supported || d.velocityGraceTicks > 0 || d.graceTicks > 0) {
            d.vehicleAirTicks = 0; d.vehicleRiseTicks = 0;
            return;
        }
        d.vehicleAirTicks++;
        if (dy > 0.001) d.vehicleRiseTicks++; else d.vehicleRiseTicks = 0;
        int riseLimit = v instanceof AbstractHorse ? 18 : 4;        // horses jump; boats never go up through air
        String why = null;
        if (d.vehicleRiseTicks > riseLimit) why = "rising in the air for " + d.vehicleRiseTicks + " ticks";
        else if (d.vehicleAirTicks > 30 && dy > -0.1) why = "floating in the air";
        if (why != null && !ModCompat.nearContraption(p) && !ModCompat.nearShip(p)) {
            Violations.flag(p, "VehicleFly", 1.5, v.getName().getString() + " " + why);
            d.vehicleRiseTicks = 0; d.vehicleAirTicks = 0;
            if (Violations.get(p, "VehicleFly") >= ACConfig.SETBACK_MIN_VL.get()) p.stopRiding();
        }
    }
}
