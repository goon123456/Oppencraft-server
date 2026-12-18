package com.oppencraft.anticheat.compat;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

import com.oppencraft.anticheat.ACConfig;

final class CreateCompat {
    private CreateCompat() {}

    static void registerLootGuard() {
        // Ruin loot containers can never be picked up by a contraption (stops stealing the whole chest).
        BlockMovementChecks.registerMovementAllowedCheck((state, level, pos) -> {
            if (level instanceof net.minecraft.world.level.Level l && com.oppencraft.anticheat.admin.Areas.at(l, pos) != null
                    && !com.oppencraft.anticheat.admin.Areas.ALLOW.get()) return BlockMovementChecks.CheckResult.FAIL;
            if (!ACConfig.PROTECT_LOOT.get()) return BlockMovementChecks.CheckResult.PASS;
            return ModCompat.isLootContainer(level.getBlockEntity(pos))
                    ? BlockMovementChecks.CheckResult.FAIL : BlockMovementChecks.CheckResult.PASS;
        });
    }

    /** Any contraption within range of the player (cheap: entity lookup only). */
    static boolean anyNear(ServerPlayer p, double range) {
        return !p.level().getEntitiesOfClass(AbstractContraptionEntity.class, p.getBoundingBox().inflate(range + 48),
                e -> e.getBoundingBox().inflate(range).intersects(p.getBoundingBox())).isEmpty();
    }

    /**
     * Is the player really standing on (or pressed against) a contraption block? Each sample point around the feet
     * is turned into the contraption's own coordinates and tested against the block there.
     */
    static Support support(ServerPlayer p) {
        AABB box = p.getBoundingBox();
        for (AbstractContraptionEntity e : p.level().getEntitiesOfClass(AbstractContraptionEntity.class, box.inflate(48),
                c -> c.getBoundingBox().inflate(2).intersects(box))) {
            if (p.getVehicle() == e) return new Support(true, true, Vec3.ZERO, e.getContraptionName().getString());
            var contraption = e.getContraption();
            if (contraption == null) continue;
            var blocks = contraption.getBlocks();
            boolean under = false, side = false;
            Vec3 hitPoint = null;
            for (Vec3 pt : ModCompat.underPoints(box)) {
                if (solidAt(e, blocks, pt)) { under = true; hitPoint = pt; break; }
            }
            if (!under) for (Vec3 pt : ModCompat.sidePoints(box)) {
                if (solidAt(e, blocks, pt)) { side = true; hitPoint = pt; break; }
            }
            if (under || side) {
                Vec3 local = e.toLocalVector(hitPoint, 1f);
                Vec3 move = e.toGlobalVector(local, 1f).subtract(e.toGlobalVector(local, 0f));
                return new Support(under, side, move, e.getContraptionName().getString());
            }
        }
        return null;
    }

    private static boolean solidAt(AbstractContraptionEntity e, java.util.Map<BlockPos, StructureTemplate.StructureBlockInfo> blocks, Vec3 world) {
        Vec3 local = e.toLocalVector(world, 1f);
        BlockPos pos = BlockPos.containing(local);
        var info = blocks.get(pos);
        if (info == null) return false;
        return ModCompat.pointInShape(info.state().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO),
                local.x - pos.getX(), local.y - pos.getY(), local.z - pos.getZ());
    }

    static boolean nearContraption(ServerPlayer p) {
        if (p.getVehicle() instanceof AbstractContraptionEntity) return true;
        AABB box = p.getBoundingBox().inflate(2.5, 3.0, 2.5);
        return !p.level().getEntitiesOfClass(AbstractContraptionEntity.class, box.inflate(16),
                e -> e.getBoundingBox().inflate(1.5).intersects(box)).isEmpty();
    }
}
