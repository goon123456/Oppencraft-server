package com.oppencraft.anticheat.compat;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class SableCompat {
    private SableCompat() {}

    static boolean nearShip(ServerPlayer p) {
        SableCompanion s = SableCompanion.INSTANCE;
        if (s.getContaining(p) != null) return true;
        var it = s.getAllIntersecting(p.level(), new BoundingBox3d(p.getBoundingBox().inflate(3.0, 4.0, 3.0)));
        return it.iterator().hasNext();
    }

    static double distSq(Level level, Vec3 from, Vec3 to) {
        return SableCompanion.INSTANCE.distanceSquaredWithSubLevels(level, from, to);
    }

    static boolean onShip(Level level, BlockPos pos) {
        return SableCompanion.INSTANCE.getContaining(level, pos) != null;
    }
}
