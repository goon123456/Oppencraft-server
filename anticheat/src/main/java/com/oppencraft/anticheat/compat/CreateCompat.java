package com.oppencraft.anticheat.compat;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

import com.oppencraft.anticheat.ACConfig;

final class CreateCompat {
    private CreateCompat() {}

    static void registerLootGuard() {
        // Ruin loot containers can never be picked up by a contraption (stops stealing the whole chest).
        BlockMovementChecks.registerMovementAllowedCheck((state, level, pos) -> {
            if (!ACConfig.PROTECT_LOOT.get()) return BlockMovementChecks.CheckResult.PASS;
            return ModCompat.isLootContainer(level.getBlockEntity(pos))
                    ? BlockMovementChecks.CheckResult.FAIL : BlockMovementChecks.CheckResult.PASS;
        });
    }

    static boolean nearContraption(ServerPlayer p) {
        if (p.getVehicle() instanceof AbstractContraptionEntity) return true;
        AABB box = p.getBoundingBox().inflate(2.5, 3.0, 2.5);
        return !p.level().getEntitiesOfClass(AbstractContraptionEntity.class, box.inflate(16),
                e -> e.getBoundingBox().inflate(1.5).intersects(box)).isEmpty();
    }
}
