package com.oppencraft.anticheat.admin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

import com.oppencraft.anticheat.AntiCheat;

/** /sc <message> talks to staff only. /sc on its own switches normal chat to staff chat and back. */
public final class StaffChat {
    private static final Set<UUID> TOGGLED = new HashSet<>();
    private StaffChat() {}

    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("sc")
                .requires(s -> s.getPlayer() != null && AdminService.isAdmin(s.getPlayer()))
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(c -> {
                    send(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "message"));
                    return 1;
                }))
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    boolean on = TOGGLED.add(p.getUUID());
                    if (!on) TOGGLED.remove(p.getUUID());
                    p.sendSystemMessage(Component.literal(on ? "Staff chat ON: your chat now goes to staff only. /sc again to switch back."
                            : "Staff chat OFF: your chat goes to everyone again.").withStyle(ChatFormatting.AQUA));
                    return 1;
                }));
    }

    /** Runs before other chat handling. */
    public static void onChat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        if (!TOGGLED.contains(p.getUUID())) return;
        if (!AdminService.isAdmin(p)) { TOGGLED.remove(p.getUUID()); return; }
        e.setCanceled(true);
        send(p, e.getRawText());
    }

    public static void send(ServerPlayer from, String msg) {
        Component c = Component.literal("[Staff] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(from.getGameProfile().getName() + ": ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(msg).withStyle(ChatFormatting.AQUA));
        for (ServerPlayer p : from.server.getPlayerList().getPlayers()) if (AdminService.isAdmin(p)) p.sendSystemMessage(c);
        AntiCheat.LOG.info("[Staff chat] {}: {}", from.getGameProfile().getName(), msg);
    }

    public static boolean isOn(ServerPlayer p) { return TOGGLED.contains(p.getUUID()); }

    public static void forget(ServerPlayer p) { TOGGLED.remove(p.getUUID()); }
}
