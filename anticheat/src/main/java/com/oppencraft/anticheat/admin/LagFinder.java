package com.oppencraft.anticheat.admin;

import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.TickingBlockEntity;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;
import com.oppencraft.anticheat.mixin.LevelTickersAccessor;

/** Finds what is lagging the server: chunks with the most mobs/items and the most machines (ticking block entities). */
public final class LagFinder {
    private static JsonObject cached;
    private static long cachedAt;
    private static int slowSeconds;
    private static long lastWarn;
    private LagFinder() {}

    static double mspt(MinecraftServer s) { return s.getAverageTickTimeNanos() / 1_000_000.0; }

    /** Every second: tell staff when the server stays slow. */
    static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 0) return;
        double ms = mspt(s);
        if (ms < ACConfig.LAG_WARN_MSPT.get()) { slowSeconds = 0; return; }
        if (++slowSeconds < 30 || System.currentTimeMillis() - lastWarn < 600_000) return;
        lastWarn = System.currentTimeMillis();
        JsonObject j = snapshot(s, true);
        String worst = "";
        JsonArray be = j.getAsJsonArray("machines"), en = j.getAsJsonArray("entities");
        if (!be.isEmpty()) worst += " Most machines: " + where(be.get(0).getAsJsonObject()) + ".";
        if (!en.isEmpty()) worst += " Most mobs/items: " + where(en.get(0).getAsJsonObject()) + ".";
        String msg = String.format("Server is lagging: %.0f ms per tick (%.1f TPS) for 30 s.%s See the Lag page in /admin.", ms, Math.min(20, 1000 / ms), worst);
        AdminService.staffNote(msg);
        Alerts.discord("🐢 Lag", msg, 0xF1C40F);
    }

    private static String where(JsonObject c) {
        return c.get("count").getAsInt() + " at " + c.get("x").getAsInt() + " " + c.get("z").getAsInt()
                + (c.get("near").getAsString().isEmpty() ? "" : " (near " + c.get("near").getAsString() + ")");
    }

    static synchronized JsonObject snapshot(MinecraftServer s, boolean fresh) {
        long now = System.currentTimeMillis();
        if (!fresh && cached != null && now - cachedAt < 5000) return cached;
        Map<String, int[]> ent = new HashMap<>(), mach = new HashMap<>();     // key dim|cx|cz -> {count, items}
        Map<String, Integer> entTypes = new HashMap<>(), machTypes = new HashMap<>();
        int entTotal = 0, machTotal = 0, items = 0;
        for (ServerLevel l : s.getAllLevels()) {
            String dim = l.dimension().location().toString();
            for (Entity e : l.getAllEntities()) {
                if (e instanceof ServerPlayer) continue;
                entTotal++;
                ChunkPos c = e.chunkPosition();
                int[] v = ent.computeIfAbsent(dim + "|" + c.x + "|" + c.z, k -> new int[2]);
                v[0]++;
                if (e instanceof ItemEntity) { v[1]++; items++; }
                entTypes.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), 1, Integer::sum);
            }
            for (TickingBlockEntity t : ((LevelTickersAccessor) l).oac$tickers()) {
                if (t.isRemoved()) continue;
                BlockPos p = t.getPos();
                machTotal++;
                mach.computeIfAbsent(dim + "|" + (p.getX() >> 4) + "|" + (p.getZ() >> 4), k -> new int[2])[0]++;
                machTypes.merge(t.getType(), 1, Integer::sum);
            }
        }
        JsonObject o = new JsonObject();
        double ms = mspt(s);
        o.addProperty("mspt", Math.round(ms * 10) / 10.0);
        o.addProperty("tps", Math.round(Math.min(20, 1000 / Math.max(ms, 0.01)) * 10) / 10.0);
        o.addProperty("entityTotal", entTotal); o.addProperty("machineTotal", machTotal); o.addProperty("items", items);
        o.addProperty("players", s.getPlayerCount());
        o.addProperty("chunks", java.util.stream.StreamSupport.stream(s.getAllLevels().spliterator(), false)
                .mapToInt(l -> l.getChunkSource().getLoadedChunksCount()).sum());
        o.add("entities", top(s, ent, 8));
        o.add("machines", top(s, mach, 8));
        o.add("entityTypes", topTypes(entTypes, 6));
        o.add("machineTypes", topTypes(machTypes, 6));
        cached = o; cachedAt = now;
        return o;
    }

    private static JsonArray top(MinecraftServer s, Map<String, int[]> m, int n) {
        JsonArray a = new JsonArray();
        m.entrySet().stream().sorted((x, y) -> y.getValue()[0] - x.getValue()[0]).limit(n).forEach(e -> {
            String[] k = e.getKey().split("\\|");
            int x = Integer.parseInt(k[1]) * 16 + 8, z = Integer.parseInt(k[2]) * 16 + 8;
            JsonObject j = new JsonObject();
            j.addProperty("dim", k[0]); j.addProperty("x", x); j.addProperty("z", z);
            j.addProperty("count", e.getValue()[0]); j.addProperty("items", e.getValue()[1]);
            String near = ""; double best = 128 * 128;
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                if (!p.level().dimension().location().toString().equals(k[0])) continue;
                double d = p.distanceToSqr(x, p.getY(), z);
                if (d < best) { best = d; near = p.getGameProfile().getName(); }
            }
            if (near.isEmpty()) for (AdminStore.Base b : AdminStore.data.bases) {
                if (!b.dim.equals(k[0])) continue;
                double d = (b.x - x) * (double) (b.x - x) + (b.z - z) * (double) (b.z - z);
                if (d < best) { best = d; near = "base of " + b.owner; }
            }
            j.addProperty("near", near);
            a.add(j);
        });
        return a;
    }

    private static JsonArray topTypes(Map<String, Integer> m, int n) {
        JsonArray a = new JsonArray();
        m.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(n).forEach(e -> {
            String t = e.getKey();
            a.add((t.contains(":") ? t.substring(t.indexOf(':') + 1) : t).replace('_', ' ') + " " + e.getValue());
        });
        return a;
    }

    /** Remove dropped items in one chunk. */
    static int clearItems(MinecraftServer s, String dim, int x, int z) {
        ServerLevel l = s.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.ResourceLocation.parse(dim)));
        if (l == null) return 0;
        int n = 0;
        for (ItemEntity it : l.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(x - 8, l.getMinBuildHeight(), z - 8,
                x + 8, l.getMaxBuildHeight(), z + 8))) { it.discard(); n++; }
        cached = null;
        return n;
    }
}
