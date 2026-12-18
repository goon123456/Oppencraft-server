package com.oppencraft.anticheat.check;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.server.level.ServerPlayer;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;

/**
 * AFK bots and macros. A person's inputs are messy; an anti-AFK macro presses the same thing at exactly the
 * same interval for a long time, and an auto-clicker clicks with machine-perfect timing.
 *
 * Mining is never counted (digging is not one of the inputs we look at), so someone standing at a cobblestone
 * generator holding down the mouse button is never flagged.
 */
public final class AfkCheck {
    private static final long WINDOW_MS = 15 * 60_000L;
    private static final String[] KINDS = {"move", "jump", "rotate", "swing", "use", "sneak"};

    private AfkCheck() {}

    public static void record(PlayerData d, String kind) {
        ArrayDeque<Long> q = d.inputs.computeIfAbsent(kind, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        q.addLast(now);
        while (q.size() > 200 || !q.isEmpty() && now - q.peekFirst() > WINDOW_MS) q.removeFirst();
    }

    static void onMove(ServerPlayer p, PlayerData d, double horiz, double dy, boolean serverGround) {
        boolean moving = horiz > 0.03;
        if (moving && !d.wasMoving) record(d, "move");
        d.wasMoving = moving;
        if (dy > 0.40 && dy < 0.43 && !serverGround) record(d, "jump");
    }

    static void onRotation(ServerPlayer p, PlayerData d, float yaw, float pitch) {
        if (Float.isNaN(d.rotYaw)) { d.rotYaw = yaw; d.rotPitch = pitch; return; }
        float dyaw = yaw - d.rotYaw, dpitch = pitch - d.rotPitch;
        d.rotYaw = yaw; d.rotPitch = pitch;
        if (Math.abs(dyaw) < 0.01 && Math.abs(dpitch) < 0.01) return;
        // the same exact turn again and again (e.g. +90 degrees every 30 s)
        d.rotationSteps.addLast(Math.round(dyaw * 10) / 10f + "/" + Math.round(dpitch * 10) / 10f);
        while (d.rotationSteps.size() > 40) d.rotationSteps.removeFirst();
        long now = System.currentTimeMillis();
        ArrayDeque<Long> q = d.inputs.get("rotate");
        if (q == null || q.isEmpty() || now - q.peekLast() > 1500) record(d, "rotate");
        else { q.removeLast(); q.addLast(now); }
    }

    /** Attack packet arrival time (network thread, nanoseconds) for click-timing analysis. */
    public static void onAttackArrive(PlayerData d) {
        synchronized (d.attackNanos) {
            d.attackNanos.addLast(System.nanoTime());
            while (d.attackNanos.size() > 60) d.attackNanos.removeFirst();
        }
    }

    /** Once a second per player. */
    public static void tick(ServerPlayer p, PlayerData d) {
        if (!ACConfig.CHECK_AFK_BOTS.get() || !Violations.shouldCheck(p)) return;
        long now = System.currentTimeMillis();
        clicks(p, d);
        if (now - d.lastInputCheck < 30_000) return;
        d.lastInputCheck = now;
        if (now - d.lastAfkNotice < 10 * 60_000L) return;

        // people who chat are not bots
        ArrayDeque<Long> chat = d.inputs.get("chat");
        if (chat != null && !chat.isEmpty() && now - chat.peekLast() < WINDOW_MS) return;

        for (String kind : KINDS) {
            ArrayDeque<Long> q = d.inputs.get(kind);
            if (q == null || q.size() < 16) continue;
            List<Long> gaps = new ArrayList<>();
            Long prev = null;
            for (long t : q) { if (prev != null) gaps.add(t - prev); prev = t; }
            double mean = gaps.stream().mapToLong(x -> x).average().orElse(0);
            if (mean < 1500) continue;                     // normal play is full of quick inputs
            double var = 0;
            for (long g : gaps) var += (g - mean) * (g - mean);
            double cv = Math.sqrt(var / gaps.size()) / mean;
            long span = q.peekLast() - q.peekFirst();
            if (cv < 0.04 && span > 5 * 60_000L) {
                d.lastAfkNotice = now;
                Violations.flag(p, "AfkBot", 1.0, "");
                Alerts.notice(p, "Possible anti-AFK macro", String.format(
                        "'%s' input every %.1f s with only %.0f ms variation, %d times in a row (%d min)",
                        kind, mean / 1000, cv * mean, q.size(), span / 60_000));
                return;
            }
        }
        // the same exact camera turn over and over
        if (d.rotationSteps.size() >= 30) {
            Map<String, Integer> count = new HashMap<>();
            for (String s : d.rotationSteps) count.merge(s, 1, Integer::sum);
            var top = count.entrySet().stream().max(Map.Entry.comparingByValue()).get();
            ArrayDeque<Long> rot = d.inputs.get("rotate");
            if (top.getValue() >= d.rotationSteps.size() * 0.8 && rot != null && rot.size() >= 10
                    && rot.peekLast() - rot.peekFirst() > 3 * 60_000L) {
                d.lastAfkNotice = now;
                Violations.flag(p, "AfkBot", 1.0, "");
                Alerts.notice(p, "Possible anti-AFK macro", "turns the camera by exactly " + top.getKey()
                        + " degrees (" + top.getValue() + " of the last " + d.rotationSteps.size() + " turns)");
                d.rotationSteps.clear();
            }
        }
    }

    /** Auto-clicker: machine-perfect time between hits (people vary by 20+ ms). */
    private static void clicks(ServerPlayer p, PlayerData d) {
        long[] t;
        synchronized (d.attackNanos) {
            if (d.attackNanos.size() < 40) return;
            t = d.attackNanos.stream().mapToLong(x -> x).toArray();
        }
        long span = t[t.length - 1] - t[0];
        if (span > 120_000_000_000L) {   // older than 2 minutes: start over
            synchronized (d.attackNanos) { d.attackNanos.clear(); }
            return;
        }
        double[] gaps = new double[t.length - 1];
        double mean = 0;
        for (int i = 1; i < t.length; i++) { gaps[i - 1] = (t[i] - t[i - 1]) / 1e6; mean += gaps[i - 1]; }
        mean /= gaps.length;
        double var = 0;
        for (double g : gaps) var += (g - mean) * (g - mean);
        double std = Math.sqrt(var / gaps.length);
        if (mean < 2000 && std < 6.0) {
            Violations.flag(p, "AutoClicker", 4.0, String.format("hit every %.0f ms with only %.1f ms variation over %d hits", mean, std, t.length));
            synchronized (d.attackNanos) { d.attackNanos.clear(); }
        }
    }
}
