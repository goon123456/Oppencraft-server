package com.oppencraft.anticheat.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.Alerts;
import com.oppencraft.anticheat.admin.AdminService;

/**
 * Packet-flood guard: a client that sends far more packets per second than any real game (crash and lag
 * clients, "packet spam" exploits) is cut off before the server has to handle them.
 */
@Mixin(Connection.class)
public abstract class ConnectionFloodMixin {
    @Unique private long oac$window;
    @Unique private int oac$count;
    @Unique private boolean oac$cut;

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void oac$flood(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        if (oac$cut) { ci.cancel(); return; }
        long now = System.nanoTime();
        if (now - oac$window > 1_000_000_000L) { oac$window = now; oac$count = 0; }
        if (++oac$count <= ACConfig.PACKETS_PER_SECOND.get()) return;
        oac$cut = true;
        ci.cancel();
        Connection self = (Connection) (Object) this;
        String who = String.valueOf(self.getRemoteAddress());
        ServerPlayer p = self.getPacketListener() instanceof ServerGamePacketListenerImpl g ? g.player : null;
        try {
            if (p != null) {
                String name = p.getGameProfile().getName();
                String last = packet.getClass().getSimpleName();
                p.server.execute(() -> {
                    AdminService.staffNote(name + " was cut off for packet flooding (over " + ACConfig.PACKETS_PER_SECOND.get()
                            + " packets/second, " + last + "). Probably a crash or lag client.");
                    Alerts.discord("🌊 Packet flood: " + name, "Disconnected for sending over " + ACConfig.PACKETS_PER_SECOND.get()
                            + " packets per second (" + last + "). This is a crash/lag client.", 0xC0392B);
                });
            }
            AntiCheat.LOG.warn("[Anticheat] Packet flood from {} ({}), disconnecting", p != null ? p.getGameProfile().getName() : "?", who);
        } catch (Throwable t) { AntiCheat.oops(t); }
        self.disconnect(Component.literal("Kicked by the anticheat (too many packets)."));
    }
}
