package com.oppencraft.cold;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class ColdCommand {
    private ColdCommand() {}

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("cold")
                .executes(c -> show(c, c.getSource().getPlayerOrException()))
                .then(Commands.literal("check").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> show(c, EntityArgument.getPlayer(c, "player")))))
                .then(Commands.literal("set").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("celsius", FloatArgumentType.floatArg(ColdHandler.MIN, ColdHandler.NORMAL))
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            ColdHandler.setBody(p, FloatArgumentType.getFloat(c, "celsius"));
                                            return show(c, p);
                                        }))))
                .then(Commands.literal("wet").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0, 1))
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            ColdHandler.setWet(p, FloatArgumentType.getFloat(c, "amount"));
                                            return show(c, p);
                                        }))))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> {
                                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                    ColdHandler.reset(p, false);
                                    return show(c, p);
                                }))));
    }

    private static String t(double c) {
        return String.format("%.0f%s", ColdConfig.toDisplay(c), ColdConfig.unit());
    }

    private static String plus(double c) {
        double v = ColdConfig.FAHRENHEIT.get() ? c * 9.0 / 5.0 : c;
        return String.format("%+.0f°", v);
    }

    private static int show(CommandContext<CommandSourceStack> c, ServerPlayer p) throws CommandSyntaxException {
        ColdHandler.Reading r = ColdHandler.read(p);
        float body = ColdHandler.body(p);
        double change = ColdHandler.change(r, body);
        String[] stage = {"Normal", "Cold", "Hypothermia", "Freezing to death"};
        ChatFormatting[] col = {ChatFormatting.GREEN, ChatFormatting.AQUA, ChatFormatting.GOLD, ChatFormatting.RED};
        int st = ColdHandler.stageFor(body);
        MutableComponent m = Component.literal("❄ " + p.getGameProfile().getName() + ": body ")
                .withStyle(ChatFormatting.WHITE)
                .append(Component.literal(String.format("%.1f%s", ColdConfig.toDisplay(body), ColdConfig.unit()) + " (" + stage[st] + ")")
                        .withStyle(col[st]));
        m.append(Component.literal("\n Air " + t(r.air()) + ", " + r.shelter().text).withStyle(ChatFormatting.GRAY));
        if (r.heat() > 0.5) m.append(Component.literal("\n Fire/heat nearby " + plus(r.heat())).withStyle(ChatFormatting.GOLD));
        m.append(Component.literal("\n Clothes " + plus(r.clothes())).withStyle(r.clothes() < 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
        if (r.extra() > 0) m.append(Component.literal("\n " + r.extraText() + " " + plus(r.extra())).withStyle(ChatFormatting.GOLD));
        if (r.wetChill() > 0.1) m.append(Component.literal("\n Wet " + plus(-r.wetChill()) + " (clothes barely work)").withStyle(ChatFormatting.AQUA));
        if (r.inWater()) m.append(Component.literal("\n IN ICY WATER!").withStyle(ChatFormatting.RED));
        m.append(Component.literal("\n Feels like " + t(r.feels()) + " → ").withStyle(ChatFormatting.WHITE));
        m.append(change < -0.0001 ? Component.literal("cooling down").withStyle(ChatFormatting.AQUA)
                : change > 0.0001 ? Component.literal("warming up").withStyle(ChatFormatting.GOLD)
                : Component.literal("steady").withStyle(ChatFormatting.GREEN));
        if (ColdHandler.grace(p) > 0) m.append(Component.literal("\n Spawn grace: " + ColdHandler.grace(p) + "s").withStyle(ChatFormatting.DARK_GRAY));
        c.getSource().sendSuccess(() -> m, false);
        return 1;
    }
}
