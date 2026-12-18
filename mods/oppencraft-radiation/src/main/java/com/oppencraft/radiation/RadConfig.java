package com.oppencraft.radiation;

import java.util.ArrayList;
import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class RadConfig {
    private RadConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ZONES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BIOMES;
    public static final ModConfigSpec.DoubleValue BACKGROUND;
    public static final ModConfigSpec.DoubleValue LETHAL_DOSE;
    public static final ModConfigSpec.DoubleValue RECOVERY_PER_SECOND;
    public static final ModConfigSpec.DoubleValue RADAWAY_AMOUNT;
    public static final ModConfigSpec.IntValue SUIT_WEAR_SECONDS;
    public static final ModConfigSpec.BooleanValue SHELTER_UNDERGROUND;
    public static final ModConfigSpec.DoubleValue STORM_RATE;
    public static final ModConfigSpec.DoubleValue STORM_GZ_X, STORM_GZ_Z, STORM_GZ_BOOST, STORM_GZ_RADIUS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Oppencraft Radiation settings. Doses are in 'rads'. Edit, save, and the game picks it up (or restart).")
         .push("radiation");
        ZONES = b.comment(
                "Radiation zones in the Overworld, one per line, as \"x,z,radius,strength\".",
                "strength = rads per second at the centre; it fades to 0 at the edge of the radius.",
                "Defaults are the 42 blast craters of the Oppencraft nuclear-winter map (Ground Zero is the first, at 7750,7750).")
                .defineListAllowEmpty("zones", DefaultZones.LIST, () -> "0,0,100,1", o -> o instanceof String);
        BIOMES = b.comment(
                "Whole biomes that are radioactive, as \"biome_id=rads_per_second\", for example \"minecraft:badlands=0.5\".",
                "Empty by default.")
                .defineListAllowEmpty("biomes", List.of(), () -> "minecraft:badlands=0.5", o -> o instanceof String);
        BACKGROUND = b.comment("Rads per second everywhere in the Overworld (0 = only zones and biomes are radioactive).")
                .defineInRange("background", 0.0, 0.0, 100.0);
        LETHAL_DOSE = b.comment("Dose at which a player dies. Sickness starts at 20%, gets worse at 40%, 60% and 80% of this.")
                .defineInRange("lethalDose", 1000.0, 10.0, 1_000_000.0);
        RECOVERY_PER_SECOND = b.comment("Rads the body clears by itself every second while out of radiation.")
                .defineInRange("recoveryPerSecond", 0.2, 0.0, 1000.0);
        RADAWAY_AMOUNT = b.comment("Rads removed by one RadAway.")
                .defineInRange("radawayAmount", 300.0, 0.0, 1_000_000.0);
        SUIT_WEAR_SECONDS = b.comment("While a hazmat piece is blocking radiation, it loses 1 durability every this many seconds (0 = never).")
                .defineInRange("suitWearSeconds", 10, 0, 100000);
        SHELTER_UNDERGROUND = b.comment("If true, being underground (no sky above you and 10+ blocks below the surface) blocks radiation.")
                .define("shelterUnderground", true);
        b.pop();
        b.comment("Fallout storms (the storms come from the Oppencraft Atmosphere mod; this sets how much radiation they give).",
                  "During a storm every player soaks up radiation, indoors or not, unless they are underground",
                  "(no sky above and 10+ blocks below the surface) or wear ALL FOUR hazmat pieces. Fewer pieces don't help.")
         .push("fallout_storms");
        STORM_RATE = b.comment("Rads per second from a fallout storm, far from Ground Zero.")
                .defineInRange("stormRadsPerSecond", 1.0, 0.0, 1000.0);
        STORM_GZ_X = b.comment("Ground Zero position (X), where fallout storms are worst.").defineInRange("groundZeroX", 7750.0, -30_000_000.0, 30_000_000.0);
        STORM_GZ_Z = b.comment("Ground Zero position (Z).").defineInRange("groundZeroZ", 7750.0, -30_000_000.0, 30_000_000.0);
        STORM_GZ_BOOST = b.comment("How many times stronger the storm is right at Ground Zero (it fades back to normal at groundZeroRadius).")
                .defineInRange("groundZeroTimes", 8.0, 1.0, 1000.0);
        STORM_GZ_RADIUS = b.comment("Distance in blocks from Ground Zero where the storm is back to normal strength.")
                .defineInRange("groundZeroRadius", 3000.0, 1.0, 100000.0);
        b.pop();
        SPEC = b.build();
    }

    public record Zone(double x, double z, double radius, double strength) {}
    public record BiomeRad(String biome, double rate) {}

    private static List<? extends String> zonesSrc;
    private static List<Zone> zones = List.of();
    private static List<? extends String> biomesSrc;
    private static List<BiomeRad> biomes = List.of();

    public static List<Zone> zones() {
        List<? extends String> src = ZONES.get();
        if (src != zonesSrc) {
            List<Zone> out = new ArrayList<>();
            for (String s : src) {
                try {
                    String[] p = s.split(",");
                    out.add(new Zone(Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim()),
                            Double.parseDouble(p[2].trim()), Double.parseDouble(p[3].trim())));
                } catch (Exception ignored) {
                }
            }
            zones = out;
            zonesSrc = src;
        }
        return zones;
    }

    public static List<BiomeRad> biomes() {
        List<? extends String> src = BIOMES.get();
        if (src != biomesSrc) {
            List<BiomeRad> out = new ArrayList<>();
            for (String s : src) {
                try {
                    String[] p = s.split("=");
                    out.add(new BiomeRad(p[0].trim(), Double.parseDouble(p[1].trim())));
                } catch (Exception ignored) {
                }
            }
            biomes = out;
            biomesSrc = src;
        }
        return biomes;
    }
}
