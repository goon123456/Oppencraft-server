package com.oppencraft.radiation;

import com.mojang.brigadier.arguments.DoubleArgumentType;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class RadiationCommand {
    private RadiationCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("radiation")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("check")
                        .executes(ctx -> check(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> check(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("clear")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> set(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), 0))))
                .then(Commands.literal("set")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("rads", DoubleArgumentType.doubleArg(0))
                                        .executes(ctx -> set(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                DoubleArgumentType.getDouble(ctx, "rads")))))));
    }

    private static int check(net.minecraft.commands.CommandSourceStack src, ServerPlayer p) {
        double ambient = RadiationHandler.ambient(p.level(), p.blockPosition());
        src.sendSuccess(() -> Component.literal(p.getGameProfile().getName() + ": ")
                .append(RadiationHandler.reading(p, ambient)), false);
        return 1;
    }

    private static int set(net.minecraft.commands.CommandSourceStack src, ServerPlayer p, double rads) {
        RadiationHandler.setDose(p, rads);
        src.sendSuccess(() -> Component.literal("Set " + p.getGameProfile().getName() + "'s radiation dose to "
                + String.format("%.0f", rads)), true);
        return 1;
    }
}
