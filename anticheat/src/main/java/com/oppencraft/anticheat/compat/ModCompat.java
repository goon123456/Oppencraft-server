package com.oppencraft.anticheat.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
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
