package com.oppencraft.anticheat;

import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

/** config/oppencraft-anticheat-common.toml */
public final class ACConfig {
    public static final ModConfigSpec SPEC;

    // general
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.IntValue ALERT_PERMISSION;
    public static final ModConfigSpec.IntValue JOIN_GRACE_SECONDS;
    public static final ModConfigSpec.IntValue ALERT_COOLDOWN_SECONDS;
    public static final ModConfigSpec.BooleanValue EXEMPT_OPS;
    public static final ModConfigSpec.BooleanValue DEBUG;

    // links (Discord etc.)
    public static final ModConfigSpec.ConfigValue<List<? extends String>> WEBHOOK_URLS;
    public static final ModConfigSpec.BooleanValue WRITE_ALERT_FILE;
    public static final ModConfigSpec.ConfigValue<String> SERVER_NAME;

    // prevention (these never kick or ban, they only undo the cheat)
    public static final ModConfigSpec.BooleanValue CANCEL_BAD_HITS;
    public static final ModConfigSpec.BooleanValue MOVEMENT_SETBACK;
    public static final ModConfigSpec.DoubleValue SETBACK_MIN_VL;

    // thresholds
    public static final ModConfigSpec.DoubleValue ALERT_VL;
    public static final ModConfigSpec.DoubleValue VL_DECAY_PER_SECOND;

    // movement
    public static final ModConfigSpec.BooleanValue CHECK_SPEED;
    public static final ModConfigSpec.BooleanValue CHECK_FLY;
    public static final ModConfigSpec.BooleanValue CHECK_NOFALL;
    public static final ModConfigSpec.BooleanValue CHECK_TIMER;
    public static final ModConfigSpec.DoubleValue SPEED_LENIENCY;

    // combat
    public static final ModConfigSpec.BooleanValue CHECK_REACH;
    public static final ModConfigSpec.DoubleValue REACH_LENIENCY;
    public static final ModConfigSpec.BooleanValue CHECK_KILLAURA;
    public static final ModConfigSpec.BooleanValue CHECK_GUNS;

    // world
    public static final ModConfigSpec.BooleanValue CHECK_BLOCK_REACH;
    public static final ModConfigSpec.BooleanValue CHECK_FASTBREAK;
    public static final ModConfigSpec.BooleanValue CHECK_INVENTORY;
    public static final ModConfigSpec.BooleanValue PROTECT_LOOT;
    public static final ModConfigSpec.BooleanValue CHECK_BOTS;

    // admin panel
    public static final ModConfigSpec.IntValue ADMIN_PERMISSION;
    public static final ModConfigSpec.BooleanValue REQUIRE_GUARD;
    public static final ModConfigSpec.IntValue WARN_LIMIT;
    public static final ModConfigSpec.IntValue WARN_BAN_MINUTES;
    public static final ModConfigSpec.IntValue WARN_EXPIRE_DAYS;
    public static final ModConfigSpec.BooleanValue BASE_FINDER;

    // anti x-ray
    public static final ModConfigSpec.BooleanValue XRAY_ENABLED;
    public static final ModConfigSpec.BooleanValue XRAY_HIDE_ORES;
    public static final ModConfigSpec.BooleanValue XRAY_HIDE_BASES;
    public static final ModConfigSpec.IntValue XRAY_BASE_REVEAL;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> XRAY_EXTRA_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> XRAY_NEVER_HIDE;
    public static final ModConfigSpec.BooleanValue XRAY_MINING_ALERTS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("General").push("general");
        ENABLED = b.comment("Turn the whole anticheat on or off.").define("enabled", true);
        ALERT_PERMISSION = b.comment("Permission level needed to see alerts in game (2 = operators).")
                .defineInRange("alertPermissionLevel", 2, 0, 4);
        JOIN_GRACE_SECONDS = b.comment("Seconds after joining, respawning or teleporting where movement is not checked.")
                .defineInRange("graceSeconds", 3, 0, 60);
        ALERT_COOLDOWN_SECONDS = b.comment("Do not repeat the same alert for the same player more often than this.")
                .defineInRange("alertCooldownSeconds", 10, 0, 600);
        EXEMPT_OPS = b.comment("Skip all checks for operators (useful while building or testing).")
                .define("exemptOperators", false);
        DEBUG = b.comment("Write extra detail about the checks to the server log (for fixing problems).").define("debug", false);
        b.pop();

        b.comment("Links: where alerts are sent besides in-game staff chat").push("links");
        WEBHOOK_URLS = b.comment("Discord webhook URLs (Server Settings > Integrations > Webhooks > Copy URL).",
                        "Every alert is posted to each URL. Leave empty to turn off.")
                .defineListAllowEmpty("webhookUrls", List.of(), () -> "", o -> o instanceof String);
        WRITE_ALERT_FILE = b.comment("Write every alert as one JSON line to logs/oppencraft-anticheat-alerts.jsonl,",
                        "so your own Discord bot (or any program) can read them.")
                .define("writeAlertFile", true);
        SERVER_NAME = b.comment("Name shown in Discord alerts.").define("serverName", "Oppencraft");
        b.pop();

        b.comment("Prevention. Nothing here kicks or bans; it only undoes what the cheat did.").push("prevention");
        CANCEL_BAD_HITS = b.comment("Cancel hits that are too far or through walls.").define("cancelBadHits", true);
        MOVEMENT_SETBACK = b.comment("Pull players back to their last good spot when they clearly fly or speed.")
                .define("movementSetback", true);
        SETBACK_MIN_VL = b.comment("Only pull back once a player's violation level for that check reaches this.")
                .defineInRange("setbackMinViolationLevel", 5.0, 0.0, 1000.0);
        b.pop();

        b.comment("Violation levels: every failed check adds points, points slowly fade.").push("violations");
        ALERT_VL = b.comment("Staff are warned when a player's points for one check reach this.")
                .defineInRange("alertViolationLevel", 5.0, 0.0, 1000.0);
        VL_DECAY_PER_SECOND = b.comment("Points removed per second per check.")
                .defineInRange("decayPerSecond", 0.05, 0.0, 100.0);
        b.pop();

        b.push("movement");
        CHECK_SPEED = b.define("speed", true);
        CHECK_FLY = b.define("fly", true);
        CHECK_NOFALL = b.define("noFall", true);
        CHECK_TIMER = b.comment("Game sped up on the client (sends moves faster than 20 per second).").define("timer", true);
        SPEED_LENIENCY = b.comment("Extra speed allowed, as a multiplier. 1.25 = 25% faster than the fastest legit move.")
                .defineInRange("speedLeniency", 1.25, 1.0, 5.0);
        b.pop();

        b.push("combat");
        CHECK_REACH = b.define("reach", true);
        REACH_LENIENCY = b.comment("Blocks of extra reach allowed for lag.").defineInRange("reachLeniency", 0.6, 0.0, 5.0);
        CHECK_KILLAURA = b.comment("Killaura: hitting many targets at once, hitting behind you, hitting through walls, no arm swing.")
                .define("killaura", true);
        CHECK_GUNS = b.comment("TaCZ: firing faster than the gun allows / without ammo, impossible headshot rates.")
                .define("guns", true);
        b.pop();

        b.push("world");
        CHECK_BLOCK_REACH = b.define("blockReach", true);
        CHECK_FASTBREAK = b.define("fastBreak", true);
        CHECK_INVENTORY = b.comment("Inventory: impossible click speed (chest stealers).").define("inventory", true);
        PROTECT_LOOT = b.comment("Ruin loot containers: stop Create contraptions carrying them off, warn on break attempts.")
                .define("protectLootContainers", true);
        CHECK_BOTS = b.comment("Bots: auto mining (Baritone etc.) and auto fishing. Only warns staff.",
                        "Standing still at a cobblestone generator is never flagged.")
                .define("automationBots", true);
        b.pop();

        b.comment("Admin panel (/admin or Right Shift with the Oppencraft Guard mod)").push("admin");
        ADMIN_PERMISSION = b.comment("Permission level needed to use the admin panel (3 = most operators, 4 = owner).")
                .defineInRange("adminPermissionLevel", 3, 1, 4);
        REQUIRE_GUARD = b.comment("Kick players whose game does not answer as the Oppencraft Guard mod (it gives the hardware id).")
                .define("requireGuardMod", true);
        WARN_LIMIT = b.comment("Warnings before an automatic temporary ban. 0 = never ban automatically.")
                .defineInRange("warningsBeforeBan", 3, 0, 100);
        WARN_BAN_MINUTES = b.comment("Length of that automatic ban in minutes (1440 = 1 day).")
                .defineInRange("warningBanMinutes", 1440, 1, 525600);
        WARN_EXPIRE_DAYS = b.comment("Warnings older than this many days no longer count.").defineInRange("warningExpireDays", 30, 1, 3650);
        BASE_FINDER = b.comment("Find player bases automatically (spawn points and building activity).").define("baseFinder", true);
        b.pop();

        b.comment("Anti x-ray: blocks that are completely buried are sent to players as plain stone.",
                "They appear for real as soon as anything next to them is opened up.").push("antiXray");
        XRAY_ENABLED = b.define("enabled", true);
        XRAY_HIDE_ORES = b.comment("Hide buried ores (everything in the c:ores tag).").define("hideOres", true);
        XRAY_HIDE_BASES = b.comment("Hide underground chests, barrels, beds, furnaces, Create machines and any other block",
                        "with stored data until the player is close, so x-ray and freecam cannot find underground bases.")
                .define("hideBases", true);
        XRAY_BASE_REVEAL = b.comment("Underground base blocks (chests, furnaces, machines...) are only sent to a player",
                        "once they are this many blocks away or closer. Blocks above ground are never hidden this way.")
                .defineInRange("baseRevealDistance", 32, 8, 128);
        XRAY_EXTRA_BLOCKS = b.comment("More blocks to hide when buried, e.g. \"minecraft:spawner\".")
                .defineListAllowEmpty("extraHiddenBlocks", List.of("minecraft:spawner", "minecraft:obsidian",
                        "minecraft:crying_obsidian", "minecraft:glowstone", "minecraft:sea_lantern", "minecraft:redstone_block"),
                        () -> "", o -> o instanceof String);
        XRAY_NEVER_HIDE = b.comment("Blocks that are never hidden.").defineListAllowEmpty("neverHide", List.of(),
                () -> "", o -> o instanceof String);
        XRAY_MINING_ALERTS = b.comment("Warn staff when a player mines far more rare ore than normal.").define("miningAlerts", true);
        b.pop();

        SPEC = b.build();
    }

    private ACConfig() {}
}
