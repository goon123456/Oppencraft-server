package com.oppencraft.anticheat.admin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.oppencraft.anticheat.AntiCheat;
import net.neoforged.fml.loading.FMLPaths;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The map's ruin sites for the admin panel's Ruins tab. Read from config/oppencraft-ruins.json, which is
 * created from the built-in list on first start. Edit that file to add or move sites; it is re-read
 * automatically when it changes (no restart needed).
 */
public final class RuinList {
    private static JsonArray ruins = new JsonArray();
    private static long loadedStamp = Long.MIN_VALUE;

    private RuinList() { }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("oppencraft-ruins.json"); }

    public static synchronized JsonArray get() {
        Path f = file();
        try {
            if (!Files.exists(f)) {
                try (InputStream in = RuinList.class.getResourceAsStream("/data/oppencraft_anticheat/default-ruins.json")) {
                    if (in != null) Files.copy(in, f);
                }
            }
            long stamp = Files.exists(f) ? Files.getLastModifiedTime(f).toMillis() ^ Files.size(f) : 0;
            if (stamp != loadedStamp) {
                loadedStamp = stamp;
                ruins = parse(Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8) : "[]");
                AntiCheat.LOG.info("[Oppencraft Admin] loaded {} ruin locations from {}", ruins.size(), f.getFileName());
            }
        } catch (Exception e) {
            AntiCheat.LOG.warn("[Oppencraft Admin] could not read {}: {}", f.getFileName(), e.toString());
        }
        return ruins;
    }

    /** Keeps only well-formed entries: name + x/y/z, other fields optional. */
    private static JsonArray parse(String text) {
        JsonArray out = new JsonArray();
        JsonElement root = JsonParser.parseString(text);
        if (!root.isJsonArray()) return out;
        for (JsonElement e : root.getAsJsonArray()) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            if (!o.has("name") || !o.has("x") || !o.has("y") || !o.has("z")) continue;
            JsonObject r = new JsonObject();
            r.addProperty("name", o.get("name").getAsString());
            r.addProperty("type", o.has("type") ? o.get("type").getAsString() : "other");
            r.addProperty("x", o.get("x").getAsInt());
            r.addProperty("y", o.get("y").getAsInt());
            r.addProperty("z", o.get("z").getAsInt());
            r.addProperty("dim", o.has("dim") ? o.get("dim").getAsString() : "minecraft:overworld");
            r.addProperty("buildings", o.has("buildings") ? o.get("buildings").getAsInt() : 0);
            r.addProperty("loot", o.has("loot_containers") ? o.get("loot_containers").getAsInt() : 0);
            r.addProperty("radiated", o.has("radiated") && o.get("radiated").getAsBoolean());
            out.add(r);
        }
        return out;
    }
}
