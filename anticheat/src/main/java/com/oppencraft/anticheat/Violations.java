package com.oppencraft.anticheat;

import java.util.Map;

import net.minecraft.server.level.ServerPlayer;

public final class Violations {
    private Violations() {}

    /** Adds points to a check and warns staff when the alert level is reached. Returns the new level. */
    public static double flag(ServerPlayer player, String check, double amount, String detail) {
        PlayerData d = PlayerData.of(player);
        double v = d.vl.merge(check, amount, Double::sum);
        if (v >= ACConfig.ALERT_VL.get()) {
            long now = System.currentTimeMillis();
            Long last = d.lastAlert.get(check);
            if (last == null || now - last >= ACConfig.ALERT_COOLDOWN_SECONDS.get() * 1000L) {
                d.lastAlert.put(check, now);
                Alerts.violation(player, check, v, detail);
            }
        }
        return v;
    }

    public static double get(ServerPlayer player, String check) {
        return PlayerData.of(player).vl.getOrDefault(check, 0.0);
    }

    /** Called once per second for each player. */
    public static void decay(PlayerData d) {
        double dec = ACConfig.VL_DECAY_PER_SECOND.get();
        if (dec <= 0) return;
        for (Map.Entry<String, Double> e : d.vl.entrySet()) e.setValue(Math.max(0, e.getValue() - dec));
    }

    /** Should this player be checked at all? */
    public static boolean shouldCheck(ServerPlayer p) {
        if (!ACConfig.ENABLED.get()) return false;
        if (p.isSpectator()) return false;
        if (ACConfig.EXEMPT_OPS.get() && p.hasPermissions(2)) return false;
        if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) return false;   // Create deployers etc.
        return !PlayerData.of(p).exempt();
    }
}
