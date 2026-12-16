package com.oppencraft.guard.client;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.world.phys.AABB;

/** What the server allowed this staff member to see. Empty for everyone else. */
public final class EspState {
    public record Box(AABB box, String name, int color) {}

    public static volatile IntOpenHashSet glow = new IntOpenHashSet();
    public static volatile List<Box> entities = List.of();
    public static volatile List<Box> blocks = List.of();

    private EspState() {}

    public static void clear() {
        glow = new IntOpenHashSet();
        entities = List.of();
        blocks = List.of();
    }

    public static void update(JsonObject o) {
        IntOpenHashSet g = new IntOpenHashSet();
        if (o.has("glow")) for (JsonElement e : o.getAsJsonArray("glow")) g.add(e.getAsInt());
        glow = g;
        List<Box> ents = new ArrayList<>();
        addEntities(ents, o, "players", 0x55FF55);
        addEntities(ents, o, "npcs", 0xFF5555);
        entities = ents;
        if (o.has("chests") || o.has("loot") || o.has("ores")) {
            List<Box> bl = new ArrayList<>();
            addBlocks(bl, o, "chests", 0xFFAA00);
            addBlocks(bl, o, "loot", 0xFF55FF);
            if (o.has("ores")) for (JsonElement e : o.getAsJsonArray("ores")) {
                JsonArray a = e.getAsJsonArray();
                String type = a.size() > 3 ? a.get(3).getAsString() : "";
                int color = type.contains("diamond") ? 0x55FFFF : type.contains("emerald") ? 0x55FF55 : type.contains("gold") ? 0xFFD700
                        : type.contains("iron") ? 0xD8AF93 : type.contains("redstone") ? 0xFF0000 : type.contains("lapis") ? 0x3355FF
                        : type.contains("debris") ? 0x8B4513 : type.contains("coal") ? 0x333333 : 0xAAAAAA;
                bl.add(new Box(new AABB(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(),
                        a.get(0).getAsInt() + 1, a.get(1).getAsInt() + 1, a.get(2).getAsInt() + 1), type, color));
            }
            blocks = bl;
        } else if (!o.has("players") && !o.has("npcs")) {
            blocks = List.of();
        }
    }

    private static void addEntities(List<Box> out, JsonObject o, String key, int color) {
        if (!o.has(key)) return;
        for (JsonElement e : o.getAsJsonArray(key)) {
            JsonObject j = e.getAsJsonObject();
            out.add(new Box(new AABB(j.get("x0").getAsDouble(), j.get("y0").getAsDouble(), j.get("z0").getAsDouble(),
                    j.get("x1").getAsDouble(), j.get("y1").getAsDouble(), j.get("z1").getAsDouble()), j.get("name").getAsString(), color));
        }
    }

    private static void addBlocks(List<Box> out, JsonObject o, String key, int color) {
        if (!o.has(key)) return;
        for (JsonElement e : o.getAsJsonArray(key)) {
            JsonArray a = e.getAsJsonArray();
            int x = a.get(0).getAsInt(), y = a.get(1).getAsInt(), z = a.get(2).getAsInt();
            out.add(new Box(new AABB(x, y, z, x + 1, y + 1, z + 1), key, color));
        }
    }
}
