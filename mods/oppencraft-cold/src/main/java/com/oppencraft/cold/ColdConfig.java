package com.oppencraft.cold;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ColdConfig {
    private ColdConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.DoubleValue DAY_TEMP, NIGHT_TEMP, UNDERGROUND_TEMP, ROOM_BONUS, COVER_BONUS;
    public static final ModConfigSpec.DoubleValue ASH_STORM_CHILL, FALLOUT_STORM_CHILL;
    public static final ModConfigSpec.IntValue ALTITUDE_START;
    public static final ModConfigSpec.DoubleValue ALTITUDE_BLOCKS_PER_DEGREE;
    public static final ModConfigSpec.DoubleValue COMFORT_TEMP, COOLING_RATE, WARMING_RATE, MAX_WARMING;
    public static final ModConfigSpec.DoubleValue WATER_CHILL, WET_CHILL, WET_DRY_TIME;
    public static final ModConfigSpec.DoubleValue SPRINT_WARMTH, HELD_WARMTH, WARMTH_EFFECT;
    public static final ModConfigSpec.IntValue GRACE_SECONDS, HOT_FOOD_SECONDS, HAND_WARMER_SECONDS;
    public static final ModConfigSpec.DoubleValue DAMAGE;
    public static final ModConfigSpec.BooleanValue METAL_ARMOR_COLD, FAHRENHEIT;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CLOTHING, HEAT_BLOCKS, HOT_FOODS, HELD_ITEMS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Oppencraft Cold. Temperatures are in degrees Celsius. Normal body temperature is 37.",
                  "Below 35 you are cold (slow), below 33 you have hypothermia (slow, weak), below 31 you start freezing to death.")
         .push("cold");
        ENABLED = b.comment("Turn the whole cold system on or off.").define("enabled", true);
        FAHRENHEIT = b.comment("Show the thermometer in Fahrenheit (true) or Celsius (false). Each player's own copy of this file decides.")
                .define("fahrenheit", true);
        b.pop();

        b.comment("How cold the air is.").push("air");
        DAY_TEMP = b.comment("Outside air temperature at midday.").defineInRange("dayTemp", -15.0, -100.0, 100.0);
        NIGHT_TEMP = b.comment("Outside air temperature at midnight.").defineInRange("nightTemp", -25.0, -100.0, 100.0);
        UNDERGROUND_TEMP = b.comment("Deep underground (no sky above and 6+ blocks under the surface) it is always this temperature.")
                .defineInRange("undergroundTemp", 4.0, -100.0, 100.0);
        ROOM_BONUS = b.comment("Warmer by this much inside a closed room (walls, roof, door shut). Fires in a closed room also give 50% more heat.")
                .defineInRange("closedRoomBonus", 12.0, 0.0, 100.0);
        COVER_BONUS = b.comment("Warmer by this much under a roof that is open at the sides (out of the wind).")
                .defineInRange("roofBonus", 4.0, 0.0, 100.0);
        ASH_STORM_CHILL = b.comment("Colder by this much outside during an ash storm (Oppencraft Atmosphere mod).")
                .defineInRange("ashStormChill", 5.0, 0.0, 100.0);
        FALLOUT_STORM_CHILL = b.comment("Colder by this much outside during a fallout storm (Oppencraft Atmosphere mod).")
                .defineInRange("falloutStormChill", 7.0, 0.0, 100.0);
        ALTITUDE_START = b.comment("Above this height it gets colder (mountains).").defineInRange("altitudeStart", 100, -64, 400);
        ALTITUDE_BLOCKS_PER_DEGREE = b.comment("1 degree colder for every this many blocks above altitudeStart.")
                .defineInRange("altitudeBlocksPerDegree", 8.0, 1.0, 1000.0);
        b.pop();

        b.comment("How fast your body cools and warms.").push("body");
        COMFORT_TEMP = b.comment("If it 'feels like' less than this, your body cools down. More than this, you warm up.")
                .defineInRange("comfortTemp", 12.0, -100.0, 100.0);
        COOLING_RATE = b.comment("Body cools by (comfortTemp - feelsLike) x this, every second.")
                .defineInRange("coolingRate", 0.0035, 0.0, 1.0);
        WARMING_RATE = b.comment("Body warms by (feelsLike - comfortTemp) x this + 0.02, every second.")
                .defineInRange("warmingRate", 0.006, 0.0, 1.0);
        MAX_WARMING = b.comment("Body never warms faster than this many degrees per second.")
                .defineInRange("maxWarming", 0.35, 0.0, 10.0);
        WATER_CHILL = b.comment("Body cools this many degrees per second while in water (clothes don't help).")
                .defineInRange("waterChill", 0.35, 0.0, 10.0);
        WET_CHILL = b.comment("When soaked, the air feels this much colder and clothes only work at 25%. It wears off as you dry.")
                .defineInRange("wetChill", 8.0, 0.0, 100.0);
        WET_DRY_TIME = b.comment("Seconds to dry off out in the cold. Near a fire or indoors you dry much faster.")
                .defineInRange("dryTime", 120.0, 1.0, 10000.0);
        DAMAGE = b.comment("Freezing damage (half-hearts) every 2 seconds when body is below 31. Gets worse the colder you are.")
                .defineInRange("freezeDamage", 1.0, 0.0, 100.0);
        GRACE_SECONDS = b.comment("After joining for the first time or respawning, you cool 4 times slower for this many seconds.")
                .defineInRange("spawnGraceSeconds", 300, 0, 100000);
        b.pop();

        b.comment("Ways to stay warm.").push("warmth");
        CLOTHING = b.comment(
                "How warm each piece of clothing is, as \"item_id=degrees\" or \"#item_tag=degrees\". Negative = makes you colder.",
                "The four winter clothes together give +40, a full leather set +20.")
                .defineListAllowEmpty("clothing", List.of(
                        "oppencraft_cold:ushanka=8", "oppencraft_cold:greatcoat=16",
                        "oppencraft_cold:wool_trousers=10", "oppencraft_cold:jackboots=6",
                        "minecraft:leather_helmet=4", "minecraft:leather_chestplate=8",
                        "minecraft:leather_leggings=5", "minecraft:leather_boots=3",
                        "minecraft:turtle_helmet=1",
                        "#oppencraft_radiation:hazmat_armor=5", "#oppencraft:radiation_suit=5"),
                        () -> "minecraft:leather_boots=3", o -> o instanceof String);
        METAL_ARMOR_COLD = b.comment("Iron, chainmail, gold, diamond and netherite armor make you 2 degrees colder per piece (cold metal).")
                .define("metalArmorIsCold", true);
        HEAT_BLOCKS = b.comment(
                "Blocks that give off heat, as \"block_id=degrees,range\". Full heat right next to it, none at 'range' blocks away.",
                "Furnaces, campfires etc. only count while lit. The strongest heat counts fully, the rest add a little.")
                .defineListAllowEmpty("heatBlocks", List.of(
                        "minecraft:campfire=38,7", "minecraft:soul_campfire=30,7",
                        "minecraft:fire=32,6", "minecraft:soul_fire=24,6",
                        "minecraft:lava=45,7", "minecraft:magma_block=12,3",
                        "minecraft:furnace=22,5", "minecraft:blast_furnace=24,5", "minecraft:smoker=22,5",
                        "minecraft:torch=5,3", "minecraft:wall_torch=5,3",
                        "minecraft:lantern=5,3", "minecraft:soul_lantern=4,3",
                        "minecraft:jack_o_lantern=5,3", "minecraft:candle=2,2",
                        "create:blaze_burner=26,6"),
                        () -> "minecraft:campfire=38,7", o -> o instanceof String);
        HELD_ITEMS = b.comment("Items that warm you a little while held in either hand.")
                .defineListAllowEmpty("heldWarmers", List.of("minecraft:torch", "minecraft:lantern", "minecraft:soul_torch",
                        "minecraft:soul_lantern", "minecraft:lava_bucket"), () -> "minecraft:torch", o -> o instanceof String);
        HELD_WARMTH = b.comment("Warmth from holding a torch or lantern.").defineInRange("heldWarmth", 4.0, 0.0, 100.0);
        SPRINT_WARMTH = b.comment("Warmth from sprinting.").defineInRange("sprintWarmth", 5.0, 0.0, 100.0);
        HOT_FOODS = b.comment("Foods that warm you up (gives the 'Warm' effect).")
                .defineListAllowEmpty("hotFoods", List.of("minecraft:mushroom_stew", "minecraft:rabbit_stew",
                        "minecraft:beetroot_soup", "minecraft:suspicious_stew"), () -> "minecraft:rabbit_stew", o -> o instanceof String);
        HOT_FOOD_SECONDS = b.comment("How long hot food keeps you warm.").defineInRange("hotFoodSeconds", 180, 0, 100000);
        HAND_WARMER_SECONDS = b.comment("How long a hand warmer keeps you warm.").defineInRange("handWarmerSeconds", 300, 0, 100000);
        WARMTH_EFFECT = b.comment("How much warmer the 'Warm' effect makes you.").defineInRange("warmEffect", 15.0, 0.0, 100.0);
        b.pop();
        SPEC = b.build();
    }

    public record Heat(double degrees, double range) {}

    private static List<? extends String> clothSrc, heatSrc, foodSrc, heldSrc;
    private static final Map<Item, Double> clothItems = new HashMap<>();
    private static final List<Map.Entry<TagKey<Item>, Double>> clothTags = new ArrayList<>();
    private static final Map<Block, Heat> heat = new HashMap<>();
    private static final List<Item> foods = new ArrayList<>(), held = new ArrayList<>();
    private static int heatRange = 7;

    private static synchronized void refresh() {
        if (CLOTHING.get() != clothSrc) {
            clothSrc = CLOTHING.get();
            clothItems.clear();
            clothTags.clear();
            for (String s : clothSrc) {
                try {
                    String[] p = s.split("=");
                    double v = Double.parseDouble(p[1].trim());
                    String id = p[0].trim();
                    if (id.startsWith("#")) {
                        clothTags.add(Map.entry(TagKey.create(Registries.ITEM, ResourceLocation.parse(id.substring(1))), v));
                    } else {
                        BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).ifPresent(i -> clothItems.put(i, v));
                    }
                } catch (Exception ignored) {
                }
            }
        }
        if (HEAT_BLOCKS.get() != heatSrc) {
            heatSrc = HEAT_BLOCKS.get();
            heat.clear();
            int range = 1;
            for (String s : heatSrc) {
                try {
                    String[] p = s.split("=");
                    String[] v = p[1].split(",");
                    Heat h = new Heat(Double.parseDouble(v[0].trim()), Double.parseDouble(v[1].trim()));
                    var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(p[0].trim()));
                    if (block.isPresent()) {
                        heat.put(block.get(), h);
                        range = Math.max(range, (int) Math.ceil(h.range()));
                    }
                } catch (Exception ignored) {
                }
            }
            heatRange = Math.min(range, 12);
        }
        if (HOT_FOODS.get() != foodSrc) {
            foodSrc = HOT_FOODS.get();
            foods.clear();
            for (String s : foodSrc) {
                try { BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(s.trim())).ifPresent(foods::add); } catch (Exception ignored) {}
            }
        }
        if (HELD_ITEMS.get() != heldSrc) {
            heldSrc = HELD_ITEMS.get();
            held.clear();
            for (String s : heldSrc) {
                try { BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(s.trim())).ifPresent(held::add); } catch (Exception ignored) {}
            }
        }
    }

    private static final String[] METAL = {"chainmail_", "iron_", "golden_", "diamond_", "netherite_"};

    public static double insulation(ItemStack stack) {
        if (stack.isEmpty()) return 0.0;
        refresh();
        Double v = clothItems.get(stack.getItem());
        if (v != null) return v;
        for (var e : clothTags) if (stack.is(e.getKey())) return e.getValue();
        if (METAL_ARMOR_COLD.get() && stack.getItem() instanceof net.minecraft.world.item.ArmorItem) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id.getNamespace().equals("minecraft")) {
                for (String m : METAL) if (id.getPath().startsWith(m)) return -2.0;
            }
        }
        return 0.0;
    }

    public static Heat heat(Block block) {
        refresh();
        return heat.get(block);
    }

    public static int heatScanRange() {
        refresh();
        return heatRange;
    }

    public static boolean isHotFood(ItemStack stack) {
        refresh();
        return foods.contains(stack.getItem());
    }

    public static boolean isHeldWarmer(ItemStack stack) {
        refresh();
        return !stack.isEmpty() && held.contains(stack.getItem());
    }

    public static double toDisplay(double c) {
        return FAHRENHEIT.get() ? c * 9.0 / 5.0 + 32.0 : c;
    }

    public static String unit() {
        return FAHRENHEIT.get() ? "°F" : "°C";
    }
}
