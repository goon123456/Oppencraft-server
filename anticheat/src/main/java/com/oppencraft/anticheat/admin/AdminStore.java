package com.oppencraft.anticheat.admin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import com.oppencraft.anticheat.AntiCheat;

/** Everything the admin panel remembers, saved as world/oppencraft-admin.json. */
public final class AdminStore {
    public static final class Warn { public String reason; public String by; public long time; }

    public static final class PlayerRec {
        public String name;
        public Set<String> ips = new LinkedHashSet<>();
        public Set<String> hwids = new LinkedHashSet<>();
        public List<Warn> warns = new ArrayList<>();
        public long firstSeen, lastSeen;
        public long playMinutes;
    }

    public static final class HwidBan {
        public String hwid, name, uuid, reason, by;
        public long created, expires;   // expires 0 = never
    }

    public static final class Base {
        public String id, owner, ownerUuid, dim, reason, label = "";
        public int x, y, z;
        public long created, lastActive;
        public int score;
    }

    public static final class Cell {
        public String owner, ownerUuid, dim;
        public int placed, containers, minutes;
        public double sx, sy, sz; public int n;
        public long lastActive;
        public String baseId;
    }

    public static final class Data {
        public Map<String, PlayerRec> players = new LinkedHashMap<>();
        public List<HwidBan> hwidBans = new ArrayList<>();
        public List<Base> bases = new ArrayList<>();
        public Map<String, Cell> cells = new LinkedHashMap<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static Data data = new Data();
    private static Path file;
    private static boolean dirty;

    private AdminStore() {}

    public static void load(MinecraftServer server) {
        file = server.getWorldPath(LevelResource.ROOT).resolve("oppencraft-admin.json");
        data = new Data();
        if (Files.exists(file)) {
            try {
                Data d = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
                if (d != null) data = d;
            } catch (Exception e) {
                AntiCheat.LOG.error("Could not read {} (starting empty, old file kept as .broken)", file, e);
                try { Files.copy(file, file.resolveSibling("oppencraft-admin.json.broken"), StandardCopyOption.REPLACE_EXISTING); }
                catch (IOException ignored) {}
            }
        }
        if (data.players == null) data.players = new LinkedHashMap<>();
        if (data.hwidBans == null) data.hwidBans = new ArrayList<>();
        if (data.bases == null) data.bases = new ArrayList<>();
        if (data.cells == null) data.cells = new LinkedHashMap<>();
    }

    public static void markDirty() { dirty = true; }

    public static void saveIfDirty() {
        if (dirty) save();
    }

    public static synchronized void save() {
        if (file == null) return;
        dirty = false;
        try {
            Path tmp = file.resolveSibling("oppencraft-admin.json.tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            AntiCheat.LOG.error("Could not save {}", file, e);
        }
    }

    public static PlayerRec player(String uuid, String name) {
        PlayerRec r = data.players.computeIfAbsent(uuid, u -> new PlayerRec());
        if (name != null) r.name = name;
        return r;
    }
}
