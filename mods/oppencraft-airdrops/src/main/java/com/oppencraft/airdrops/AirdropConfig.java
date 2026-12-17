package com.oppencraft.airdrops;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Server settings: world/serverconfig/oppencraft-airdrops-server.toml */
public final class AirdropConfig {
    private AirdropConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue RANDOM_ENABLED;
    public static final ModConfigSpec.IntValue RANDOM_MIN_MINUTES, RANDOM_MAX_MINUTES, RANDOM_MIN_PLAYERS;
    public static final ModConfigSpec.IntValue BASE_DISTANCE, BASE_ACTIVE_DAYS, WORLD_MARGIN;
    public static final ModConfigSpec.IntValue FLARE_DELAY_SECONDS, FALL_SECONDS, FLARE_BASE_DISTANCE, FLARE_SCATTER, FLARE_MIN_PITCH;
    public static final ModConfigSpec.IntValue PLANE_HEIGHT, UNLOCK_SECONDS, DESPAWN_LOCKED_MINUTES, DESPAWN_OPENED_MINUTES, MAX_ACTIVE_DROPS;
    public static final ModConfigSpec.ConfigValue<String> ANNOUNCE, MARKER_VISIBILITY, LOOT_TABLE;
    public static final ModConfigSpec.IntValue ANNOUNCE_ROUNDING;
    public static final ModConfigSpec.BooleanValue NPC_ENABLED;
    public static final ModConfigSpec.IntValue NPC_WAVES, NPC_PER_WAVE, NPC_MIN_DISTANCE, NPC_MAX_DISTANCE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> NPC_FACTIONS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("random_drops");
        RANDOM_ENABLED = b.comment("Random supply drops on/off").define("enabled", true);
        RANDOM_MIN_MINUTES = b.comment("Shortest time between random drops (minutes)").defineInRange("minMinutes", 90, 1, 100000);
        RANDOM_MAX_MINUTES = b.comment("Longest time between random drops (minutes)").defineInRange("maxMinutes", 90, 1, 100000);
        RANDOM_MIN_PLAYERS = b.comment("Random drops only happen with at least this many players online").defineInRange("minPlayersOnline", 3, 0, 1000);
        BASE_DISTANCE = b.comment("Random drops always land at least this many blocks from every active player base (bed / respawn point)")
                .defineInRange("minDistanceFromBases", 1000, 0, 100000);
        BASE_ACTIVE_DAYS = b.comment("A base counts as active if its owner played within this many days").defineInRange("baseActiveDays", 14, 1, 3650);
        WORLD_MARGIN = b.comment("Keep random drops this far inside the world border").defineInRange("worldBorderMargin", 300, 0, 10000);
        b.pop();

        b.push("flare_gun");
        FLARE_DELAY_SECONDS = b.comment("Seconds from firing the flare until the crate is dropped from the plane").defineInRange("dropDelaySeconds", 120, 5, 3600);
        FLARE_BASE_DISTANCE = b.comment("Flares can't be fired within this many blocks of any active base (0 = anywhere)").defineInRange("minDistanceFromBases", 300, 0, 100000);
        FLARE_SCATTER = b.comment("The crate lands up to this many blocks away from where the flare was fired").defineInRange("scatterBlocks", 30, 0, 500);
        FLARE_MIN_PITCH = b.comment("How straight up the gun must point, in degrees above the horizon (90 = exactly up)").defineInRange("minUpAngle", 75, 0, 90);
        b.pop();

        b.push("drop");
        FALL_SECONDS = b.comment("Seconds the crate takes to float down under its parachute").defineInRange("fallSeconds", 60, 5, 600);
        PLANE_HEIGHT = b.comment("Plane flies this many blocks above the ground at the drop point").defineInRange("planeHeight", 110, 30, 300);
        UNLOCK_SECONDS = b.comment("Seconds the locked crate takes to open after a player starts the timer").defineInRange("unlockSeconds", 600, 5, 36000);
        DESPAWN_LOCKED_MINUTES = b.comment("A crate nobody starts disappears after this many minutes").defineInRange("despawnUntouchedMinutes", 60, 1, 100000);
        DESPAWN_OPENED_MINUTES = b.comment("An opened crate disappears this many minutes after opening (sooner once empty)").defineInRange("despawnOpenedMinutes", 5, 1, 100000);
        MAX_ACTIVE_DROPS = b.comment("Most drops that can be in progress at once (planes + crates on the ground)").defineInRange("maxActiveDrops", 6, 1, 100);
        LOOT_TABLE = b.comment("Loot table for crates. The Oppencraft KubeJS loot scripts make oppencraft:ruins/airdrop; if it is missing the built-in one is used")
                .define("lootTable", "oppencraft:ruins/airdrop");
        ANNOUNCE = b.comment("Chat message when a plane is inbound: none, approximate (rounded coordinates) or exact").define("announce", "approximate");
        ANNOUNCE_ROUNDING = b.comment("For 'approximate': coordinates are rounded to this many blocks").defineInRange("approximateRounding", 100, 10, 5000);
        MARKER_VISIBILITY = b.comment("Who sees the crate on the minimap once its timer starts: everyone or activator").define("minimapMarker", "everyone");
        b.pop();

        b.push("soldiers");
        NPC_ENABLED = b.comment("Spawn hostile soldiers while a crate unlocks").define("enabled", true);
        NPC_WAVES = b.comment("Number of waves during the unlock timer").defineInRange("waves", 3, 0, 20);
        NPC_PER_WAVE = b.comment("Soldiers per wave").defineInRange("soldiersPerWave", 5, 0, 30);
        NPC_MIN_DISTANCE = b.comment("Soldiers spawn at least this far from the crate").defineInRange("minSpawnDistance", 50, 10, 300);
        NPC_MAX_DISTANCE = b.comment("Soldiers spawn at most this far from the crate").defineInRange("maxSpawnDistance", 80, 10, 400);
        NPC_FACTIONS = b.comment("Entity types used for the soldiers; one is picked per crate so they don't fight each other")
                .defineListAllowEmpty("entityTypes", List.of("simpleenemymod:ruunit"), () -> "", o -> o instanceof String);
        b.pop();
        SPEC = b.build();
    }
}
