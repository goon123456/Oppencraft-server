package com.oppencraft.anticheat.admin;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import com.google.gson.JsonObject;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.AntiCheat;

public final class AdminEvents {
    private AdminEvents() {}

    public static void register(IEventBus bus) {
        bus.addListener(ServerStartedEvent.class, e -> AdminService.onServerStart(e.getServer()));
        bus.addListener(ServerStoppingEvent.class, e -> AdminService.onServerStop());
        bus.addListener(ServerTickEvent.Post.class, e -> {
            try { AdminService.tick(e.getServer()); } catch (Throwable t) { AntiCheat.oops(t); }
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) AdminService.onLogin(p);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) AdminService.onLogout(p);
        });
        bus.addListener(PlayerSetSpawnEvent.class, e -> {
            if (ACConfig.BASE_FINDER.get()) try { BaseTracker.onSetSpawn(e); } catch (Throwable t) { AntiCheat.oops(t); }
        });
        bus.addListener(EventPriority.LOWEST, BlockEvent.EntityPlaceEvent.class, e -> {
            if (ACConfig.BASE_FINDER.get()) try { BaseTracker.onPlace(e); } catch (Throwable t) { AntiCheat.oops(t); }
        });
        bus.addListener(ServerChatEvent.class, e -> {
            if (AdminService.isMuted(e.getPlayer())) {
                e.setCanceled(true);
                e.getPlayer().displayClientMessage(Component.literal("You are muted.").withStyle(ChatFormatting.RED), true);
            }
        });
        bus.addListener(LivingIncomingDamageEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && AdminService.GOD.contains(p.getUUID())) e.setCanceled(true);
        });
        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(
                Commands.literal("admin").requires(s -> s.getPlayer() != null && AdminService.isAdmin(s.getPlayer())).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    JsonObject o = new JsonObject();
                    o.addProperty("t", "open");
                    GuardNet.send(p, o);
                    AdminService.sendPanel(p);
                    return 1;
                })));
    }
}
