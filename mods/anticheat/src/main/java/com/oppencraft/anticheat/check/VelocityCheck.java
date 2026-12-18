package com.oppencraft.anticheat.check;

import net.minecraft.server.level.ServerPlayer;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;

public final class VelocityCheck {
    private VelocityCheck() {}

    public static void onKnockback(ServerPlayer p, double vx, double vy, double vz) {
        if (!ACConfig.CHECK_VELOCITY.get()) return;
        double h = Math.sqrt(vx * vx + vz * vz);
        if (h < 0.3 || p.isPassenger() || p.isInWater() || p.isInLava() || p.isFallFlying() || p.onClimbable()) return;
        if (!MovementCheck.groundBelow(p, 0.08)) return;
        PlayerData d = PlayerData.of(p);
        d.kbX = vx; d.kbZ = vz;
        d.kbTaken = 0;
        d.kbWaitMoves = -(int) Math.ceil(Math.min(p.connection.latency(), 600) / 50.0) - 1;
    }

    static void onMove(ServerPlayer p, PlayerData d, double dx, double dz) {
        if (d.kbWaitMoves == Integer.MIN_VALUE || d.kbX == 0 && d.kbZ == 0) return;
        double h = Math.sqrt(d.kbX * d.kbX + d.kbZ * d.kbZ);
        d.kbWaitMoves++;
        if (d.kbWaitMoves > 0) d.kbTaken += (dx * d.kbX + dz * d.kbZ) / h;
        if (d.kbWaitMoves < 5) return;
        double taken = d.kbTaken;
        d.kbX = 0; d.kbZ = 0;
        if (p.horizontalCollision || d.moverGraceTicks > 0 || d.vehicleGraceTicks > 0 || p.isPassenger()) return;
        if (taken < 0.15 * Math.min(1.0, h / 0.4) && Violations.shouldCheck(p)) {
            d.kbIgnored++;
            Violations.flag(p, "Velocity", d.kbIgnored >= 2 ? 2.0 : 1.0,
                    String.format("took %.0f%% of knockback", Math.max(0, taken) / (h * 1.8) * 100));
        } else d.kbIgnored = 0;
    }
}
