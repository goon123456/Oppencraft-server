package com.oppencraft.anticheat.check;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;

/**
 * Elytra without fireworks can only trade height for speed. Kinetic + height "energy" may never grow,
 * and an elytra can never hang still in the air.
 */
final class ElytraCheck {
    private ElytraCheck() {}

    static void onMove(ServerPlayer p, PlayerData d, Vec3 from, Vec3 to, double horiz, double dy) {
        if (!ACConfig.CHECK_ELYTRA.get() || !Violations.shouldCheck(p) || p.isCreative()) return;
        long tick = p.server.getTickCount();
        if (!p.level().getEntitiesOfClass(FireworkRocketEntity.class, p.getBoundingBox().inflate(3),
                r -> r.getOwner() == p).isEmpty()) d.lastRocketTick = tick;
        if (tick - d.lastRocketTick < 40 || d.velocityGraceTicks > 0 || d.moverGraceTicks > 0 || p.isInWater()) {
            d.elytraStartY = Double.NaN;
            d.elytraClimbTicks = 0;
            return;
        }
        // energy per mass: 1/2 v^2 + g h (gravity 0.08 blocks/tick^2)
        double energy = 0.5 * (horiz * horiz + dy * dy) + 0.08 * to.y;
        if (Double.isNaN(d.elytraStartY)) { d.elytraStartY = energy; return; }
        d.elytraStartY = Math.min(d.elytraStartY + 0.002, Math.max(d.elytraStartY - 0.5, energy)); // reference follows losses
        if (energy > d.elytraStartY + 0.35) {
            Violations.flag(p, "ElytraFly", 1.0, String.format("gained height/speed without fireworks (%.1f blocks)", (energy - d.elytraStartY) / 0.08));
            d.elytraStartY = energy;
        }
        if (horiz < 0.05 && Math.abs(dy) < 0.02) {
            if (++d.elytraClimbTicks > 15) {
                Violations.flag(p, "ElytraFly", 1.5, "hanging still in the air with an elytra");
                d.elytraClimbTicks = 0;
            }
        } else d.elytraClimbTicks = 0;
    }
}
