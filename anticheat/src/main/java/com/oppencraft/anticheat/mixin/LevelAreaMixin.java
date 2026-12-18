package com.oppencraft.anticheat.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.admin.Areas;

/** The last line of defence for protected areas: any block change from anything at all. */
@Mixin(Level.class)
public abstract class LevelAreaMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void oac$setBlock(BlockPos pos, BlockState state, int flags, int recursion, CallbackInfoReturnable<Boolean> cir) {
        if (!Areas.any()) return;
        try {
            if (Areas.refuseChange((Level) (Object) this, pos, state)) cir.setReturnValue(false);
        } catch (Throwable t) { AntiCheat.oops(t); }
    }

    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
            at = @At("HEAD"), cancellable = true)
    private void oac$destroy(BlockPos pos, boolean drop, Entity by, int recursion, CallbackInfoReturnable<Boolean> cir) {
        if (!Areas.any()) return;
        try {
            if (Areas.refuseChange((Level) (Object) this, pos, null)) cir.setReturnValue(false);
        } catch (Throwable t) { AntiCheat.oops(t); }
    }
}
