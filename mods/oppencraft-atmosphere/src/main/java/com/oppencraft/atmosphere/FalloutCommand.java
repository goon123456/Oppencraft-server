package com.oppencraft.atmosphere;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class FalloutCommand {
    private FalloutCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("fallout").requires(s -> s.hasPermission(2))
                .then(Commands.literal("start")
                        .executes(c -> warn(c, 0))
                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 100000))
                                .executes(c -> warn(c, IntegerArgumentType.getInteger(c, "minutes") * 60))))
                .then(Commands.literal("now")
                        .executes(c -> now(c, 0))
                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 100000))
                                .executes(c -> now(c, IntegerArgumentType.getInteger(c, "minutes") * 60))))
                .then(Commands.literal("stop").executes(c -> {
                    FalloutStorm.stop(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Fallout storm stopped."), true);
                    return 1;
                }))
                .then(Commands.literal("status").executes(FalloutCommand::status))
                .then(Commands.literal("sirens").executes(c -> {
                    var list = Sirens.get(c.getSource().getServer()).positions;
                    StringBuilder sb = new StringBuilder("Known siren towers: " + list.size());
                    for (long l : list) {
                        var p = net.minecraft.core.BlockPos.of(l);
                        sb.append("\n  ").append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ());
                    }
                    c.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
                    return 1;
                }))
                .then(Commands.literal("sirentest").executes(c -> {
                    int n = Sirens.soundAll(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Sounded " + n + " siren(s)."), true);
                    return 1;
                })));
    }

    private static int warn(CommandContext<CommandSourceStack> c, int seconds) {
        FalloutStorm.warn(c.getSource().getServer(), seconds);
        c.getSource().sendSuccess(() -> Component.literal("Sirens sounding. The fallout storm starts in "
                + AtmoConfig.FALLOUT_WARNING_SECONDS.get() + " seconds."), true);
        return 1;
    }

    private static int now(CommandContext<CommandSourceStack> c, int seconds) {
        FalloutStorm.start(c.getSource().getServer(), seconds);
        int m = Math.max(1, FalloutStorm.get(c.getSource().getServer()).secondsLeft / 60);
        c.getSource().sendSuccess(() -> Component.literal("Fallout storm started, for about " + m + " minutes."), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        FalloutStorm s = FalloutStorm.get(c.getSource().getServer());
        int m = Math.max(0, s.secondsLeft) / 60;
        String msg = !AtmoConfig.FALLOUT_STORMS.get() && s.phase == FalloutStorm.NONE ? "Fallout storms are switched off in the settings."
                : s.phase == FalloutStorm.ACTIVE ? "Fallout storm now. It ends in about " + m + " minutes."
                : s.phase == FalloutStorm.WARNING ? "Siren is sounding. The fallout storm hits in " + s.secondsLeft + " seconds."
                : "No fallout storm. Next one in about " + m + " minutes.";
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }
}
