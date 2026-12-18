package com.oppencraft.atmosphere;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class AshCommand {
    private AshCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ashstorm").requires(s -> s.hasPermission(2))
                .then(Commands.literal("start")
                        .executes(c -> start(c, 0))
                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 100000))
                                .executes(c -> start(c, IntegerArgumentType.getInteger(c, "minutes") * 60))))
                .then(Commands.literal("stop").executes(c -> {
                    AshStorm.stop(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Ash storm stopped. Back to snow."), true);
                    return 1;
                }))
                .then(Commands.literal("status").executes(AshCommand::status)));
    }

    private static int start(CommandContext<CommandSourceStack> c, int seconds) {
        AshStorm.start(c.getSource().getServer(), seconds);
        int m = Math.max(1, AshStorm.get(c.getSource().getServer()).secondsLeft / 60);
        c.getSource().sendSuccess(() -> Component.literal("Ash storm started, for about " + m + " minutes."), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        AshStorm s = AshStorm.get(c.getSource().getServer());
        int m = Math.max(0, s.secondsLeft) / 60;
        String msg = !AtmoConfig.ASH_STORMS.get() && !s.active ? "Ash storms are switched off in the settings."
                : s.active ? "Ash storm now. It ends in about " + m + " minutes."
                : "Snow now. Next ash storm in about " + m + " minutes.";
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }
}
