package com.oppencraft.mutants.client;

import com.oppencraft.mutants.ModRegistry;
import com.oppencraft.mutants.entity.AshHound;
import com.oppencraft.mutants.entity.CarrionCrow;
import com.oppencraft.mutants.entity.Mutant;
import com.oppencraft.mutants.entity.RotElk;
import com.oppencraft.mutants.entity.Tusker;
import com.oppencraft.mutants.entity.TwoHead;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Developer-only picture taker: runs only when the game is started with -Doppencraft.showcase=true.
 * Poses every mutant on a snow platform, then lets each one attack a dummy while the camera watches.
 */
public final class DevShowcase {
    private DevShowcase() {}

    private record Step(int delay, Consumer<MinecraftServer> server, Runnable client) {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("MutantsCheck");
    private static final List<Step> STEPS = new ArrayList<>();
    private static int idx = -1, timer = 200;
    private static double bx, by, bz;
    private static final List<Entity> spawned = new ArrayList<>();
    private static Consumer<MinecraftServer> perTick;

    public static void init() {
        if (!Boolean.getBoolean("oppencraft.showcase")) return;
        NeoForge.EVENT_BUS.addListener(DevShowcase::tick);
        build();
    }

    private static ServerPlayer sp(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }
    private static ServerLevel lvl(MinecraftServer s) { return s.overworld(); }

    private static void cmd(MinecraftServer s, String c) {
        s.getCommands().performPrefixedCommand(sp(s).createCommandSourceStack().withPermission(4).withSuppressedOutput(), c);
    }

    /** camera at (x,y,z) relative to the stage centre, looking at (tx,ty,tz) */
    private static void cam(MinecraftServer s, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - (y + 1.62), dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        sp(s).teleportTo(lvl(s), bx + x, by + y, bz + z, yaw, pitch);
    }

    private static void clear() {
        for (Entity e : spawned) e.discard();
        spawned.clear();
        perTick = null;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Mutant> T put(MinecraftServer s, EntityType<T> type, double x, double y, double z, float yaw, int state, boolean ai) {
        T m = type.create(lvl(s));
        m.moveTo(bx + x, by + y, bz + z, yaw, 0);
        m.yBodyRot = yaw; m.yHeadRot = yaw; m.yBodyRotO = yaw; m.yHeadRotO = yaw;
        m.setNoAi(!ai); m.setSilent(true); m.setPersistenceRequired();
        if (!ai && y > 0) m.setNoGravity(true);
        m.setState(state);
        lvl(s).addFreshEntity(m);
        spawned.add(m);
        return m;
    }

    private static Husk dummy(MinecraftServer s, double x, double z) {
        Husk h = EntityType.HUSK.create(lvl(s));
        h.moveTo(bx + x, by, bz + z, 0, 0);
        h.setNoAi(true); h.setSilent(true); h.setPersistenceRequired();
        h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); h.setHealth(1000);
        lvl(s).addFreshEntity(h);
        spawned.add(h);
        return h;
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "mutant_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
    }

    /** posed still: spawn frozen in a state, picture from the front quarter and from the side */
    private static <T extends Mutant> void posed(String name, java.util.function.Supplier<EntityType<T>> type, int state, double h, double d, double y) {
        STEPS.add(new Step(28, s -> { clear(); put(s, type.get(), 0, y, 0, 0F, state, false); cam(s, -0.4 * d, y + h * 0.62 - 1.62, 0.5 * d, 0, y + h * 0.42, 0.25); }, null));
        STEPS.add(new Step(4, s -> {}, () -> shot(name + "_a")));
        STEPS.add(new Step(12, s -> cam(s, -0.68 * d, y + h * 0.5 - 1.62, 0.15, 0, y + h * 0.42, 0.15), null));
        STEPS.add(new Step(4, s -> {}, () -> shot(name + "_b")));
    }

    /** live: animals with their brains on, sent at a dummy; a burst of pictures */
    private static void live(String name, Consumer<MinecraftServer> setup, double cx, double cy, double cz, double ty, int frames, int gap) {
        STEPS.add(new Step(gap, s -> { clear(); cam(s, cx, cy, cz, 0, ty, 0); setup.accept(s); }, null));
        for (int i = 0; i < frames; i++) {
            String n = String.format("%s_%02d", name, i);
            STEPS.add(new Step(gap, s -> {}, () -> shot(n)));
        }
    }

    private static void hunt(MinecraftServer s, LivingEntity victim) {
        perTick = sv -> { for (Entity e : spawned) if (e instanceof Mutant m && !m.isNoAi() && m.getTarget() != victim && victim.isAlive()) m.setTarget(victim); };
    }

    private static void build() {
        STEPS.add(new Step(60, s -> {
            ServerPlayer p = sp(s);
            bx = Math.floor(p.getX()) + 0.5; bz = Math.floor(p.getZ()) + 0.5;
            by = p.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) bx, (int) bz) + 6;
            for (String c : new String[]{"gamemode spectator", "time set 5000", "weather clear 100000", "gamerule doDaylightCycle false",
                    "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "kill @e[type=!player]"}) cmd(s, c);
            int X = (int) Math.floor(bx), Y = (int) by, Z = (int) Math.floor(bz);
            cmd(s, String.format("fill %d %d %d %d %d %d air", X - 40, Y, Z - 40, X + 40, Y + 40, Z + 40));
            cmd(s, String.format("fill %d %d %d %d %d %d snow_block", X - 40, Y - 1, Z - 40, X + 40, Y - 1, Z + 40));
            for (int i = 0; i < 14; i++) cmd(s, String.format("place feature minecraft:spruce %d %d %d", X - 36 + (i * 37) % 72, Y, Z - 30 - (i * 13) % 9));
            cmd(s, "mutants info");
        }, () -> Minecraft.getInstance().options.hideGui = true));

        posed("hound_idle", ModRegistry.ASH_HOUND, AshHound.IDLE, 1.3, 3.0, 0);
        posed("hound_prowl", ModRegistry.ASH_HOUND, AshHound.PROWL, 1.3, 3.0, 0);
        posed("hound_lunge", ModRegistry.ASH_HOUND, AshHound.LUNGE, 1.3, 3.2, 1.0);
        posed("tusker_idle", ModRegistry.TUSKER, Tusker.IDLE, 1.5, 3.4, 0);
        posed("tusker_windup", ModRegistry.TUSKER, Tusker.WINDUP, 1.5, 3.4, 0);
        posed("tusker_stun", ModRegistry.TUSKER, Tusker.STUN, 1.5, 3.4, 0);
        posed("elk_idle", ModRegistry.ROT_ELK, RotElk.IDLE, 3.6, 5.6, 0);
        posed("elk_rear", ModRegistry.ROT_ELK, RotElk.REAR, 4.2, 6.4, 0);
        posed("crow_flap", ModRegistry.CARRION_CROW, CarrionCrow.FLAP, 0.8, 3.0, 2.0);
        posed("crow_glide", ModRegistry.CARRION_CROW, CarrionCrow.GLIDE, 0.8, 3.0, 2.0);
        posed("crow_dive", ModRegistry.CARRION_CROW, CarrionCrow.DIVE, 0.8, 3.0, 2.0);
        posed("bear_idle", ModRegistry.TWO_HEAD, TwoHead.IDLE, 3.2, 6.6, 0);
        posed("bear_roar", ModRegistry.TWO_HEAD, TwoHead.ROAR, 3.2, 6.6, 0);
        posed("bear_rear", ModRegistry.TWO_HEAD, TwoHead.REAR, 5.0, 8.0, 0);

        live("live_hounds", s -> { Husk v = dummy(s, 0, 0);
            for (int i = 0; i < 4; i++) put(s, ModRegistry.ASH_HOUND.get(), -4 + i * 2, 0, 16 + (i % 2) * 2, 180F, 0, true);
            hunt(s, v); }, 7, 0.6, 3, 0.9, 22, 6);
        live("live_tusker", s -> { Husk v = dummy(s, 0, 0); put(s, ModRegistry.TUSKER.get(), 2, 0, 15, 180F, 0, true); hunt(s, v); }, 8, 0.4, 7, 0.9, 20, 6);
        live("live_elk", s -> { Husk v = dummy(s, 0, 0); put(s, ModRegistry.ROT_ELK.get(), 1, 0, 10, 180F, 0, true); hunt(s, v); }, 7, 0.4, 3, 1.7, 16, 6);
        live("live_crows", s -> { Husk v = dummy(s, 0, 0);
            for (int i = 0; i < 5; i++) put(s, ModRegistry.CARRION_CROW.get(), -6 + i * 3, 9, 8, 180F, 0, true);
            hunt(s, v); }, 8, 0.2, 4, 3.2, 26, 7);
        live("live_bear", s -> { Husk v = dummy(s, 0, 0); put(s, ModRegistry.TWO_HEAD.get(), 1, 0, 13, 180F, 0, true); hunt(s, v); }, 9, 0.6, 5, 2.2, 40, 7);

        // glow in the dark
        STEPS.add(new Step(40, s -> { clear(); cmd(s, "time set 18000");
            put(s, ModRegistry.ASH_HOUND.get(), -2.2, 0, 0, 20F, AshHound.PROWL, false); put(s, ModRegistry.TWO_HEAD.get(), 2.6, 0, -1, -15F, TwoHead.ROAR, false);
            put(s, ModRegistry.CARRION_CROW.get(), -1, 3.4, 1, 10F, CarrionCrow.GLIDE, false);
            cam(s, -1.2, 0.2, 7.0, 0.4, 1.7, 0); }, null));
        STEPS.add(new Step(10, s -> {}, () -> shot("night_glow")));
        // gameplay checks, written to the log
        STEPS.add(new Step(160, s -> { clear(); cmd(s, "time set 5000"); cam(s, 0, 0, 0, 0, 1, 5); cmd(s, "gamemode survival"); sp(s).setHealth(20F);
            put(s, ModRegistry.ASH_HOUND.get(), 0, 0, 5, 180F, 0, true); }, null));
        STEPS.add(new Step(20, s -> { ServerPlayer p = sp(s);
            LOG.info("CHECK hit: health={} dose={}", p.getHealth(), p.getPersistentData().getDouble("oppencraft_rad_dose"));
            cmd(s, "gamemode spectator"); cmd(s, "kill @e[type=oppencraft_mutants:ash_hound]"); }, null));
        STEPS.add(new Step(20, s -> { ServerPlayer p = sp(s);
            for (Entity e : lvl(s).getEntities(p, p.getBoundingBox().inflate(20), x -> x instanceof net.minecraft.world.entity.item.ItemEntity))
                LOG.info("CHECK drop: {}", ((net.minecraft.world.entity.item.ItemEntity) e).getItem());
            for (com.oppencraft.mutants.MutantSpawner.Kind k : com.oppencraft.mutants.MutantSpawner.Kind.values())
                LOG.info("CHECK pack {} placed {}", k, com.oppencraft.mutants.MutantSpawner.spawnPack(lvl(s), k, (int) bx + 10, (int) bz + 10, 3, net.minecraft.world.entity.MobSpawnType.NATURAL));
            for (double[] c : new double[][]{{0, 0}, {4000, 4000}, {6500, 6500}, {7750, 7750}})
                LOG.info("CHECK chance at {},{} = {} cap {}", c[0], c[1], com.oppencraft.mutants.MutantSpawner.chance(lvl(s), c[0], c[1]), com.oppencraft.mutants.MutantSpawner.cap(com.oppencraft.mutants.MutantConfig.heat(c[0], c[1])));
        }, null));
        STEPS.add(new Step(40, s -> { clear(); cmd(s, "kill @e[type=!player]"); }, () -> Minecraft.getInstance().stop()));
    }

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer s = mc.getSingleplayerServer();
        if (s == null || mc.player == null || s.getPlayerList().getPlayers().isEmpty()) return;
        if (mc.player.isDeadOrDying()) { if (mc.player.tickCount % 20 == 0) { mc.player.respawn(); mc.setScreen(null); } return; }
        Consumer<MinecraftServer> pt = perTick;
        if (pt != null) s.execute(() -> pt.accept(s));
        if (--timer > 0) return;
        idx++;
        if (idx >= STEPS.size()) return;
        Step st = STEPS.get(idx);
        if (st.server() != null) s.execute(() -> st.server().accept(s));
        if (st.client() != null) st.client().run();
        timer = st.delay();
    }
}
