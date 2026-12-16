package com.oppencraft.anticheat;

import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /anticheat (or /ac)
 *   alerts               turn your in-game warnings on/off
 *   info <player>        show a player's violation points
 *   reset <player>       clear a player's points
 *   exempt <player> <minutes>   skip all checks for a player for a while (0 = stop)
 *   testlink             send a test warning to Discord / the alert file
 */
public final class ACCommand {
    private ACCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        var root = d.register(build("anticheat"));
        d.register(Commands.literal("ac").requires(s -> s.hasPermission(ACConfig.ALERT_PERMISSION.get())).redirect(root));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .requires(s -> s.hasPermission(ACConfig.ALERT_PERMISSION.get()))
                .then(Commands.literal("alerts").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    boolean on = Alerts.toggle(p.getUUID());
                    c.getSource().sendSuccess(() -> Component.literal("Anticheat warnings " + (on ? "ON" : "OFF"))
                            .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED), false);
                    return 1;
                }))
                .then(Commands.literal("info").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer t = EntityArgument.getPlayer(c, "player");
                    PlayerData data = PlayerData.of(t);
                    var msg = Component.literal("Anticheat: " + t.getGameProfile().getName() + " (ping " + t.connection.latency() + " ms)")
                            .withStyle(ChatFormatting.GOLD);
                    boolean any = false;
                    for (Map.Entry<String, Double> e : data.vl.entrySet()) {
                        if (e.getValue() < 0.05) continue;
                        any = true;
                        msg.append(Component.literal("\n  " + e.getKey() + ": " + String.format("%.1f", e.getValue()))
                                .withStyle(e.getValue() >= ACConfig.ALERT_VL.get() ? ChatFormatting.RED : ChatFormatting.GRAY));
                    }
                    if (!any) msg.append(Component.literal("\n  no violations").withStyle(ChatFormatting.GREEN));
                    if (data.exempt()) msg.append(Component.literal("\n  currently exempt").withStyle(ChatFormatting.AQUA));
                    c.getSource().sendSuccess(() -> msg, false);
                    return 1;
                })))
                .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer t = EntityArgument.getPlayer(c, "player");
                    PlayerData.of(t).vl.clear();
                    PlayerData.of(t).lastAlert.clear();
                    c.getSource().sendSuccess(() -> Component.literal("Cleared " + t.getGameProfile().getName() + "'s points."), true);
                    return 1;
                })))
                .then(Commands.literal("exempt").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("minutes", IntegerArgumentType.integer(0, 1440)).executes(c -> {
                            ServerPlayer t = EntityArgument.getPlayer(c, "player");
                            int min = IntegerArgumentType.getInteger(c, "minutes");
                            PlayerData.of(t).exemptUntilMs = min == 0 ? 0 : System.currentTimeMillis() + min * 60_000L;
                            c.getSource().sendSuccess(() -> Component.literal(min == 0
                                    ? t.getGameProfile().getName() + " is checked again."
                                    : t.getGameProfile().getName() + " is not checked for " + min + " minutes."), true);
                            return 1;
                        }))))
                .then(Commands.literal("testlink").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Alerts.notice(p, "Test", "This is a test warning. If you can read this in Discord, the link works.");
                    c.getSource().sendSuccess(() -> Component.literal("Test warning sent ("
                            + ACConfig.WEBHOOK_URLS.get().size() + " webhook link(s))."), false);
                    return 1;
                }));
    }
}
