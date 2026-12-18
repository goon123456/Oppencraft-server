package com.oppencraft.anticheat.admin;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.AntiCheat;

/**
 * Block log (like CoreProtect, staff only): who broke or placed each block, and who took or put what in
 * every container. Saved per 512x512 region under world/oppencraft-blocklog/ on a background thread.
 * /inspect (toggle, then click blocks) and /lookup <player> [hours]. Only operators can use either.
 */
public final class BlockLog {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "oppencraft-blocklog");
        t.setDaemon(true);
        return t;
    });
    private static final List<String[]> PENDING = new ArrayList<>();   // {file key, line}
    private static final Set<UUID> INSPECTING = new HashSet<>();
    private static final Map<UUID, Long> LAST_INSPECT = new HashMap<>();
    private static final Map<UUID, Object[]> LAST_CLICK = new HashMap<>();   // {dim, pos, tick}
    private static final Map<UUID, Object[]> OPEN = new HashMap<>();         // {dim, pos, counts}
    private static Path root;
    private static MinecraftServer server;

    private BlockLog() {}

    public static void register(IEventBus bus) {
        bus.addListener(ServerStartedEvent.class, e -> {
            server = e.getServer();
            root = server.getWorldPath(LevelResource.ROOT).resolve("oppencraft-blocklog");
            long keep = ACConfig.BLOCK_LOG_DAYS.get() * 86_400_000L;
            IO.execute(() -> prune(keep));
        });
        bus.addListener(ServerStoppingEvent.class, e -> {
            flush();
            IO.shutdown();
            try { IO.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        });
        bus.addListener(ServerTickEvent.Post.class, e -> { if (e.getServer().getTickCount() % 100 == 0) flush(); });
        bus.addListener(EventPriority.LOWEST, BlockEvent.BreakEvent.class, e -> {
            if (e.getPlayer() instanceof ServerPlayer p && e.getLevel() instanceof Level l && !e.getState().isAir())
                add(l, e.getPos(), "break", p, id(e.getState()));
        });
        bus.addListener(EventPriority.LOWEST, BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getLevel() instanceof Level l)
                add(l, e.getPos(), "place", p, id(e.getPlacedBlock()));
        });
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.LeftClickBlock.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || !INSPECTING.contains(p.getUUID()) || !AdminService.isAdmin(p)) return;
            e.setCanceled(true);
            if (e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) inspect(p, e.getPos());
        });
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickBlock.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            if (INSPECTING.contains(p.getUUID()) && AdminService.isAdmin(p)) {
                e.setCanceled(true);
                if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) inspect(p, e.getPos());
                return;
            }
            LAST_CLICK.put(p.getUUID(), new Object[]{p.level().dimension().location().toString(), e.getPos().immutable(), p.server.getTickCount()});
        });
        bus.addListener(PlayerContainerEvent.Open.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) try { onOpen(p, e.getContainer()); } catch (Throwable t) { AntiCheat.oops(t); }
        });
        bus.addListener(PlayerContainerEvent.Close.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) try { onClose(p, e.getContainer()); } catch (Throwable t) { AntiCheat.oops(t); }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                if (p.containerMenu != p.inventoryMenu) try { onClose(p, p.containerMenu); } catch (Throwable t) { AntiCheat.oops(t); }
                LAST_CLICK.remove(p.getUUID()); OPEN.remove(p.getUUID()); INSPECTING.remove(p.getUUID());
            }
        });
    }

    // ------------------------------------------------------------------ recording

    private static String id(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(); }

    private static void add(Level l, BlockPos pos, String action, ServerPlayer p, String what) {
        if (!ACConfig.BLOCK_LOG.get() || root == null) return;
        String dim = l.dimension().location().toString();
        String line = System.currentTimeMillis() + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ() + "|" + action + "|"
                + p.getGameProfile().getName() + "|" + p.getStringUUID() + "|" + what.replace('|', '/').replace('\n', ' ');
        synchronized (PENDING) { PENDING.add(new String[]{key(dim, pos.getX() >> 9, pos.getZ() >> 9), line}); }
    }

    private static String key(String dim, int rx, int rz) { return dim.replace(':', '_').replace('/', '_') + "/r." + rx + "." + rz + ".log"; }

    private static void flush() {
        List<String[]> batch;
        synchronized (PENDING) {
            if (PENDING.isEmpty()) return;
            batch = new ArrayList<>(PENDING);
            PENDING.clear();
        }
        Path r = root;
        if (r == null) return;
        IO.execute(() -> {
            Map<String, StringBuilder> byFile = new LinkedHashMap<>();
            for (String[] b : batch) byFile.computeIfAbsent(b[0], k -> new StringBuilder()).append(b[1]).append('\n');
            byFile.forEach((k, sb) -> {
                try {
                    Path f = r.resolve(k);
                    Files.createDirectories(f.getParent());
                    Files.writeString(f, sb, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                } catch (IOException ex) { AntiCheat.LOG.warn("[Anticheat] block log write failed: {}", ex.toString()); }
            });
        });
    }

    private static void prune(long keepMs) {
        if (!Files.isDirectory(root)) return;
        long cutoff = System.currentTimeMillis() - keepMs;
        try (Stream<Path> files = Files.walk(root)) {
            for (Path f : files.filter(Files::isRegularFile).toList()) {
                if (Files.getLastModifiedTime(f).toMillis() < cutoff) { Files.delete(f); continue; }
                if (Files.size(f) < 8_000_000) continue;
                List<String> kept = new ArrayList<>();          // big file: drop the old lines
                try (BufferedReader br = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    for (String line; (line = br.readLine()) != null; ) if (time(line) >= cutoff) kept.add(line);
                }
                Files.write(f, kept, StandardCharsets.UTF_8);
            }
        } catch (IOException ex) { AntiCheat.LOG.warn("[Anticheat] block log cleanup failed: {}", ex.toString()); }
    }

    private static long time(String line) {
        int i = line.indexOf('|');
        try { return i > 0 ? Long.parseLong(line.substring(0, i)) : 0; } catch (NumberFormatException e) { return 0; }
    }

    // containers: what was in the container's own slots when opened vs when closed

    private static void onOpen(ServerPlayer p, AbstractContainerMenu menu) {
        if (!ACConfig.BLOCK_LOG.get()) return;
        Object[] c = LAST_CLICK.get(p.getUUID());
        OPEN.remove(p.getUUID());
        if (c == null || p.server.getTickCount() - (int) c[2] > 3) return;
        Map<String, Integer> counts = counts(p, menu);
        if (counts == null) return;
        OPEN.put(p.getUUID(), new Object[]{c[0], c[1], counts});
    }

    private static void onClose(ServerPlayer p, AbstractContainerMenu menu) {
        Object[] o = OPEN.remove(p.getUUID());
        if (o == null) return;
        @SuppressWarnings("unchecked") Map<String, Integer> before = (Map<String, Integer>) o[2];
        Map<String, Integer> after = counts(p, menu);
        if (after == null) return;
        Set<String> all = new HashSet<>(before.keySet());
        all.addAll(after.keySet());
        ServerPlayer pp = p;
        Level l = server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.ResourceLocation.parse((String) o[0])));
        if (l == null) return;
        for (String item : all) {
            int d = after.getOrDefault(item, 0) - before.getOrDefault(item, 0);
            if (d != 0) add(l, (BlockPos) o[1], d < 0 ? "take" : "put", pp, Math.abs(d) + " " + item);
        }
    }

    private static Map<String, Integer> counts(ServerPlayer p, AbstractContainerMenu menu) {
        Map<String, Integer> m = new HashMap<>();
        boolean any = false;
        for (Slot s : menu.slots) {
            Container c = s.container;
            if (c == p.getInventory()) continue;
            any = true;
            ItemStack st = s.getItem();
            if (!st.isEmpty()) m.merge(BuiltInRegistries.ITEM.getKey(st.getItem()).toString(), st.getCount(), Integer::sum);
        }
        return any ? m : null;
    }

    // ------------------------------------------------------------------ looking things up

    private static void inspect(ServerPlayer p, BlockPos pos) {
        long now = System.currentTimeMillis();
        Long last = LAST_INSPECT.get(p.getUUID());
        if (last != null && now - last < 300) return;
        LAST_INSPECT.put(p.getUUID(), now);
        flush();
        String dim = p.level().dimension().location().toString();
        String k = key(dim, pos.getX() >> 9, pos.getZ() >> 9);
        String match = "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ() + "|";
        Path r = root;
        IO.execute(() -> {
            List<String> hits = new ArrayList<>();
            Path f = r.resolve(k);
            if (Files.exists(f)) {
                try (BufferedReader br = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    for (String line; (line = br.readLine()) != null; ) {
                        int i = line.indexOf('|');
                        if (i > 0 && line.startsWith(match, i)) hits.add(line);
                    }
                } catch (IOException ignored) { }
            }
            server.execute(() -> {
                p.sendSystemMessage(Component.literal("----- Block log at " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " -----")
                        .withStyle(ChatFormatting.DARK_AQUA));
                if (hits.isEmpty()) { p.sendSystemMessage(Component.literal("Nothing logged here.").withStyle(ChatFormatting.GRAY)); return; }
                for (int i = hits.size() - 1, n = 0; i >= 0 && n < 12; i--, n++) p.sendSystemMessage(line(hits.get(i), false));
                if (hits.size() > 12) p.sendSystemMessage(Component.literal("... and " + (hits.size() - 12) + " older entries").withStyle(ChatFormatting.DARK_GRAY));
            });
        });
    }

    private static void lookup(ServerPlayer p, String name, int hours) {
        flush();
        long since = System.currentTimeMillis() - hours * 3_600_000L;
        Path r = root;
        String needle = "|" + name.toLowerCase(java.util.Locale.ROOT) + "|";
        IO.execute(() -> {
            List<String[]> hits = new ArrayList<>();   // {dim, line}
            if (Files.isDirectory(r)) {
                try (Stream<Path> files = Files.walk(r)) {
                    for (Path f : files.filter(Files::isRegularFile).toList()) {
                        if (Files.getLastModifiedTime(f).toMillis() < since) continue;
                        String dim = r.relativize(f).getName(0).toString();
                        try (BufferedReader br = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                            for (String line; (line = br.readLine()) != null; )
                                if (line.toLowerCase(java.util.Locale.ROOT).contains(needle) && time(line) >= since) hits.add(new String[]{dim, line});
                        }
                    }
                } catch (IOException ignored) { }
            }
            hits.sort((a, b) -> Long.compare(time(a[1]), time(b[1])));
            Map<String, Integer> totals = new LinkedHashMap<>();
            for (String[] h : hits) {
                String[] f = h[1].split("\\|", 8);
                if (f.length < 8) continue;
                String what = f[4].equals("take") || f[4].equals("put") ? f[7].substring(f[7].indexOf(' ') + 1) : f[7];
                int n = f[4].equals("take") || f[4].equals("put") ? parse(f[7]) : 1;
                totals.merge(verb(f[4]) + " " + pretty(what), n, Integer::sum);
            }
            server.execute(() -> {
                p.sendSystemMessage(Component.literal("----- " + name + ", last " + hours + " h: " + hits.size() + " entries -----").withStyle(ChatFormatting.DARK_AQUA));
                if (hits.isEmpty()) return;
                totals.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(10).forEach(e ->
                        p.sendSystemMessage(Component.literal("  " + e.getKey() + " x" + e.getValue()).withStyle(ChatFormatting.GRAY)));
                p.sendSystemMessage(Component.literal("Latest (click to teleport):").withStyle(ChatFormatting.DARK_AQUA));
                for (int i = hits.size() - 1, n = 0; i >= 0 && n < 10; i--, n++) p.sendSystemMessage(line(hits.get(i)[1], true));
            });
        });
    }

    private static int parse(String s) {
        try { return Integer.parseInt(s.substring(0, s.indexOf(' '))); } catch (Exception e) { return 1; }
    }

    private static String verb(String a) {
        return switch (a) { case "break" -> "broke"; case "place" -> "placed"; case "take" -> "took"; case "put" -> "put in"; default -> a; };
    }

    private static String pretty(String id) {
        String s = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        s = s.replace('_', ' ');
        return s.isEmpty() ? id : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static Component line(String raw, boolean withPos) {
        String[] f = raw.split("\\|", 8);
        if (f.length < 8) return Component.literal(raw);
        String what = f[7];
        if (f[4].equals("take") || f[4].equals("put")) {
            int sp = what.indexOf(' ');
            what = sp > 0 ? what.substring(0, sp) + " " + pretty(what.substring(sp + 1)) : pretty(what);
        } else what = pretty(what);
        ChatFormatting col = switch (f[4]) { case "break", "take" -> ChatFormatting.RED; default -> ChatFormatting.GREEN; };
        MutableComponent c = Component.literal(ago(time(raw)) + "  ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(f[5]).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" " + verb(f[4]) + " ").withStyle(col))
                .append(Component.literal(what).withStyle(ChatFormatting.GRAY));
        if (withPos) {
            c.append(Component.literal("  " + f[1] + " " + f[2] + " " + f[3]).withStyle(ChatFormatting.DARK_AQUA));
            c.withStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tp @s " + f[1] + " " + f[2] + " " + f[3]))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Click to teleport"))));
        }
        return c;
    }

    private static String ago(long t) {
        long m = (System.currentTimeMillis() - t) / 60000;
        if (m < 1) return "now";
        if (m < 60) return m + "m ago";
        if (m < 2880) return (m / 60) + "h ago";
        return (m / 1440) + "d ago";
    }

    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("inspect")
                .requires(s -> s.getPlayer() != null && AdminService.isAdmin(s.getPlayer()))
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    boolean on = INSPECTING.add(p.getUUID());
                    if (!on) INSPECTING.remove(p.getUUID());
                    p.sendSystemMessage(Component.literal(on ? "Inspect ON: click any block or container to see who changed it. /inspect again to stop."
                            : "Inspect OFF.").withStyle(ChatFormatting.DARK_AQUA));
                    return 1;
                }));
        e.getDispatcher().register(Commands.literal("lookup")
                .requires(s -> s.getPlayer() != null && AdminService.isAdmin(s.getPlayer()))
                .then(Commands.argument("player", StringArgumentType.word())
                        .executes(c -> { lookup(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "player"), 24); return 1; })
                        .then(Commands.argument("hours", IntegerArgumentType.integer(1, 24 * 365))
                                .executes(c -> { lookup(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "player"),
                                        IntegerArgumentType.getInteger(c, "hours")); return 1; }))));
    }

    /** When an op is removed, their inspect mode stops too. */
    static void revoke(ServerPlayer p) { INSPECTING.remove(p.getUUID()); }
}
