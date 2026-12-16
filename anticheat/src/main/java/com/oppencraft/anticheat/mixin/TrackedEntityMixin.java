package com.oppencraft.anticheat.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import com.oppencraft.anticheat.admin.AdminService;

/** Vanished staff are not sent to normal players at all (not just invisible). */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public abstract class TrackedEntityMixin {
    @Shadow @Final Entity entity;

    @Shadow public abstract void removePlayer(ServerPlayer player);

    @Inject(method = "updatePlayer", at = @At("HEAD"), cancellable = true)
    private void oac$vanish(ServerPlayer viewer, CallbackInfo ci) {
        if (this.entity instanceof ServerPlayer staff && staff != viewer && AdminService.VANISHED.contains(staff.getUUID())
                && !AdminService.isAdmin(viewer)) {
            this.removePlayer(viewer);
            ci.cancel();
        }
    }
}
