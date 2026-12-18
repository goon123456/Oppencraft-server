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
        public List<Note> notes = new ArrayList<>();        // staff notes about this player
        public List<Event> history = new ArrayList<>();     // warns, kicks, bans, mutes (newest last)
    }

    public static final class Note { public String text, by; public long time; }
    public static final class Event { public String type, reason, by; public long time; }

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
        public Set<String> knownMods = new java.util.TreeSet<>();     // the modpack's mods (saved from a staff member's game)
        public Set<String> allowedMods = new java.util.TreeSet<>();   // extra mods staff allowed
        public Set<String> blockedMods = new java.util.TreeSet<>();   // extra mods staff blocked
        public List<Area> areas = new ArrayList<>();
        public List<Report> reports = new ArrayList<>();
        public long lockdownUntil;          // 0 = off, Long.MAX_VALUE = until staff turn it off
    }

    /** A protected area: a rectangle from the bottom of the world to the sky. */
    public static final class Report {
        public String id, by, byUuid, target, targetUuid, reason, dim, handledBy = "";
        public int x, y, z;
        public long time, handled;      // handled 0 = still open
    }

    public static final class Area {
        public String id, name, dim, by;
        public int x1, z1, x2, z2;
        public boolean noDamage = true;   // players and mobs inside take no damage
        public long created;
        public boolean contains(String d, double x, double z) {
            return dim.equals(d) && x >= Math.min(x1, x2) && x < Math.max(x1, x2) + 1 && z >= Math.min(z1, z2) && z < Math.max(z1, z2) + 1;
        }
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
        if (data.knownMods == null) data.knownMods = new java.util.TreeSet<>();
        if (data.allowedMods == null) data.allowedMods = new java.util.TreeSet<>();
        if (data.blockedMods == null) data.blockedMods = new java.util.TreeSet<>();
        if (data.areas == null) data.areas = new ArrayList<>();
        if (data.reports == null) data.reports = new ArrayList<>();
        Areas.reload();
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
