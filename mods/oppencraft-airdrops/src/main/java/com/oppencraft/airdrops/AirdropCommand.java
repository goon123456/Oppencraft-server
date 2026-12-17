package com.oppencraft.airdrops;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.oppencraft.airdrops.entity.CargoPlaneEntity;
import com.oppencraft.airdrops.entity.SupplyCrateEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.ColumnPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** /airdrop ... (ops only) */
public final class AirdropCommand {
    private AirdropCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("airdrop").requires(s -> s.hasPermission(2))
                .then(Commands.literal("random")
                        .executes(c -> random(c, 30))
                        .then(Commands.argument("delaySeconds", IntegerArgumentType.integer(0, 3600)).executes(c -> random(c, IntegerArgumentType.getInteger(c, "delaySeconds")))))
                .then(Commands.literal("here")
                        .executes(c -> at(c, BlockPos.containing(c.getSource().getPosition()), 30))
                        .then(Commands.argument("delaySeconds", IntegerArgumentType.integer(0, 3600))
                                .executes(c -> at(c, BlockPos.containing(c.getSource().getPosition()), IntegerArgumentType.getInteger(c, "delaySeconds")))))
                .then(Commands.literal("at").then(Commands.argument("pos", ColumnPosArgument.columnPos())
                        .executes(c -> at(c, col(c), 30))
                        .then(Commands.argument("delaySeconds", IntegerArgumentType.integer(0, 3600)).executes(c -> at(c, col(c), IntegerArgumentType.getInteger(c, "delaySeconds"))))))
                .then(Commands.literal("list").executes(AirdropCommand::list))
                .then(Commands.literal("bases").executes(AirdropCommand::bases))
                .then(Commands.literal("next").executes(AirdropCommand::next))
                .then(Commands.literal("clear").executes(AirdropCommand::clear))
                .then(Commands.literal("unlock").executes(c -> nearest(c, false)))
                .then(Commands.literal("open").executes(c -> nearest(c, true))));
    }

    private static BlockPos col(CommandContext<CommandSourceStack> c) {
        ColumnPos p = ColumnPosArgument.getColumnPos(c, "pos");
        return new BlockPos(p.x(), 0, p.z());
    }

    private static int random(CommandContext<CommandSourceStack> c, int delay) {
        ServerLevel l = c.getSource().getLevel();
        String err = AirdropManager.get(l).startRandomDrop(l, delay * 20);
        if (err != null) { c.getSource().sendFailure(Component.translatable(err)); return 0; }
        AirdropManager.Flight f = AirdropManager.get(l).flights.get(AirdropManager.get(l).flights.size() - 1);
        c.getSource().sendSuccess(() -> Component.literal("Supply drop on its way to " + (int) f.x + " " + (int) f.z + " (crate drops in " + delay + "s)"), true);
        return 1;
    }

    private static int at(CommandContext<CommandSourceStack> c, BlockPos col, int delay) {
        ServerLevel l = c.getSource().getLevel();
        AirdropManager m = AirdropManager.get(l);
        BlockPos g = new BlockPos(col.getX(), (int) AirdropManager.groundY(l, col), col.getZ());
        m.newFlight(l, g, delay * 20L, false, c.getSource().getTextName());
        c.getSource().sendSuccess(() -> Component.literal("Supply drop on its way to " + g.getX() + " " + g.getZ() + " (crate drops in " + delay + "s)"), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        ServerLevel l = c.getSource().getLevel();
        AirdropManager m = AirdropManager.get(l);
        long now = l.getGameTime();
        List<String> lines = new ArrayList<>();
        for (AirdropManager.Flight f : m.flights)
            lines.add("Plane -> " + (int) f.x + " " + (int) f.z + " (" + f.dim + ")" + (f.dropped ? " dropped" : " drops in " + (f.dropTime - now) / 20 + "s") + (f.flare ? " [flare by " + f.caller + "]" : ""));
        for (ServerLevel lv : l.getServer().getAllLevels())
            for (Entity e : lv.getAllEntities())
                if (e instanceof SupplyCrateEntity s)
                    lines.add("Crate at " + s.blockPosition().toShortString() + " " + new String[]{"falling", "locked", "unlocking " + s.getSecondsLeft() + "s", "open"}[s.getState()]);
        if (lines.isEmpty()) lines.add("No airdrops in progress.");
        for (String s : lines) c.getSource().sendSuccess(() -> Component.literal(s), false);
        return lines.size();
    }

    private static int bases(CommandContext<CommandSourceStack> c) {
        AirdropManager m = AirdropManager.get(c.getSource().getLevel());
        if (m.bases.isEmpty()) c.getSource().sendSuccess(() -> Component.literal("No player bases known yet."), false);
        for (AirdropManager.Base b : m.bases.values()) {
            long days = (System.currentTimeMillis() - b.lastSeenMs()) / 86_400_000L;
            c.getSource().sendSuccess(() -> Component.literal(b.name() + ": " + b.pos().toShortString() + " in " + b.dim() + " (seen " + days + " days ago)"), false);
        }
        return m.bases.size();
    }

    private static int next(CommandContext<CommandSourceStack> c) {
        ServerLevel l = c.getSource().getLevel();
        long t = (AirdropManager.get(l).nextRandomAt - l.getGameTime()) / 20;
        c.getSource().sendSuccess(() -> Component.literal(AirdropConfig.RANDOM_ENABLED.get()
                ? "Next random drop in about " + t / 60 + " min " + t % 60 + " s (needs " + AirdropConfig.RANDOM_MIN_PLAYERS.get() + "+ players online)"
                : "Random drops are turned off in the config."), false);
        return 1;
    }

    /** start the timer on (or instantly open) the nearest crate within 128 blocks */
    private static int nearest(CommandContext<CommandSourceStack> c, boolean open) {
        ServerLevel l = c.getSource().getLevel();
        SupplyCrateEntity best = null;
        double bd = 128 * 128;
        for (Entity e : l.getAllEntities())
            if (e instanceof SupplyCrateEntity s && s.distanceToSqr(c.getSource().getPosition()) < bd) { best = s; bd = s.distanceToSqr(c.getSource().getPosition()); }
        if (best == null) { c.getSource().sendFailure(Component.literal("No supply crate within 128 blocks.")); return 0; }
        SupplyCrateEntity crate = best;
        boolean ok = open ? crate.adminOpen() : crate.adminStartTimer(c.getSource().getPlayer());
        if (!ok) { c.getSource().sendFailure(Component.literal("That crate can't do that right now (it is " + crate.stateName() + ").")); return 0; }
        c.getSource().sendSuccess(() -> Component.literal((open ? "Opened" : "Started the timer on") + " the crate at " + crate.blockPosition().toShortString()), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> c) {
        ServerLevel l = c.getSource().getLevel();
        AirdropManager m = AirdropManager.get(l);
        int n = m.flights.size();
        m.flights.clear();
        for (ServerLevel lv : l.getServer().getAllLevels()) {
            List<Entity> kill = new ArrayList<>();
            for (Entity e : lv.getAllEntities()) if (e instanceof SupplyCrateEntity || e instanceof CargoPlaneEntity) kill.add(e);
            for (Entity e : kill) { e.discard(); n++; }
        }
        m.markers.clear();
        m.setDirty();
        m.syncMarkers(l);
        int total = n;
        c.getSource().sendSuccess(() -> Component.literal("Removed " + total + " planes/crates."), true);
        return total;
    }
}
