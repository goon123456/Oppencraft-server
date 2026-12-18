package com.oppencraft.anticheat;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Everything the checks remember about one player. Only touched on the server thread. */
public final class PlayerData {
    private static final Map<UUID, PlayerData> ALL = new ConcurrentHashMap<>();

    public static PlayerData of(ServerPlayer p) {
        return ALL.computeIfAbsent(p.getUUID(), u -> new PlayerData());
    }

    public static void remove(UUID id) { ALL.remove(id); }

    // ---- violations
    public final Map<String, Double> vl = new HashMap<>();
    public final Map<String, Long> lastAlert = new HashMap<>();
    public long exemptUntilMs;           // staff exemption (/oac exempt)

    // ---- movement
    public Vec3 lastPos;
    public Vec3 lastGoodPos;
    public int graceTicks = 60;          // ticks of no movement checks (join, teleport, respawn)
    public int velocityGraceTicks;       // after knockback, explosions, gun blasts
    public int vehicleGraceTicks;        // after leaving a vehicle / contraption / ship
    public int glideGraceTicks;          // after elytra / riptide
    public int bounceGraceTicks;         // after slime, bed, honey, bubble columns, cobwebs
    public int iceGraceTicks;
    public int airTicks;
    public int hoverTicks;
    public int risingTicks;
    public double lastDy;
    public int groundSpoofTicks;
    public double realFall;
    public boolean spoofedFall;
    public Vec3 preMovePos;              // position before the current movement packet was handled
    public final ArrayDeque<Double> horizontal = new ArrayDeque<>();   // last 20 ticks horizontal distance
    public final ArrayDeque<Double> allowed = new ArrayDeque<>();      // matching allowed distance

    // ---- timer (packet clock)
    public long timerLastNanos;
    public double timerBalanceMs;

    // ---- combat
    public long lastSwingTick;
    public long pendingAttackTick = -1;
    public final ArrayDeque<long[]> recentTargets = new ArrayDeque<>(); // {tick, entityId}
    public final ArrayDeque<Long> attackTicks = new ArrayDeque<>();
    public float lastYaw, lastPitch;
    public float yawDeltaLastTick;

    // ---- guns
    public final ArrayDeque<Long> rejectedShots = new ArrayDeque<>();
    public int gunHits, gunHeadshots, gunLongHits, gunLongHeadshots;
    public long gunStatsStartTick;

    // ---- blocks
    public BlockPos digPos;
    public long digStartTick;
    public final ArrayDeque<Long> breakTicks = new ArrayDeque<>();
    public final ArrayDeque<Long> clickTicksMs = new ArrayDeque<>();

    // ---- mining stats (x-ray hints)
    public int minedStone, minedRare;
    public long miningWindowStart;
    public final ArrayDeque<BlockPos> recentRareMined = new ArrayDeque<>();
    public int hiddenRareMined;          // rare ore mined that was buried when first seen
    public long lastMiningNotice;

    // ---- bot detection
    public int fishNibbleStart = -1;                                      // nibble timer when the bite was first seen
    public final ArrayDeque<Integer> fishReactions = new ArrayDeque<>();  // ticks from bite to reel-in
    public final ArrayDeque<float[]> fishLooks = new ArrayDeque<>();      // yaw/pitch at each catch
    public final ArrayDeque<double[]> mineSamples = new ArrayDeque<>();   // {aimOffset, gapTicks, x, y, z}
    public long lastBreakTick = -1;
    public final ArrayDeque<double[]> pendingAims = new ArrayDeque<>();
    public long lastBotNotice;
    public long lastFishNotice;

    // ---- strict extras
    public boolean kicking;
    public int graceBeforeMove;
    public boolean moversNearby;          // a contraption or ship was seen near this player recently
    public int moverScanCooldown;
    public int moverGraceTicks;           // ticks since standing on / touching a contraption or ship
    public double momentum;               // horizontal speed carried over from a moving contraption/ship
    public double moverRise;              // upward speed of the contraption/ship last stood on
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
    // knockback the server sent and is waiting to see the client take
    public double kbX, kbZ;
    public int kbWaitMoves = Integer.MIN_VALUE;
    public double kbTaken;
    public int kbIgnored;
    // vehicles
    public int vehicleAirTicks, vehicleRiseTicks;
    public double vehicleLastY = Double.NaN;
    // elytra
    public long lastRocketTick = -1000;
    public double elytraStartY = Double.NaN;
    public int elytraClimbTicks;
    // placing
    public final ArrayDeque<Long> placeTicks = new ArrayDeque<>();
    // afk bots: when each kind of input happened (ms)
    public final Map<String, ArrayDeque<Long>> inputs = new HashMap<>();
    public final ArrayDeque<String> rotationSteps = new ArrayDeque<>();
    public final ArrayDeque<Long> attackNanos = new ArrayDeque<>();
    public long lastAfkNotice;
    public long lastInputCheck;
    public boolean wasMoving;
    public float rotYaw = Float.NaN, rotPitch = Float.NaN;
    // client mods reported by Guard
    public java.util.List<String[]> mods = java.util.List.of();   // {id, version, name, file}
    public java.util.List<String> resourcePacks = java.util.List.of();
    public String brand = "";

    public boolean exempt() { return System.currentTimeMillis() < exemptUntilMs; }
}
