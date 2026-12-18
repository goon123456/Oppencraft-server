package com.oppencraft.anticheat.compat;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;

import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.Pose3dc;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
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

    static boolean anyNear(ServerPlayer p, double range) {
        return SableCompanion.INSTANCE.getAllIntersecting(p.level(), new BoundingBox3d(p.getBoundingBox().inflate(range))).iterator().hasNext();
    }

    /** Ship blocks live in a storage area of the same world; turn each sample point into ship coordinates and look. */
    static Support support(ServerPlayer p) {
        Level level = p.level();
        var box = p.getBoundingBox();
        for (SubLevelAccess sub : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(box.inflate(2.0)))) {
            Pose3dc pose = sub.logicalPose();
            boolean under = false, side = false;
            Vec3 hit = null;
            for (Vec3 pt : ModCompat.underPoints(box)) if (solidAt(level, pose, pt)) { under = true; hit = pt; break; }
            if (!under) for (Vec3 pt : ModCompat.sidePoints(box)) if (solidAt(level, pose, pt)) { side = true; hit = pt; break; }
            if (under || side) {
                Vec3 local = pose.transformPositionInverse(hit);
                Vec3 move = pose.transformPosition(local).subtract(sub.lastPose().transformPosition(local));
                return new Support(under, side, move, "ship " + sub.getName());
            }
        }
        // Sable itself says the player is being carried by a ship
        if (SableCompanion.INSTANCE.getTrackingOrVehicleSubLevel(p) != null) {
            SubLevelAccess sub = SableCompanion.INSTANCE.getTrackingOrVehicleSubLevel(p);
            Vec3 local = sub.logicalPose().transformPositionInverse(p.position());
            Vec3 move = sub.logicalPose().transformPosition(local).subtract(sub.lastPose().transformPosition(local));
            return new Support(true, false, move, "ship " + sub.getName());
        }
        return null;
    }

    private static boolean solidAt(Level level, Pose3dc pose, Vec3 world) {
        Vec3 local = pose.transformPositionInverse(world);
        BlockPos pos = BlockPos.containing(local);
        if (!level.isLoaded(pos)) return false;
        BlockState s = level.getBlockState(pos);
        if (s.isAir()) return false;
        return ModCompat.pointInShape(s.getCollisionShape(level, pos), local.x - pos.getX(), local.y - pos.getY(), local.z - pos.getZ());
    }

    static double distSq(Level level, Vec3 from, Vec3 to) {
        return SableCompanion.INSTANCE.distanceSquaredWithSubLevels(level, from, to);
    }

    static boolean onShip(Level level, BlockPos pos) {
        return SableCompanion.INSTANCE.getContaining(level, pos) != null;
    }
}
