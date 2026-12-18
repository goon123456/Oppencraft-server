package com.oppencraft.anticheat.admin;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;

/**
 * Bot-raid protection, checked before a player is let in:
 * - too many accounts online from one IP address
 * - one IP trying to log in over and over
 * - lockdown: only players who have joined before may join (automatic when lots of brand-new accounts
 *   arrive within a minute, or switched on by staff with /lockdown or the panel)
 */
public final class JoinGuard {
    private static final ArrayDeque<Long> NEW_JOINS = new ArrayDeque<>();
    private static final Map<String, ArrayDeque<Long>> TRIES = new HashMap<>();
    private static int refusedDuringLockdown;
    private JoinGuard() {}

    public static boolean lockdown() {
        long u = AdminStore.data.lockdownUntil;
        if (u != 0 && u != Long.MAX_VALUE && u < System.currentTimeMillis()) {
            AdminStore.data.lockdownUntil = 0;
            AdminStore.markDirty();
            AdminService.staffNote("Lockdown ended (" + refusedDuringLockdown + " new accounts were turned away).");
            Alerts.discord("🔓 Lockdown ended", refusedDuringLockdown + " new accounts were turned away.", 0x27AE60);
            refusedDuringLockdown = 0;
            return false;
        }
        return u != 0;
    }

    public static void setLockdown(String by, long minutes) {
        AdminStore.data.lockdownUntil = minutes < 0 ? 0 : minutes == 0 ? Long.MAX_VALUE : System.currentTimeMillis() + minutes * 60_000;
        AdminStore.markDirty();
        String what = minutes < 0 ? "turned lockdown OFF" : "turned lockdown ON" + (minutes == 0 ? " (until turned off)" : " for " + minutes + " min")
                + ": only players who joined before can join";
        AdminService.staffNote(by + " " + what);
        Alerts.discord(minutes < 0 ? "🔓 Lockdown off" : "🔒 Lockdown on", by + " " + what, minutes < 0 ? 0x27AE60 : 0xE67E22);
        if (minutes < 0) refusedDuringLockdown = 0;
    }

    /** From PlayerList.canPlayerLogin. @return a reason to refuse, or null to let them in. */
    public static Component check(MinecraftServer server, SocketAddress addr, GameProfile profile) {
        if (server.getPlayerList().isOp(profile)) return null;
        String ip = addr instanceof InetSocketAddress i && i.getAddress() != null ? i.getAddress().getHostAddress() : String.valueOf(addr);
        long now = System.currentTimeMillis();

        ArrayDeque<Long> t = TRIES.computeIfAbsent(ip, k -> new ArrayDeque<>());
        t.addLast(now);
        while (!t.isEmpty() && now - t.peekFirst() > 60_000) t.pollFirst();
        if (TRIES.size() > 5000) TRIES.entrySet().removeIf(e -> e.getValue().isEmpty() || now - e.getValue().peekLast() > 60_000);
        if (t.size() > ACConfig.JOIN_TRIES_PER_IP.get()) return Component.literal("Too many join attempts. Wait a minute and try again.");

        int max = ACConfig.MAX_ACCOUNTS_PER_IP.get();
        if (max > 0) {
            int same = 0;
            for (ServerPlayer p : server.getPlayerList().getPlayers())
                if (ip.equals(p.getIpAddress()) && !server.getPlayerList().isOp(p.getGameProfile()) && !p.getUUID().equals(profile.getId())) same++;
            if (same >= max) return Component.literal("Too many players from your internet connection are already online (" + max + " max).");
        }

        boolean known = profile.getId() != null && AdminStore.data.players.containsKey(profile.getId().toString());
        if (known) return null;
        if (lockdown()) {
            refusedDuringLockdown++;
            return Component.literal("The server is in lockdown (bot attack) and only lets in players who joined before.\nPlease try again in a little while.")
                    .withStyle(ChatFormatting.GOLD);
        }
        int limit = ACConfig.NEW_JOINS_PER_MINUTE.get();
        if (limit > 0) {
            NEW_JOINS.addLast(now);
            while (!NEW_JOINS.isEmpty() && now - NEW_JOINS.peekFirst() > 60_000) NEW_JOINS.pollFirst();
            if (NEW_JOINS.size() > limit) {
                NEW_JOINS.clear();
                setLockdown("The anticheat (bot raid: over " + limit + " new players in a minute)", ACConfig.AUTO_LOCKDOWN_MINUTES.get());
                refusedDuringLockdown = 1;
                return Component.literal("The server is in lockdown (bot attack). Please try again in a little while.");
            }
        }
        return null;
    }

    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("lockdown")
                .requires(s -> s.getPlayer() == null ? s.hasPermission(4) : AdminService.isAdmin(s.getPlayer()))
                .then(Commands.literal("off").executes(c -> { setLockdown(c.getSource().getTextName(), -1); return 1; }))
                .then(Commands.literal("on").executes(c -> { setLockdown(c.getSource().getTextName(), 0); return 1; })
                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 10080))
                                .executes(c -> { setLockdown(c.getSource().getTextName(), IntegerArgumentType.getInteger(c, "minutes")); return 1; })))
                .executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal("Lockdown is " + (lockdown() ? "ON" : "off")
                            + ". Use /lockdown on [minutes] or /lockdown off."), false);
                    return 1;
                }));
    }
}
