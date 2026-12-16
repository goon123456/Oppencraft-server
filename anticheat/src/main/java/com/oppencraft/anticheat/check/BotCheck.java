package com.oppencraft.anticheat.check;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;
import com.oppencraft.anticheat.mixin.FishingHookAccessor;

/**
 * Automation bots. These only ever warn staff.
 *
 * Auto mining (Baritone and similar): bots aim at the exact centre of every block and walk while mining
 * many different blocks. A player standing at a cobblestone generator mines the same one or two blocks
 * without moving, so that is never looked at.
 *
 * Auto fishing: bots reel in after exactly the same number of ticks every time a fish bites.
 * Humans are slower and much less regular.
 */
public final class BotCheck {
    private static final int MINE_SAMPLES = 40;
    private static final int FISH_SAMPLES = 15;

    private BotCheck() {}

    // ------------------------------------------------------------------ mining

    static void onDigStart(ServerPlayer p, PlayerData d, BlockPos pos, long tick) {
        if (!ACConfig.CHECK_BOTS.get() || p.isCreative()) return;
        double aim = aimOffset(p, pos);
        long gap = d.lastBreakTick < 0 ? -1 : tick - d.lastBreakTick;
        double[] sample = {aim, gap, pos.getX(), pos.getY(), pos.getZ(), p.getX(), p.getZ(), tick};
        d.mineSamples.addLast(sample);
        d.pendingAims.addLast(sample);   // the client sends its new rotation just after the dig, so look again then
        while (d.mineSamples.size() > MINE_SAMPLES) d.mineSamples.removeFirst();
        if (d.mineSamples.size() == MINE_SAMPLES) evaluateMining(p, d);
    }

    /** First rotation update after a dig started. */
    public static void onRotation(ServerPlayer p, PlayerData d) {
        if (d.pendingAims.isEmpty()) return;
        long tick = p.server.getTickCount();
        while (!d.pendingAims.isEmpty() && tick - (long) d.pendingAims.peekFirst()[7] > 4) d.pendingAims.removeFirst();
        for (double[] s : d.pendingAims) s[0] = Math.min(s[0], aimOffset(p, new BlockPos((int) s[2], (int) s[3], (int) s[4])));
    }

    private static double aimOffset(ServerPlayer p, BlockPos pos) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getViewVector(1.0F);
        // how far from the block's centre does the line of sight pass?
        Vec3 c = Vec3.atCenterOf(pos);
        Vec3 toC = c.subtract(eye);
        double along = toC.dot(look);
        double centreOffset = along <= 0 ? 9 : toC.subtract(look.scale(along)).length();
        // and how far from the centre of the face it actually hits?
        double faceOffset = 9;
        var hit = new AABB(pos).clip(eye, eye.add(look.scale(8)));
        if (hit.isPresent()) {
            Vec3 h = hit.get();
            Vec3 rel = h.subtract(c);
            // the axis where |rel| ~ 0.5 is the face; measure the other two
            double ax = Math.abs(rel.x), ay = Math.abs(rel.y), az = Math.abs(rel.z);
            if (ax >= ay && ax >= az) faceOffset = Math.hypot(rel.y, rel.z);
            else if (ay >= ax && ay >= az) faceOffset = Math.hypot(rel.x, rel.z);
            else faceOffset = Math.hypot(rel.x, rel.y);
        }
        return Math.min(centreOffset, faceOffset);
    }

    static void onBreak(ServerPlayer p, PlayerData d, BlockPos pos, long tick) {
        d.lastBreakTick = tick;
    }

    private static void evaluateMining(ServerPlayer p, PlayerData d) {
        long now = System.currentTimeMillis();
        if (now - d.lastBotNotice < 10 * 60_000L) return;
        Set<Long> distinct = new HashSet<>();
        double minX = 1e9, maxX = -1e9, minZ = 1e9, maxZ = -1e9;
        int precise = 0;
        for (double[] s : d.mineSamples) {
            distinct.add(BlockPos.asLong((int) s[2], (int) s[3], (int) s[4]));
            minX = Math.min(minX, s[5]); maxX = Math.max(maxX, s[5]);
            minZ = Math.min(minZ, s[6]); maxZ = Math.max(maxZ, s[6]);
            if (s[0] < 0.04) precise++;
        }
        double travelled = Math.hypot(maxX - minX, maxZ - minZ);
        if (ACConfig.DEBUG.get()) com.oppencraft.anticheat.AntiCheat.LOG.info("[debug] mining {}: distinct={} travelled={} precise={}/{}",
                p.getGameProfile().getName(), distinct.size(), String.format("%.1f", travelled), precise, d.mineSamples.size()
                + " aims=" + d.mineSamples.stream().map(x -> String.format("%.3f", x[0])).toList());
        // Cobblestone / stone generators, AFK at one spot, tree farms: same few blocks, no walking. Never a bot flag.
        if (distinct.size() < 20 || travelled < 6) return;
        double preciseFrac = precise / (double) d.mineSamples.size();
        if (preciseFrac >= 0.6) {
            d.lastBotNotice = now;
            Violations.flag(p, "AutoMine", 1.0, "");
            Alerts.notice(p, "Possible mining bot", String.format(
                    "%.0f%% of the last %d blocks were aimed at the exact centre (humans: under 5%%), %d different blocks, walked %.0f blocks",
                    preciseFrac * 100, d.mineSamples.size(), distinct.size(), travelled));
            d.mineSamples.clear();
        }
    }

    // ------------------------------------------------------------------ fishing

    /** Server tick: watch for the moment a fish bites. */
    public static void tickFishing(ServerPlayer p, PlayerData d) {
        var hook = p.fishing;
        if (hook == null) { d.fishNibbleStart = -1; return; }
        int nibble = ((FishingHookAccessor) hook).oac$getNibble();
        if (nibble > 0 && d.fishNibbleStart < 0) d.fishNibbleStart = nibble;
        else if (nibble <= 0) d.fishNibbleStart = -1;
    }

    public static void onFished(ItemFishedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ACConfig.CHECK_BOTS.get() || !Violations.shouldCheck(p)) return;
        PlayerData d = PlayerData.of(p);
        if (d.fishNibbleStart < 0) return;
        int nibble = ((FishingHookAccessor) e.getHookEntity()).oac$getNibble();
        int reaction = d.fishNibbleStart - nibble;
        d.fishNibbleStart = -1;
        d.fishReactions.addLast(reaction);
        while (d.fishReactions.size() > FISH_SAMPLES) d.fishReactions.removeFirst();
        if (d.fishReactions.size() < FISH_SAMPLES) return;
        double mean = 0;
        for (int r : d.fishReactions) mean += r;
        mean /= d.fishReactions.size();
        double var = 0;
        for (int r : d.fishReactions) var += (r - mean) * (r - mean);
        double std = Math.sqrt(var / d.fishReactions.size());
        long now = System.currentTimeMillis();
        // humans: ~6-15 ticks and they vary by several ticks; bots: same tick count nearly every time
        if (std < 1.0 && mean < 8 && now - d.lastFishNotice > 10 * 60_000L) {
            d.lastFishNotice = now;
            Violations.flag(p, "AutoFish", 1.0, "");
            Alerts.notice(p, "Possible auto-fishing", String.format(
                    "reeled in %.1f ticks after every bite, varying only %.1f ticks over %d catches", mean, std, d.fishReactions.size()));
            d.fishReactions.clear();
        }
    }
}
