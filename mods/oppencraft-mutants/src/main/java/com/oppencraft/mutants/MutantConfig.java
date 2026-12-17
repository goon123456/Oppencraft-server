package com.oppencraft.mutants;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Server settings: world/serverconfig/oppencraft-mutants-server.toml */
public final class MutantConfig {
    private MutantConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue SPAWN_ENABLED;
    public static final ModConfigSpec.IntValue GZ_X, GZ_Z, GZ_REACH, BOSS_RING, CHECK_SECONDS, MIN_DIST, MAX_DIST, BASE_DISTANCE;
    public static final ModConfigSpec.DoubleValue CHANCE_FAR, CHANCE_GZ, HOTSPOT_STRENGTH, NIGHT_MULT, CAP_FAR, CAP_GZ;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> HOTSPOTS;
    public static final ModConfigSpec.DoubleValue HEALTH_MULT, DAMAGE_MULT, RAD_MULT;
    public static final ModConfigSpec.DoubleValue RAD_HOUND, RAD_TUSKER, RAD_ELK, RAD_CROW, RAD_BEAR;
    public static final ModConfigSpec.BooleanValue BOSS_BAR;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("spawning");
        SPAWN_ENABLED = b.comment("Mutants spawn by themselves near players (spawn eggs and /mutants always work)").define("enabled", true);
        GZ_X = b.comment("Ground Zero position (x)").defineInRange("groundZeroX", 7750, -30000000, 30000000);
        GZ_Z = b.comment("Ground Zero position (z)").defineInRange("groundZeroZ", 7750, -30000000, 30000000);
        GZ_REACH = b.comment("How far from Ground Zero its pull is felt. At this distance spawning is at the 'far' rate, at Ground Zero at the full rate.")
                .defineInRange("groundZeroReach", 7000, 100, 1000000);
        BOSS_RING = b.comment("The Two-Head only spawns within this many blocks of Ground Zero").defineInRange("twoHeadRing", 1800, 0, 1000000);
        HOTSPOTS = b.comment("Smaller hot spots (the small craters), one per entry as \"x,z,reach\"")
                .defineListAllowEmpty("hotspots", DefaultHotspots.LIST, () -> "0,0,300", o -> o instanceof String);
        HOTSPOT_STRENGTH = b.comment("How strong a small crater is compared to Ground Zero (0 - 1)").defineInRange("hotspotStrength", 0.45, 0.0, 1.0);
        CHECK_SECONDS = b.comment("Seconds between spawn attempts for each player").defineInRange("checkSeconds", 10, 1, 3600);
        CHANCE_FAR = b.comment("Chance per attempt far away from everything (0 - 1)").defineInRange("chanceFar", 0.012, 0.0, 1.0);
        CHANCE_GZ = b.comment("Chance per attempt at Ground Zero (0 - 1)").defineInRange("chanceGroundZero", 0.40, 0.0, 1.0);
        CAP_FAR = b.comment("Most mutants allowed within 72 blocks of a player, far away").defineInRange("capFar", 4.0, 0.0, 200.0);
        CAP_GZ = b.comment("Most mutants allowed within 72 blocks of a player, at Ground Zero").defineInRange("capGroundZero", 16.0, 0.0, 200.0);
        NIGHT_MULT = b.comment("Spawn chance multiplier at night").defineInRange("nightMultiplier", 1.5, 0.0, 10.0);
        MIN_DIST = b.comment("Mutants appear at least this far from the player").defineInRange("minDistance", 28, 8, 200);
        MAX_DIST = b.comment("Mutants appear at most this far from the player").defineInRange("maxDistance", 52, 12, 250);
        BASE_DISTANCE = b.comment("No natural spawns within this many blocks of an online player's bed / respawn point").defineInRange("baseDistance", 48, 0, 10000);
        b.pop();
        b.push("strength");
        HEALTH_MULT = b.comment("Multiplies every mutant's health").defineInRange("healthMultiplier", 1.0, 0.1, 100.0);
        DAMAGE_MULT = b.comment("Multiplies every mutant's damage").defineInRange("damageMultiplier", 1.0, 0.0, 100.0);
        RAD_MULT = b.comment("Multiplies the radiation every hit gives").defineInRange("radiationMultiplier", 1.0, 0.0, 100.0);
        RAD_HOUND = b.comment("Rads per hit (lethal dose in the radiation mod is 1000 by default)").defineInRange("radsAshHound", 20.0, 0.0, 10000.0);
        RAD_TUSKER = b.defineInRange("radsTusker", 30.0, 0.0, 10000.0);
        RAD_ELK = b.defineInRange("radsRotElk", 25.0, 0.0, 10000.0);
        RAD_CROW = b.defineInRange("radsCarrionCrow", 10.0, 0.0, 10000.0);
        RAD_BEAR = b.defineInRange("radsTwoHead", 60.0, 0.0, 10000.0);
        BOSS_BAR = b.comment("Show a boss bar when fighting the Two-Head").define("twoHeadBossBar", true);
        b.pop();
        SPEC = b.build();
    }

    public record Hotspot(double x, double z, double reach) {}

    private static List<? extends String> src;
    private static List<Hotspot> parsed = List.of();

    public static List<Hotspot> hotspots() {
        List<? extends String> s = HOTSPOTS.get();
        if (s != src) {
            List<Hotspot> out = new ArrayList<>();
            for (String line : s) {
                try {
                    String[] p = line.split(",");
                    out.add(new Hotspot(Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim()), Double.parseDouble(p[2].trim())));
                } catch (RuntimeException ignored) { }
            }
            parsed = out; src = s;
        }
        return parsed;
    }

    /** 0 = far from everything, 1 = at Ground Zero */
    public static double heat(double x, double z) {
        double dx = x - GZ_X.get(), dz = z - GZ_Z.get();
        double h = Math.max(0.0, 1.0 - Math.sqrt(dx * dx + dz * dz) / GZ_REACH.get());
        double hs = HOTSPOT_STRENGTH.get();
        if (hs > 0) for (Hotspot s : hotspots()) {
            double ax = x - s.x(), az = z - s.z();
            if (Math.abs(ax) > s.reach() || Math.abs(az) > s.reach()) continue;
            h = Math.max(h, hs * Math.max(0.0, 1.0 - Math.sqrt(ax * ax + az * az) / s.reach()));
        }
        return h;
    }

    public static double distToGroundZero(double x, double z) {
        double dx = x - GZ_X.get(), dz = z - GZ_Z.get();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
