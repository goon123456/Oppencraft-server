package com.oppencraft.anticheat.check;

import net.minecraft.server.level.ServerPlayer;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;

/**
 * Anti-knockback. When the server knocks a player back (a hit, an arrow), the next few moves must
 * go at least a little in that direction. Walking against it slows it down but never cancels it.
 */
public final class VelocityCheck {
    private VelocityCheck() {}

    /** Called from the packet filter when the server sends the player its own knockback. */
    public static void onKnockback(ServerPlayer p, double vx, double vy, double vz) {
        if (!ACConfig.CHECK_VELOCITY.get()) return;
        double h = Math.sqrt(vx * vx + vz * vz);
        if (h < 0.3 || p.isPassenger() || p.isInWater() || p.isInLava() || p.isFallFlying() || p.onClimbable()) return;
        if (!MovementCheck.groundBelow(p, 0.08)) return;     // only judge knockback taken while standing
        PlayerData d = PlayerData.of(p);
        d.kbX = vx; d.kbZ = vz;
        d.kbTaken = 0;
        // ignore the moves the client sent before it could have received the knockback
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
        // vanilla moves ~0.7+ blocks over 5 ticks; even walking straight into it leaves well over 0.25
        if (taken < 0.15 * Math.min(1.0, h / 0.4) && Violations.shouldCheck(p)) {
            d.kbIgnored++;
            Violations.flag(p, "Velocity", d.kbIgnored >= 2 ? 2.0 : 1.0,
                    String.format("took %.0f%% of knockback", Math.max(0, taken) / (h * 1.8) * 100));
        } else d.kbIgnored = 0;
    }
}
