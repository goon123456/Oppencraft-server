package com.oppencraft.anticheat.mixin;

import java.net.SocketAddress;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;

import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.admin.JoinGuard;

/** Bot-raid protection runs after the vanilla ban/whitelist checks pass. */
@Mixin(PlayerList.class)
public abstract class PlayerListLoginMixin {
    @Shadow @Final private MinecraftServer server;

    @Inject(method = "canPlayerLogin", at = @At("RETURN"), cancellable = true)
    private void oac$joinGuard(SocketAddress addr, GameProfile profile, CallbackInfoReturnable<Component> cir) {
        if (cir.getReturnValue() != null) return;
        try {
            Component why = JoinGuard.check(server, addr, profile);
            if (why != null) cir.setReturnValue(why);
        } catch (Throwable t) { AntiCheat.oops(t); }
    }
}
