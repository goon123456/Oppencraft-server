package com.oppencraft.mutants;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.oppencraft.mutants.entity.Mutant;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /mutants info | spawn <animal> [count] | clear   (operators only) */
public final class MutantCommand {
    private MutantCommand() {}

    private static final String[] NAMES = {"ash_hound", "tusker", "rot_elk", "carrion_crow", "two_head"};

    public static void register(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("mutants").requires(s -> s.hasPermission(2));
        root.then(Commands.literal("info").executes(MutantCommand::info));
        root.then(Commands.literal("spawn").then(Commands.argument("animal", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(NAMES, b))
                .executes(c -> spawn(c, 1))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 20)).executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "count"))))));
        root.then(Commands.literal("clear").executes(MutantCommand::clear));
        e.getDispatcher().register(root);
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        Vec3 p = s.getPosition();
        ServerLevel level = s.getLevel();
        double heat = MutantConfig.heat(p.x, p.z);
        double chance = MutantSpawner.chance(level, p.x, p.z);
        double perHour = chance * 3600.0 / MutantConfig.CHECK_SECONDS.get();
        s.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Mutants here: danger %d%%, %.0f blocks from Ground Zero, about %.0f packs an hour per player (%s), at most %d animals near one player. Spawning is %s.",
                Math.round(heat * 100), MutantConfig.distToGroundZero(p.x, p.z), perHour, level.isNight() ? "night" : "day", MutantSpawner.cap(heat),
                MutantConfig.SPAWN_ENABLED.get() ? "ON" : "OFF")), false);
        return 1;
    }

    private static int spawn(CommandContext<CommandSourceStack> c, int count) {
        CommandSourceStack s = c.getSource();
        String name = StringArgumentType.getString(c, "animal").toLowerCase(Locale.ROOT);
        MutantSpawner.Kind kind;
        try { kind = MutantSpawner.Kind.valueOf(name.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) { s.sendFailure(Component.literal("Unknown animal. Use: " + String.join(", ", NAMES))); return 0; }
        Vec3 p = s.getPosition();
        int n = MutantSpawner.spawnPack(s.getLevel(), kind, Mth.floor(p.x), Mth.floor(p.z), count, MobSpawnType.COMMAND);
        s.sendSuccess(() -> Component.literal("Spawned " + n + " x " + name), true);
        return n;
    }

    private static int clear(CommandContext<CommandSourceStack> c) {
        int n = 0;
        for (ServerLevel level : c.getSource().getServer().getAllLevels()) {
            for (var e : level.getAllEntities()) if (e instanceof Mutant) { e.discard(); n++; }
        }
        int removed = n;
        c.getSource().sendSuccess(() -> Component.literal("Removed " + removed + " mutants"), true);
        return n;
    }
}
