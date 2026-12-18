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

    // punishment
    public static final ModConfigSpec.BooleanValue AUTO_KICK;
    public static final ModConfigSpec.DoubleValue KICK_VL;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> KICK_CHECKS;

    // client mods (reported by the Oppencraft Guard mod)
    public static final ModConfigSpec.BooleanValue MOD_CHECK;
    public static final ModConfigSpec.BooleanValue REFUSE_CHEAT_MODS;
    public static final ModConfigSpec.BooleanValue ONLY_KNOWN_MODS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXTRA_BLOCKED_MODS;

    // strict movement extras
    public static final ModConfigSpec.BooleanValue CHECK_STEP;
    public static final ModConfigSpec.BooleanValue CHECK_JESUS;
    public static final ModConfigSpec.BooleanValue CHECK_PHASE;
    public static final ModConfigSpec.BooleanValue CHECK_NOSLOW;
    public static final ModConfigSpec.BooleanValue CHECK_VELOCITY;
    public static final ModConfigSpec.BooleanValue CHECK_VEHICLE;
    public static final ModConfigSpec.BooleanValue CHECK_ELYTRA;
    public static final ModConfigSpec.BooleanValue CHECK_BADPACKETS;
    public static final ModConfigSpec.BooleanValue CHECK_SCAFFOLD;
    public static final ModConfigSpec.BooleanValue CHECK_INVMOVE;
    public static final ModConfigSpec.BooleanValue CHECK_AFK_BOTS;
    public static final ModConfigSpec.BooleanValue CHECK_CONTRAPTION_FLY;

    // combat tag / protected areas
    public static final ModConfigSpec.IntValue COMBAT_TAG_SECONDS;
    public static final ModConfigSpec.BooleanValue COMBAT_LOG_KILL;
    public static final ModConfigSpec.BooleanValue AREAS_ENABLED;
    public static final ModConfigSpec.BooleanValue MISSILES_HURT_AREAS;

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
    public static final ModConfigSpec.BooleanValue REQUIRE_GUARD;
    public static final ModConfigSpec.IntValue WARN_LIMIT;
    public static final ModConfigSpec.IntValue WARN_BAN_MINUTES;
    public static final ModConfigSpec.IntValue WARN_EXPIRE_DAYS;
    public static final ModConfigSpec.BooleanValue BASE_FINDER;

    // community protection (big public server, few staff)
    public static final ModConfigSpec.BooleanValue REPORTS;
    public static final ModConfigSpec.IntValue REPORT_COOLDOWN;
    public static final ModConfigSpec.BooleanValue BLOCK_LOG;
    public static final ModConfigSpec.IntValue BLOCK_LOG_DAYS;
    public static final ModConfigSpec.BooleanValue CHAT_FILTER;
    public static final ModConfigSpec.IntValue CHAT_MAX_PER_5S;
    public static final ModConfigSpec.BooleanValue CHAT_BLOCK_LINKS;
    public static final ModConfigSpec.BooleanValue CHAT_CAPS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CHAT_WORDS;
    public static final ModConfigSpec.IntValue CHAT_STRIKES_TO_MUTE;
    public static final ModConfigSpec.IntValue MAX_ACCOUNTS_PER_IP;
    public static final ModConfigSpec.IntValue NEW_JOINS_PER_MINUTE;
    public static final ModConfigSpec.IntValue JOIN_TRIES_PER_IP;
    public static final ModConfigSpec.IntValue AUTO_LOCKDOWN_MINUTES;
    public static final ModConfigSpec.IntValue PACKETS_PER_SECOND;
    public static final ModConfigSpec.IntValue LAG_WARN_MSPT;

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

        b.comment("Punishment: what happens when a check is SURE (its points reach kickViolationLevel).",
                "Below that, staff are only warned. Nothing here bans; bans stay a staff decision.").push("punishment");
        AUTO_KICK = b.comment("Kick players automatically when a check is sure they cheat.").define("autoKick", true);
        KICK_VL = b.comment("Points a check must reach before the automatic kick (alerts start at alertViolationLevel).")
                .defineInRange("kickViolationLevel", 20.0, 1.0, 1000.0);
        KICK_CHECKS = b.comment("Checks that are allowed to kick. Bot and x-ray hints are never listed: they only warn staff.")
                .defineListAllowEmpty("kickChecks", List.of("Fly", "Speed", "Timer", "NoFall", "Reach", "Killaura", "AutoClicker",
                        "Nuker", "FastBreak", "Step", "Jesus", "Phase", "NoSlow", "Velocity", "VehicleFly", "ElytraFly",
                        "BadPackets", "Scaffold", "InventoryMove", "Inventory", "CheatMod"), () -> "", o -> o instanceof String);
        b.pop();

        b.comment("Client mods. The Oppencraft Guard mod reports every player's mod list when they join.").push("clientMods");
        MOD_CHECK = b.comment("Look at players' mod lists.").define("enabled", true);
        REFUSE_CHEAT_MODS = b.comment("Refuse to let players join with a known cheat / x-ray / freecam / world-downloader mod.")
                .define("refuseCheatMods", true);
        ONLY_KNOWN_MODS = b.comment("VERY strict: refuse anyone with a mod that is not on the server, not on the modpack list and",
                "not allowed in the admin panel. Off = such mods are only shown to staff (minimaps etc. stay allowed).")
                .define("onlyKnownMods", false);
        EXTRA_BLOCKED_MODS = b.comment("More mod ids or name parts to treat as cheat mods.")
                .defineListAllowEmpty("extraBlockedMods", List.of(), () -> "", o -> o instanceof String);
        b.pop();

        b.comment("Combat logging and protected areas").push("combat");
        COMBAT_TAG_SECONDS = b.comment("Seconds a player stays 'in combat' after hitting or being hit by a player or hostile NPC.")
                .defineInRange("combatTagSeconds", 300, 5, 3600);
        COMBAT_LOG_KILL = b.comment("Logging out while in combat kills the player (items drop where they stood).")
                .define("combatLogKill", true);
        AREAS_ENABLED = b.comment("Protected areas made in the admin panel (no block changes or damage; ops excepted).")
                .define("protectedAreas", true);
        MISSILES_HURT_AREAS = b.comment("Let OppenCraft missiles (blasts, craters, fallout) damage protected areas and the people in them.")
                .define("missilesHurtAreas", false);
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
        CHECK_CONTRAPTION_FLY = b.comment("Only excuse players who actually stand on or touch a Create contraption or ship,",
                "instead of anyone near one.").define("strictContraptions", true);
        CHECK_STEP = b.comment("Walking straight up blocks higher than a stair.").define("step", true);
        CHECK_JESUS = b.comment("Walking on water or lava.").define("jesus", true);
        CHECK_PHASE = b.comment("Walking through solid blocks.").define("phase", true);
        CHECK_NOSLOW = b.comment("Full speed while eating, blocking, using a bow or sneaking.").define("noSlow", true);
        CHECK_VELOCITY = b.comment("Ignoring knockback.").define("antiKnockback", true);
        CHECK_VEHICLE = b.comment("Boats, horses and other rideables flying or too fast.").define("vehicles", true);
        CHECK_ELYTRA = b.comment("Elytra flying upward or too fast without fireworks.").define("elytra", true);
        CHECK_BADPACKETS = b.comment("Impossible packets: looking past straight up/down, sprinting while starving or backwards.")
                .define("badPackets", true);
        CHECK_INVMOVE = b.comment("Walking around with a chest or other container open.").define("inventoryMove", true);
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
        CHECK_SCAFFOLD = b.comment("Placing blocks faster than possible, or on faces you cannot see (scaffold/tower hacks).")
                .define("scaffold", true);
        CHECK_AFK_BOTS = b.comment("Anti-AFK macros and AFK auto-clickers (perfectly repeating inputs for a long time).",
                "Mining at a cobblestone generator is never counted.").define("afkBots", true);
        b.pop();

        b.comment("Admin panel (/admin or Right Shift with the Oppencraft Guard mod)").push("admin");
        REQUIRE_GUARD = b.comment("Kick players whose game does not answer as the Oppencraft Guard mod (it gives the hardware id).")
                .define("requireGuardMod", true);
        WARN_LIMIT = b.comment("Warnings before an automatic temporary ban. 0 = never ban automatically.")
                .defineInRange("warningsBeforeBan", 3, 0, 100);
        WARN_BAN_MINUTES = b.comment("Length of that automatic ban in minutes (1440 = 1 day).")
                .defineInRange("warningBanMinutes", 1440, 1, 525600);
        WARN_EXPIRE_DAYS = b.comment("Warnings older than this many days no longer count.").defineInRange("warningExpireDays", 30, 1, 3650);
        BASE_FINDER = b.comment("Find player bases automatically (spawn points and building activity).").define("baseFinder", true);
        b.pop();

        b.comment("Community protection: reports, block log, chat filter, bot raids, packet floods, lag").push("community");
        REPORTS = b.comment("/report <player> <reason> for everyone; reports go to staff, the panel and Discord.").define("reports", true);
        REPORT_COOLDOWN = b.comment("Seconds between two reports from the same player.").defineInRange("reportCooldownSeconds", 60, 0, 3600);
        BLOCK_LOG = b.comment("Log who broke/placed blocks and took/put items in containers (/inspect, /lookup; staff only).")
                .define("blockLog", true);
        BLOCK_LOG_DAYS = b.comment("Days of block log kept on disk.").defineInRange("blockLogDays", 30, 1, 3650);
        CHAT_FILTER = b.comment("Chat protection: spam, repeated messages, caps, links and filtered words. Staff are never filtered.")
                .define("chatFilter", true);
        CHAT_MAX_PER_5S = b.comment("Most chat messages (and /msg) per 5 seconds.").defineInRange("maxMessagesPer5Seconds", 4, 1, 100);
        CHAT_BLOCK_LINKS = b.comment("Block web links and Discord invites (advertising).").define("blockLinks", true);
        CHAT_CAPS = b.comment("Turn messages that are mostly CAPITALS into lower case.").define("fixCaps", true);
        CHAT_WORDS = b.comment("Filtered words (replaced with ****). Letters like 4->a, 1->i, 0->o, 3->e, 5->s, @->a count too.",
                        "Use a * at the end to also match longer words (e.g. \"slur*\").")
                .defineListAllowEmpty("filteredWords", List.of("nigger*", "nigga*", "faggot*", "fag", "retard*", "tranny*", "kys",
                        "kill yourself", "chink*", "spic", "kike*"), () -> "", o -> o instanceof String);
        CHAT_STRIKES_TO_MUTE = b.comment("Chat rule breaks within 10 minutes before an automatic mute (5 min, then 15, then 60).")
                .defineInRange("strikesBeforeMute", 3, 1, 100);
        MAX_ACCOUNTS_PER_IP = b.comment("Most players online from one IP address (0 = no limit). Staff are not counted.")
                .defineInRange("maxAccountsPerIp", 3, 0, 100);
        JOIN_TRIES_PER_IP = b.comment("Join attempts from one IP address in one minute before it must wait.")
                .defineInRange("joinAttemptsPerIpPerMinute", 8, 1, 1000);
        NEW_JOINS_PER_MINUTE = b.comment("Brand-new players joining in one minute before the server locks itself down (bot raid). 0 = off.")
                .defineInRange("newPlayersPerMinuteBeforeLockdown", 15, 0, 1000);
        AUTO_LOCKDOWN_MINUTES = b.comment("How long an automatic lockdown lasts. During lockdown only players seen before can join.")
                .defineInRange("autoLockdownMinutes", 10, 1, 1440);
        PACKETS_PER_SECOND = b.comment("Kick a connection that sends more packets than this in one second (crash/lag clients).")
                .defineInRange("maxPacketsPerSecond", 800, 100, 100000);
        LAG_WARN_MSPT = b.comment("Tell staff when the server takes longer than this many ms per tick for 30 seconds (50 = lagging).")
                .defineInRange("lagWarningMspt", 60, 20, 1000);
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
