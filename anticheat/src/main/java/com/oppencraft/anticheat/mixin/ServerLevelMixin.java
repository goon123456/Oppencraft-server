package com.oppencraft.anticheat.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.xray.AntiXray;

/** When a block opens up, show players the ores next to it. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "sendBlockUpdated", at = @At("TAIL"))
    private void oac$changed(BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
        try { AntiXray.onBlockChanged((ServerLevel) (Object) this, pos, newState); } catch (Throwable t) { AntiCheat.oops(t); }
    }
}
