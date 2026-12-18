package com.oppencraft.anticheat.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.ModList;

import com.oppencraft.anticheat.AntiCheat;

/** Safe entry points to other mods. Each mod's classes are only touched when that mod is installed. */
public final class ModCompat {
    public static boolean CREATE, SABLE, TACZ;

    private ModCompat() {}

    public static void init() {
        ModList mods = ModList.get();
        CREATE = mods.isLoaded("create");
        SABLE = mods.isLoaded("sable");
        TACZ = mods.isLoaded("tacz");
        AntiCheat.LOG.info("Oppencraft anticheat compat: create={} sable={} tacz={}", CREATE, SABLE, TACZ);
        if (CREATE) {
            try { CreateCompat.registerLootGuard(); }
            catch (Throwable t) { AntiCheat.LOG.warn("Create loot guard not registered: {}", t.toString()); }
        }
    }

    /** True when the player rides, stands on or touches a Create contraption. */
    public static boolean nearContraption(ServerPlayer p) {
        if (!CREATE) return false;
        try { return CreateCompat.nearContraption(p); } catch (Throwable t) { return false; }
    }

    /** True when the player is on or next to a Sable / Create Aeronautics ship. */
    public static boolean nearShip(ServerPlayer p) {
        if (!SABLE) return false;
        try { return SableCompat.nearShip(p); } catch (Throwable t) { return false; }
    }

    /** Simple Voice Chat groups for the admin panel. */
    public static com.google.gson.JsonObject voiceGroups(net.minecraft.server.MinecraftServer server) {
        if (!ModList.get().isLoaded("voicechat")) {
            var o = new com.google.gson.JsonObject();
            o.addProperty("installed", false);
            o.add("groups", new com.google.gson.JsonArray());
            return o;
        }
        try { return VoiceCompat.groups(server); } catch (Throwable t) { AntiCheat.oops(t); return new com.google.gson.JsonObject(); }
    }

    public static String voiceJoin(ServerPlayer p, String groupId) {
        if (!ModList.get().isLoaded("voicechat")) return "Simple Voice Chat is not installed on the server.";
        try { return VoiceCompat.join(p, groupId); } catch (Throwable t) { AntiCheat.oops(t); return "Voice chat error: " + t; }
    }

    /** What a moving Create contraption or Sable ship does to a player standing on / against it. */
    public static boolean anyMoverNear(ServerPlayer p, double range) {
        try { if (CREATE && CreateCompat.anyNear(p, range)) return true; } catch (Throwable ignored) {}
        try { if (SABLE && SableCompat.anyNear(p, range)) return true; } catch (Throwable ignored) {}
        return false;
    }

    /** null = not touching any contraption or ship. */
    public static Support support(ServerPlayer p) {
        Support s = null;
        if (CREATE) try { s = CreateCompat.support(p); } catch (Throwable t) { AntiCheat.oops(t); }
        if (s == null && SABLE) try { s = SableCompat.support(p); } catch (Throwable t) { AntiCheat.oops(t); }
        return s;
    }

    /** Points just below the feet (corners + centre, two depths). */
    static List<Vec3> underPoints(AABB b) {
        List<Vec3> out = new ArrayList<>();
        double cx = (b.minX + b.maxX) / 2, cz = (b.minZ + b.maxZ) / 2;
        for (double dy : new double[]{0.05, 0.35, 0.7}) {
            double y = b.minY - dy;
            out.add(new Vec3(cx, y, cz));
            out.add(new Vec3(b.minX + 0.02, y, b.minZ + 0.02)); out.add(new Vec3(b.maxX - 0.02, y, b.minZ + 0.02));
            out.add(new Vec3(b.minX + 0.02, y, b.maxZ - 0.02)); out.add(new Vec3(b.maxX - 0.02, y, b.maxZ - 0.02));
        }
        return out;
    }

    /** Points just outside the sides of the body (feet, waist and head height). */
    static List<Vec3> sidePoints(AABB b) {
        List<Vec3> out = new ArrayList<>();
        double cx = (b.minX + b.maxX) / 2, cz = (b.minZ + b.maxZ) / 2, e = 0.25;
        for (double y : new double[]{b.minY + 0.1, (b.minY + b.maxY) / 2, b.maxY - 0.1}) {
            out.add(new Vec3(b.minX - e, y, cz)); out.add(new Vec3(b.maxX + e, y, cz));
            out.add(new Vec3(cx, y, b.minZ - e)); out.add(new Vec3(cx, y, b.maxZ + e));
        }
        out.add(new Vec3(cx, b.maxY + 0.15, cz));   // ceiling (pushed by something above)
        return out;
    }

    static boolean pointInShape(VoxelShape shape, double x, double y, double z) {
        if (shape.isEmpty()) return false;
        for (AABB a : shape.toAabbs()) if (a.inflate(0.06).contains(x, y, z)) return true;
        return false;
    }

    /** Squared distance from a point to a block, following ships (their blocks live far away in storage). */
    public static double distSqToBlock(Level level, Vec3 from, BlockPos pos) {
        Vec3 c = Vec3.atCenterOf(pos);
        if (SABLE) {
            try { return SableCompat.distSq(level, from, c); } catch (Throwable ignored) {}
        }
        return from.distanceToSqr(c);
    }

    /** True if the block sits on a ship (then we skip block reach/ray checks). */
    public static boolean onShip(Level level, BlockPos pos) {
        if (!SABLE) return false;
        try { return SableCompat.onShip(level, pos); } catch (Throwable t) { return false; }
    }

    /** Ruin loot containers carry NeoForgeData.opLoot (set by our KubeJS scripts). */
    public static boolean isLootContainer(BlockEntity be) {
        return be != null && be.getPersistentData().contains("opLoot");
    }
}
