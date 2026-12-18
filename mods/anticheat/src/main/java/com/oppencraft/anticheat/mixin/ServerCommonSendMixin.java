package com.oppencraft.anticheat.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.PacketFilter;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonSendMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("HEAD"), cancellable = true)
    private void oac$send(Packet<?> packet, @Nullable PacketSendListener listener, CallbackInfo ci) {
        if (!((Object) this instanceof ServerGamePacketListenerImpl game)) return;
        try {
            if (PacketFilter.onSend(game.player, packet)) ci.cancel();
        } catch (Throwable t) {
            AntiCheat.oops(t);
        }
    }
}
