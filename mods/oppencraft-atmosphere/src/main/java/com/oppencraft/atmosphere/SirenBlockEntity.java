package com.oppencraft.atmosphere;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class SirenBlockEntity extends BlockEntity {
    public SirenBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.SIREN_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) Sirens.add(sl, worldPosition);
    }
}
