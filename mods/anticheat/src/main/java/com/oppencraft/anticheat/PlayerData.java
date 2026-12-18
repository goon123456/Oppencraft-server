package com.oppencraft.anticheat;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class PlayerData {
    private static final Map<UUID, PlayerData> ALL = new ConcurrentHashMap<>();

    public static PlayerData of(ServerPlayer p) {
        return ALL.computeIfAbsent(p.getUUID(), u -> new PlayerData());
    }

    public static void remove(UUID id) { ALL.remove(id); }

    public final Map<String, Double> vl = new HashMap<>();
    public final Map<String, Long> lastAlert = new HashMap<>();
    public long exemptUntilMs;

    public Vec3 lastPos;
    public Vec3 lastGoodPos;
    public int graceTicks = 60;
    public int velocityGraceTicks;
    public int vehicleGraceTicks;
    public int glideGraceTicks;
    public int bounceGraceTicks;
    public int iceGraceTicks;
    public int airTicks;
    public int hoverTicks;
    public int risingTicks;
    public double lastDy;
    public int groundSpoofTicks;
    public double realFall;
    public boolean spoofedFall;
    public Vec3 preMovePos;
    public final ArrayDeque<Double> horizontal = new ArrayDeque<>();
    public final ArrayDeque<Double> allowed = new ArrayDeque<>();

    public long timerLastNanos;
    public double timerBalanceMs;

    public long lastSwingTick;
    public long pendingAttackTick = -1;
    public final ArrayDeque<long[]> recentTargets = new ArrayDeque<>();
    public final ArrayDeque<Long> attackTicks = new ArrayDeque<>();
    public float lastYaw, lastPitch;
    public float yawDeltaLastTick;

    public final ArrayDeque<Long> rejectedShots = new ArrayDeque<>();
    public int gunHits, gunHeadshots, gunLongHits, gunLongHeadshots;
    public long gunStatsStartTick;

    public BlockPos digPos;
    public long digStartTick;
    public final ArrayDeque<Long> breakTicks = new ArrayDeque<>();
    public final ArrayDeque<Long> clickTicksMs = new ArrayDeque<>();

    public int minedStone, minedRare;
    public long miningWindowStart;
    public final ArrayDeque<BlockPos> recentRareMined = new ArrayDeque<>();
    public int hiddenRareMined;
    public long lastMiningNotice;

    public int fishNibbleStart = -1;
    public final ArrayDeque<Integer> fishReactions = new ArrayDeque<>();
    public final ArrayDeque<float[]> fishLooks = new ArrayDeque<>();
    public final ArrayDeque<double[]> mineSamples = new ArrayDeque<>();
    public long lastBreakTick = -1;
    public final ArrayDeque<double[]> pendingAims = new ArrayDeque<>();
    public long lastBotNotice;
    public long lastFishNotice;

    public boolean kicking;
    public int graceBeforeMove;
    public boolean moversNearby;
    public int moverScanCooldown;
    public int moverGraceTicks;
    public double momentum;
    public double moverRise;
    public String moverName = "";
    public int stepFlags;
    public int jesusTicks;
    public int phaseTicks;
    public int noSlowTicks;
    public int useTicks;
    public int omniTicks;
    public int starveSprintTicks;
    public int invMoveTicks;
    public boolean lastClientGround;
    public final ArrayDeque<Double> slowSamples = new ArrayDeque<>();
    public double kbX, kbZ;
    public int kbWaitMoves = Integer.MIN_VALUE;
    public double kbTaken;
    public int kbIgnored;
    public int vehicleAirTicks, vehicleRiseTicks;
    public double vehicleLastY = Double.NaN;
    public long lastRocketTick = -1000;
    public double elytraStartY = Double.NaN;
    public int elytraClimbTicks;
    public final ArrayDeque<Long> placeTicks = new ArrayDeque<>();
    public final Map<String, ArrayDeque<Long>> inputs = new HashMap<>();
    public final ArrayDeque<String> rotationSteps = new ArrayDeque<>();
    public final ArrayDeque<Long> attackNanos = new ArrayDeque<>();
    public long lastAfkNotice;
    public long lastInputCheck;
    public boolean wasMoving;
    public float rotYaw = Float.NaN, rotPitch = Float.NaN;
    public java.util.List<String[]> mods = java.util.List.of();
    public java.util.List<String> resourcePacks = java.util.List.of();
    public String brand = "";

    public boolean exempt() { return System.currentTimeMillis() < exemptUntilMs; }
}
