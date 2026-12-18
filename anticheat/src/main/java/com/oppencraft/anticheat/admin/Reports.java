package com.oppencraft.anticheat.admin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;
import com.oppencraft.anticheat.admin.AdminStore.Report;

/** /report: any player can report another. Staff see it in chat, in the panel's Reports page and in Discord. */
public final class Reports {
    private static final Map<UUID, Long> LAST = new HashMap<>();
    private Reports() {}

    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("report")
                .requires(s -> s.getPlayer() != null && ACConfig.REPORTS.get())
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("reason", StringArgumentType.greedyString())
                                .executes(c -> report(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "player"),
                                        StringArgumentType.getString(c, "reason"))))
                        .executes(c -> {
                            c.getSource().sendFailure(Component.literal("Say why: /report <player> <reason>"));
                            return 0;
                        })));
    }

    static int report(ServerPlayer by, ServerPlayer target, String reason) {
        long now = System.currentTimeMillis();
        Long last = LAST.get(by.getUUID());
        if (last != null && now - last < ACConfig.REPORT_COOLDOWN.get() * 1000L && !AdminService.isAdmin(by)) {
            by.sendSystemMessage(Component.literal("Please wait " + ((ACConfig.REPORT_COOLDOWN.get() * 1000L - (now - last)) / 1000 + 1)
                    + "s before reporting again.").withStyle(ChatFormatting.RED));
            return 0;
        }
        if (target == by) { by.sendSystemMessage(Component.literal("You can't report yourself.").withStyle(ChatFormatting.RED)); return 0; }
        LAST.put(by.getUUID(), now);
        if (reason.length() > 200) reason = reason.substring(0, 200);
        Report r = new Report();
        r.id = Long.toString(now, 36);
        r.by = by.getGameProfile().getName(); r.byUuid = by.getStringUUID();
        r.target = target.getGameProfile().getName(); r.targetUuid = target.getStringUUID();
        r.reason = reason; r.time = now;
        r.dim = target.level().dimension().location().toString();
        r.x = target.getBlockX(); r.y = target.getBlockY(); r.z = target.getBlockZ();
        AdminStore.data.reports.add(0, r);
        while (AdminStore.data.reports.size() > 300) AdminStore.data.reports.remove(AdminStore.data.reports.size() - 1);
        AdminStore.markDirty();
        by.sendSystemMessage(Component.literal("Thanks, your report about " + r.target + " was sent to staff.").withStyle(ChatFormatting.GREEN));

        Component msg = Component.literal("[Report] ").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(r.by + " reported " + r.target + ": ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(reason).withStyle(ChatFormatting.GRAY))
                .withStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp " + r.target))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(
                                r.target + " was at " + r.x + " " + r.y + " " + r.z + "\nClick to teleport"))));
        int online = 0;
        for (ServerPlayer p : by.server.getPlayerList().getPlayers()) if (AdminService.isAdmin(p)) { p.sendSystemMessage(msg); online++; }
        Alerts.discord("📢 Report: " + r.target, r.by + " reported **" + r.target + "**: " + reason
                + "\nAt " + r.x + " " + r.y + " " + r.z + " (" + r.dim + ")" + (online == 0 ? "\nNo staff online in game." : ""), 0x9B59B6);
        return 1;
    }

    static JsonArray json() {
        JsonArray a = new JsonArray();
        int closed = 0;
        for (Report r : AdminStore.data.reports) {
            if (r.handled != 0 && ++closed > 30) continue;
            JsonObject j = new JsonObject();
            j.addProperty("id", r.id); j.addProperty("by", r.by); j.addProperty("target", r.target); j.addProperty("targetUuid", r.targetUuid);
            j.addProperty("reason", r.reason); j.addProperty("time", r.time); j.addProperty("dim", r.dim);
            j.addProperty("x", r.x); j.addProperty("y", r.y); j.addProperty("z", r.z);
            j.addProperty("open", r.handled == 0); j.addProperty("handledBy", r.handledBy);
            a.add(j);
        }
        return a;
    }

    static int openCount() {
        int n = 0;
        for (Report r : AdminStore.data.reports) if (r.handled == 0) n++;
        return n;
    }

    static void close(ServerPlayer admin, String id) {
        for (Report r : AdminStore.data.reports) {
            if (!r.id.equals(id)) continue;
            if (r.handled == 0) { r.handled = System.currentTimeMillis(); r.handledBy = admin.getGameProfile().getName(); }
            else { r.handled = 0; r.handledBy = ""; }
            AdminStore.markDirty();
            AdminService.staffNote(admin.getGameProfile().getName() + (r.handled != 0 ? " closed" : " reopened") + " the report on " + r.target);
        }
    }
}
