package com.oppencraft.anticheat.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;

import com.oppencraft.anticheat.admin.AdminService;

/** Vanished staff already "left the game": don't announce it twice when they really log out. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class LeaveMessageMixin {
    @Shadow public ServerPlayer player;

    @Redirect(method = "removePlayerFromWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void oac$leaveMessage(PlayerList list, Component msg, boolean overlay) {
        if (AdminService.VANISHED.contains(this.player.getUUID())) {
            for (ServerPlayer p : list.getPlayers()) if (AdminService.isAdmin(p)) p.sendSystemMessage(msg);
            return;
        }
        list.broadcastSystemMessage(msg, overlay);
    }
}
