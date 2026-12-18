package com.oppencraft.atmosphere;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class AtmoConfig {
    private AtmoConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue FORCE_SNOW;
    public static final ModConfigSpec.ConfigValue<String> SKY_COLOR;
    public static final ModConfigSpec.BooleanValue GREY_SKY;
    public static final ModConfigSpec.BooleanValue SHOW_CLOUDS;
    public static final ModConfigSpec.DoubleValue FOG_START;
    public static final ModConfigSpec.DoubleValue FOG_END;
    public static final ModConfigSpec.BooleanValue DARK_NIGHTS;
    public static final ModConfigSpec.DoubleValue NIGHT_LIGHT;
    public static final ModConfigSpec.DoubleValue DAY_LIGHT;
    public static final ModConfigSpec.IntValue ASH_PARTICLES;
    public static final ModConfigSpec.BooleanValue ASH_STORMS;
    public static final ModConfigSpec.IntValue ASH_GAP_MIN, ASH_GAP_MAX, ASH_LENGTH_MIN, ASH_LENGTH_MAX;
    public static final ModConfigSpec.ConfigValue<String> ASH_SKY_COLOR;
    public static final ModConfigSpec.DoubleValue ASH_FOG_END;
    public static final ModConfigSpec.IntValue ASH_STORM_PARTICLES;
    public static final ModConfigSpec.BooleanValue FALLOUT_STORMS;
    public static final ModConfigSpec.IntValue FALLOUT_GAP_MIN, FALLOUT_GAP_MAX, FALLOUT_LENGTH_MIN, FALLOUT_LENGTH_MAX, FALLOUT_WARNING_SECONDS, SIREN_RANGE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> SIREN_TOWERS;
    public static final ModConfigSpec.ConfigValue<String> FALLOUT_SKY_COLOR;
    public static final ModConfigSpec.DoubleValue FALLOUT_FOG_END;
    public static final ModConfigSpec.IntValue FALLOUT_PARTICLES;
    public static final ModConfigSpec.BooleanValue FALLOUT_SOUNDS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Oppencraft Atmosphere settings (Overworld only).",
                  "forceSnow is used by the SERVER. Everything else is how things LOOK, and is read by each player's own game.")
         .push("atmosphere");
        FORCE_SNOW = b.comment("Keep it snowing all the time (no clear weather, no thunderstorms).")
                .define("forceSnow", true);
        GREY_SKY = b.comment("Replace the blue sky, sun, moon and stars with a flat, ash-grey overcast sky.")
                .define("greySky", true);
        SKY_COLOR = b.comment("Colour of the sky and fog at midday, as a hex colour like 8A8884 (darker = gloomier).")
                .define("skyColor", "8A8884");
        SHOW_CLOUDS = b.comment("Show the normal Minecraft clouds above the fog.")
                .define("showClouds", false);
        FOG_START = b.comment("Distance in blocks where the fog starts.")
                .defineInRange("fogStart", 12.0, 0.0, 1024.0);
        FOG_END = b.comment("Distance in blocks where the fog is solid (you can't see past this). Normal Minecraft = your render distance.")
                .defineInRange("fogEnd", 110.0, 8.0, 1024.0);
        DARK_NIGHTS = b.comment("Truly dark nights and caves: light level 0 is pitch black, whatever the player's Brightness setting.",
                                "Torches, lamps and other block lights still work normally. Night Vision still works.")
                .define("darkNights", true);
        NIGHT_LIGHT = b.comment("How much light the night sky gives: 0.0 = none at all (pitch black), 0.1 = very faint, 1.0 = as bright as day.")
                .defineInRange("nightLight", 0.0, 0.0, 1.0);
        DAY_LIGHT = b.comment("How bright daylight is under the ash clouds: 1.0 = normal Minecraft day, 0.75 = gloomy overcast, 0.5 = very dim.")
                .defineInRange("dayLight", 0.75, 0.1, 1.0);
        ASH_PARTICLES = b.comment("Grey ash flakes drifting in the air around each player (0 = off, 4 = light, 15 = heavy).")
                .defineInRange("ashParticles", 4, 0, 40);
        b.pop();
        b.comment("Ash storms: every so often the snow turns into falling grey ash, the sky goes darker and browner,",
                  "and the fog closes in. Operators can use /ashstorm start [minutes], /ashstorm stop and /ashstorm status.")
         .push("ash_storms");
        ASH_STORMS = b.comment("Have ash storms happen by themselves (used by the SERVER).")
                .define("ashStorms", true);
        ASH_GAP_MIN = b.comment("Shortest time between ash storms, in real minutes (SERVER).")
                .defineInRange("minutesBetweenMin", 40, 1, 100000);
        ASH_GAP_MAX = b.comment("Longest time between ash storms, in real minutes (SERVER).")
                .defineInRange("minutesBetweenMax", 90, 1, 100000);
        ASH_LENGTH_MIN = b.comment("Shortest ash storm, in real minutes (SERVER).")
                .defineInRange("stormMinutesMin", 5, 1, 100000);
        ASH_LENGTH_MAX = b.comment("Longest ash storm, in real minutes (SERVER).")
                .defineInRange("stormMinutesMax", 15, 1, 100000);
        ASH_SKY_COLOR = b.comment("Sky and fog colour during an ash storm (hex colour).")
                .define("stormSkyColor", "5E5650");
        ASH_FOG_END = b.comment("How far you can see during an ash storm, in blocks.")
                .defineInRange("stormFogEnd", 56.0, 8.0, 1024.0);
        ASH_STORM_PARTICLES = b.comment("Extra drifting ash flakes during an ash storm (0 = none).")
                .defineInRange("stormAshParticles", 20, 0, 80);
        b.pop();
        b.comment("Fallout storms: rare RADIOACTIVE storms. The siren towers wail first, then the sky turns sickly yellow-green",
                  "and fallout comes down like the ash. With the Oppencraft Radiation mod installed, players soak up radiation",
                  "unless they are underground or wear all four hazmat pieces (how much is set in the radiation mod's settings).",
                  "Operators: /fallout start [minutes] (sirens first), /fallout now [minutes], /fallout stop, /fallout status,",
                  "/fallout sirens (list known siren towers), /fallout sirentest (sound every siren once).")
         .push("fallout_storms");
        FALLOUT_STORMS = b.comment("Have fallout storms happen by themselves (used by the SERVER).")
                .define("falloutStorms", true);
        FALLOUT_GAP_MIN = b.comment("Shortest time between fallout storms, in real minutes (SERVER).")
                .defineInRange("minutesBetweenMin", 90, 1, 100000);
        FALLOUT_GAP_MAX = b.comment("Longest time between fallout storms, in real minutes (SERVER).")
                .defineInRange("minutesBetweenMax", 180, 1, 100000);
        FALLOUT_LENGTH_MIN = b.comment("Shortest fallout storm, in real minutes (SERVER).")
                .defineInRange("stormMinutesMin", 5, 1, 100000);
        FALLOUT_LENGTH_MAX = b.comment("Longest fallout storm, in real minutes (SERVER).")
                .defineInRange("stormMinutesMax", 10, 1, 100000);
        FALLOUT_WARNING_SECONDS = b.comment("How many seconds before the storm the siren towers start wailing (SERVER).",
                                            "There is no other warning: players far from a siren get none.")
                .defineInRange("warningSeconds", 30, 1, 3600);
        SIREN_RANGE = b.comment("How far away, in blocks, a siren tower can be heard (SERVER).")
                .defineInRange("sirenRangeBlocks", 256, 16, 2048);
        SIREN_TOWERS = b.comment("Where siren towers get built, as \"x,z\" (SERVER). Each tower is built by itself the first time",
                                 "that area is loaded, on the nearest clear, flat spot within 48 blocks (never on a building or road).",
                                 "Defaults: the City (two towers), the 6 towns and the 3 military bases of the Oppencraft map.",
                                 "Removing a line does not remove a tower that is already built.")
                .defineListAllowEmpty("sirenTowers", java.util.List.of(
                        "6450,6700", "6600,6560", "1600,216", "-5272,-5088", "4752,-6048", "-3976,6736", "-6960,1920", "576,6552",
                        "7680,1504", "2912,-9152", "-7624,7624"), () -> "0,0", o -> o instanceof String);
        FALLOUT_SKY_COLOR = b.comment("Sky and fog colour during a fallout storm (hex colour).")
                .define("stormSkyColor", "687238");
        FALLOUT_FOG_END = b.comment("How far you can see during a fallout storm, in blocks.")
                .defineInRange("stormFogEnd", 48.0, 8.0, 1024.0);
        FALLOUT_PARTICLES = b.comment("Glowing fallout specks drifting around you during a fallout storm (0 = none).")
                .defineInRange("stormParticles", 18, 0, 80);
        FALLOUT_SOUNDS = b.comment("Play the low rumble during a fallout storm (each player's own setting).")
                .define("sounds", true);
        b.pop();
        SPEC = b.build();
    }

    private static String colorSrc;
    private static float[] color = {0.54F, 0.53F, 0.52F};

    private static String ashSrc;
    private static float[] ashColor = {0.37F, 0.34F, 0.31F};

    public static float[] ashSkyColor() {
        String s = ASH_SKY_COLOR.get();
        if (!s.equals(ashSrc)) {
            try {
                int c = Integer.parseInt(s.trim().replace("#", ""), 16);
                ashColor = new float[]{((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F};
            } catch (Exception ignored) {
            }
            ashSrc = s;
        }
        return ashColor;
    }

    private static String falloutSrc;
    private static float[] falloutColor = {0.48F, 0.52F, 0.27F};

    public static float[] falloutSkyColor() {
        String s = FALLOUT_SKY_COLOR.get();
        if (!s.equals(falloutSrc)) {
            try {
                int c = Integer.parseInt(s.trim().replace("#", ""), 16);
                falloutColor = new float[]{((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F};
            } catch (Exception ignored) {
            }
            falloutSrc = s;
        }
        return falloutColor;
    }

    public static float[] skyColor() {
        String s = SKY_COLOR.get();
        if (!s.equals(colorSrc)) {
            try {
                int c = Integer.parseInt(s.trim().replace("#", ""), 16);
                color = new float[]{((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F};
            } catch (Exception ignored) {
            }
            colorSrc = s;
        }
        return color;
    }
}
