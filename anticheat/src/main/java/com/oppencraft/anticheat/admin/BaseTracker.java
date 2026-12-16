package com.oppencraft.anticheat.admin;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import com.oppencraft.anticheat.admin.AdminStore.Base;
import com.oppencraft.anticheat.admin.AdminStore.Cell;

/**
 * Finds player bases automatically:
 *  - setting a spawn point (bed or respawn anchor) marks a base right away;
 *  - building in one area (blocks placed, chests and machines placed, time spent) marks one once it adds up.
 * Areas are 32x32 columns per player. Nearby areas of the same player join into one base.
 */
public final class BaseTracker {
    private static final int SCORE_FOR_BASE = 250;
    private static final int MERGE_DISTANCE = 64;

    private BaseTracker() {}

    public static void onSetSpawn(PlayerSetSpawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getNewSpawn() == null || e.isForced()) return;
        BlockPos pos = e.getNewSpawn();
        String dim = e.getSpawnLevel().location().toString();
        Base b = nearestBase(p.getStringUUID(), dim, pos.getX(), pos.getZ());
        if (b == null) {
            b = newBase(p, dim, pos.getX(), pos.getY(), pos.getZ(), "Set spawn point here");
        } else if (!b.reason.contains("spawn")) {
            b.reason = b.reason + " + spawn point";
            b.x = pos.getX(); b.y = pos.getY(); b.z = pos.getZ();
        }
        b.lastActive = System.currentTimeMillis();
        AdminStore.markDirty();
    }

    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isCanceled()) return;
        BlockPos pos = e.getPos();
        Cell c = cell(p, pos);
        c.placed++;
        BlockEntity be = e.getLevel().getBlockEntity(pos);
        if (be instanceof Container || e.getPlacedBlock().hasBlockEntity()) c.containers++;
        c.sx += pos.getX(); c.sy += pos.getY(); c.sz += pos.getZ(); c.n++;
        c.lastActive = System.currentTimeMillis();
        evaluate(p, c);
        AdminStore.markDirty();
    }

    /** Once a minute for each online player. */
    public static void minute(ServerPlayer p) {
        if (p.isSpectator()) return;
        String key = key(p.getStringUUID(), p.level().dimension().location().toString(), p.blockPosition());
        Cell c = AdminStore.data.cells.get(key);
        if (c == null) return;   // only count time in places where the player has built something
        c.minutes++;
        c.lastActive = System.currentTimeMillis();
        evaluate(p, c);
        AdminStore.markDirty();
    }

    private static void evaluate(ServerPlayer p, Cell c) {
        int score = c.placed + c.containers * 15 + c.minutes * 2;
        if (c.n == 0) return;
        int x = (int) Math.round(c.sx / c.n), y = (int) Math.round(c.sy / c.n), z = (int) Math.round(c.sz / c.n);
        Base b = c.baseId == null ? null : byId(c.baseId);
        if (b == null) {
            if (score < SCORE_FOR_BASE || c.placed < 40) return;
            b = nearestBase(c.ownerUuid, c.dim, x, z);
            if (b == null) b = newBase(p, c.dim, x, y, z, "Built here");
            c.baseId = b.id;
        }
        b.score = Math.max(b.score, score);
        b.lastActive = System.currentTimeMillis();
        if (!b.reason.contains("spawn")) {
            b.x = x; b.y = y; b.z = z;
            b.reason = "Built here: " + c.placed + " blocks, " + c.containers + " chests/machines, " + c.minutes + " min";
        }
    }

    private static Cell cell(ServerPlayer p, BlockPos pos) {
        String dim = p.level().dimension().location().toString();
        return AdminStore.data.cells.computeIfAbsent(key(p.getStringUUID(), dim, pos), k -> {
            Cell c = new Cell();
            c.owner = p.getGameProfile().getName();
            c.ownerUuid = p.getStringUUID();
            c.dim = dim;
            return c;
        });
    }

    private static String key(String uuid, String dim, BlockPos pos) {
        return uuid + "|" + dim + "|" + (pos.getX() >> 5) + "|" + (pos.getZ() >> 5);
    }

    private static Base newBase(ServerPlayer p, String dim, int x, int y, int z, String reason) {
        Base b = new Base();
        b.id = UUID.randomUUID().toString().substring(0, 8);
        b.owner = p.getGameProfile().getName();
        b.ownerUuid = p.getStringUUID();
        b.dim = dim; b.x = x; b.y = y; b.z = z;
        b.reason = reason;
        b.created = b.lastActive = System.currentTimeMillis();
        AdminStore.data.bases.add(b);
        return b;
    }

    static Base byId(String id) {
        for (Base b : AdminStore.data.bases) if (b.id.equals(id)) return b;
        return null;
    }

    private static Base nearestBase(String ownerUuid, String dim, int x, int z) {
        Base best = null;
        double bestD = (double) MERGE_DISTANCE * MERGE_DISTANCE;
        for (Base b : AdminStore.data.bases) {
            if (!b.ownerUuid.equals(ownerUuid) || !b.dim.equals(dim)) continue;
            double d = (b.x - x) * (double) (b.x - x) + (b.z - z) * (double) (b.z - z);
            if (d <= bestD) { bestD = d; best = b; }
        }
        return best;
    }

    static void delete(String id) {
        AdminStore.data.bases.removeIf(b -> b.id.equals(id));
        for (Cell c : AdminStore.data.cells.values()) if (id.equals(c.baseId)) { c.baseId = null; c.placed = 0; c.containers = 0; c.minutes = 0; c.n = 0; c.sx = c.sy = c.sz = 0; }
        AdminStore.markDirty();
    }
}
