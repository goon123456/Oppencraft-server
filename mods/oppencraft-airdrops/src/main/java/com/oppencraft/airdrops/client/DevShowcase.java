package com.oppencraft.airdrops.client;

import com.oppencraft.airdrops.ModRegistry;
import com.oppencraft.airdrops.entity.CargoPlaneEntity;
import com.oppencraft.airdrops.entity.SignalFlareEntity;
import com.oppencraft.airdrops.entity.SupplyCrateEntity;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Developer-only picture taker: runs only when the game is started with -Doppencraft.showcase=true.
 * Places crates/planes/flares in a singleplayer world, moves the camera and saves screenshots.
 */
public final class DevShowcase {
    private DevShowcase() {}

    private record Step(int delay, Consumer<MinecraftServer> server, Runnable client) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static int idx = -1, timer = 200;
    private static double bx, by, bz;
    private static final List<Entity> spawned = new ArrayList<>();

    public static void init() {
        if (!Boolean.getBoolean("oppencraft.showcase")) return;
        NeoForge.EVENT_BUS.addListener(DevShowcase::tick);
        build();
        if ("gun".equals(System.getProperty("oppencraft.showcase.only"))) {
            Step first = STEPS.get(0);
            STEPS.clear();
            STEPS.add(first);
            gunSteps();
        }
    }

    /** close-ups of the 3D flare gun: big display entity from several sides, in hand, third person */
    private static void gunSteps() {
        STEPS.add(new Step(10, s -> {
            cmd(s, String.format(java.util.Locale.ROOT, "summon item_display %.2f %.2f %.2f {Tags:[\"fg\"],item:{id:\"oppencraft_airdrops:flare_gun\",count:1},item_display:\"fixed\",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[3f,3f,3f]}}", bx, by + 1.6, bz));
            cam(s, 0, 0.4, 3.2, 180, 0);
        }, () -> Minecraft.getInstance().options.hideGui = true));
        STEPS.add(new Step(40, s -> {}, null));
        STEPS.add(new Step(40, s -> {}, () -> shot("gun_big_side")));
        STEPS.add(new Step(5, s -> cam(s, 2.6, 1.0, 1.9, 125, 12), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("gun_big_front")));
        STEPS.add(new Step(5, s -> cam(s, -2.6, 0.9, 2.0, -128, 10), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("gun_big_back")));
        STEPS.add(new Step(5, s -> cam(s, 0, 0.4, -3.2, 0, 0), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("gun_big_other")));
        STEPS.add(new Step(5, s -> {
            cmd(s, "kill @e[type=item_display,tag=fg]");
            sp(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.FLARE_GUN.get()));
            cam(s, -4, 0, -4, -30, -20);
        }, () -> Minecraft.getInstance().options.hideGui = false));
        STEPS.add(new Step(40, s -> {}, () -> shot("gun_hand")));
        STEPS.add(new Step(10, s -> cam(s, -4, 0, -4, -30, -75), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("gun_hand_up")));
        STEPS.add(new Step(10, s -> {}, () -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)));
        STEPS.add(new Step(20, s -> cam(s, -4, 0, -4, -30, 10), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("gun_third")));
        STEPS.add(new Step(10, s -> {}, () -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
        STEPS.add(new Step(10, s -> {
            sp(s).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            cmd(s, String.format(java.util.Locale.ROOT, "summon armor_stand %.2f %.2f %.2f {Tags:[\"fg\"],ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Rotation:[180f,0f],HandItems:[{id:\"oppencraft_airdrops:flare_gun\",count:1},{}],Pose:{RightArm:[-80f,10f,0f]}}", bx, by, bz));
            cam(s, -1.1, 0.2, -1.7, -35, 5);
        }, () -> Minecraft.getInstance().options.hideGui = true));
        STEPS.add(new Step(30, s -> {}, null));
        STEPS.add(new Step(10, s -> {}, () -> shot("gun_stand_a")));
        STEPS.add(new Step(20, s -> cam(s, 1.3, 0.3, -1.5, 40, 8), null));
        STEPS.add(new Step(10, s -> {}, () -> shot("gun_stand_b")));
        STEPS.add(new Step(10, s -> cmd(s, "kill @e[type=armor_stand,tag=fg]"), () -> Minecraft.getInstance().options.hideGui = false));
        STEPS.add(new Step(10, s -> {}, () -> Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player))));
        STEPS.add(new Step(30, s -> {}, () -> shot("gun_inventory")));
        STEPS.add(new Step(20, s -> {}, () -> Minecraft.getInstance().stop()));
    }

    private static ServerPlayer sp(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }
    private static ServerLevel lvl(MinecraftServer s) { return s.overworld(); }

    private static void cmd(MinecraftServer s, String c) {
        s.getCommands().performPrefixedCommand(sp(s).createCommandSourceStack().withPermission(4).withSuppressedOutput(), c);
    }

    private static void cam(MinecraftServer s, double x, double y, double z, float yaw, float pitch) {
        sp(s).teleportTo(lvl(s), bx + x, by + y, bz + z, yaw, pitch);
    }

    private static void clear() {
        for (Entity e : spawned) e.discard();
        spawned.clear();
    }

    private static SupplyCrateEntity crate(MinecraftServer s, double x, double z, float yaw, int state, long landedAgo, double hover) {
        ServerLevel l = lvl(s);
        SupplyCrateEntity c = new SupplyCrateEntity(ModRegistry.SUPPLY_CRATE.get(), l);
        CompoundTag t = new CompoundTag();
        c.saveWithoutId(t);
        t.putInt("State", state);
        t.putDouble("GroundY", by);
        t.putDouble("FallSpeed", 0.0);
        t.putLong("LandedAt", l.getGameTime() - landedAgo);
        c.load(t);
        c.setPos(bx + x, by + hover, bz + z);
        c.setYRot(yaw);
        l.addFreshEntity(c);
        spawned.add(c);
        return c;
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "showcase_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
    }

    private static void build() {
        // 0: set the scene on a snowy plateau
        STEPS.add(new Step(40, s -> {
            ServerPlayer p = sp(s);
            bx = Math.floor(p.getX()) + 0.5; bz = Math.floor(p.getZ()) + 0.5;
            by = p.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) bx, (int) bz) + 6;
            cmd(s, "gamemode creative");
            cmd(s, "time set 5000");
            cmd(s, "weather clear 100000");
            cmd(s, "gamerule doDaylightCycle false");
            cmd(s, "gamerule doMobSpawning false");
            cmd(s, "gamerule doWeatherCycle false");
            int X = (int) Math.floor(bx), Y = (int) by, Z = (int) Math.floor(bz);
            cmd(s, String.format("fill %d %d %d %d %d %d air", X - 40, Y, Z - 40, X + 40, Y + 40, Z + 40));
            cmd(s, String.format("fill %d %d %d %d %d %d snow_block", X - 40, Y - 1, Z - 40, X + 40, Y - 1, Z + 40));
            cmd(s, String.format("fill %d %d %d %d %d %d snow[layers=1]", X - 40, Y, Z - 40, X + 40, Y, Z + 40));
            for (int i = 0; i < 18; i++) {
                int tx = X - 36 + (i * 37) % 72, tz = Z + 25 + (i * 13) % 12;
                cmd(s, String.format("place feature minecraft:spruce %d %d %d", tx, Y, tz));
            }
            p.getAbilities().flying = true; p.onUpdateAbilities();
        }, () -> { Minecraft.getInstance().options.hideGui = true; }));
        // 1: locked crate, front three-quarter view
        STEPS.add(new Step(60, s -> { clear(); crate(s, 0, 0, 0, SupplyCrateEntity.LOCKED, 2000, 0); cam(s, -1.9, 0.5, -3.6, -28, 18); }, null));
        STEPS.add(new Step(30, s -> {}, () -> shot("crate_front")));
        // 2: back corner view
        STEPS.add(new Step(20, s -> cam(s, 3.2, 0.9, 3.0, 133, 20), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("crate_back")));
        // 3: unlocking, with timer label (start it like a player would)
        STEPS.add(new Step(20, s -> {
            for (Entity e : spawned) if (e instanceof SupplyCrateEntity c) c.interact(sp(s), InteractionHand.MAIN_HAND);
            cam(s, -1.4, 0.4, -5.0, -16, 4);
        }, () -> Minecraft.getInstance().options.hideGui = false));
        STEPS.add(new Step(50, s -> {}, () -> shot("crate_unlocking")));
        // 4: opened crate and its loot screen
        STEPS.add(new Step(20, s -> {
            clear();
            SupplyCrateEntity c = crate(s, 0, 0, 0, SupplyCrateEntity.LOCKED, 2000, 0);
            c.interact(sp(s), InteractionHand.MAIN_HAND);
            cmd(s, "airdrop clear");
            spawned.clear();
            SupplyCrateEntity o = crate(s, 0, 0, 0, SupplyCrateEntity.OPEN, 2000, 0);
            CompoundTag t = new CompoundTag(); o.saveWithoutId(t); t.putLong("OpenedAt", lvl(s).getGameTime()); o.load(t);
            cam(s, -1.4, 2.4, -3.2, -25, 33);
        }, () -> Minecraft.getInstance().options.hideGui = true));
        STEPS.add(new Step(40, s -> {}, () -> shot("crate_open")));
        // 5: parachute coming down (camera below and to the side)
        STEPS.add(new Step(20, s -> { clear(); crate(s, 0, 0, 30, SupplyCrateEntity.FALLING, 0, 14); cam(s, -11, 1.0, -15, -36, -28); }, null));
        STEPS.add(new Step(60, s -> {}, () -> shot("parachute_side")));
        STEPS.add(new Step(10, s -> cam(s, -2.5, 3.0, -3.0, -40, -70), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("parachute_below")));
        STEPS.add(new Step(10, s -> cam(s, -9, 33, -9, -45, 50), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("parachute_above")));
        // 6: just landed, canopy collapsing / lying beside the crate
        STEPS.add(new Step(10, s -> { clear(); crate(s, 0, 0, 30, SupplyCrateEntity.LOCKED, 200, 0); cam(s, -7, 3.5, -8, -40, 22); }, null));
        STEPS.add(new Step(40, s -> {}, () -> shot("landed_chute")));
        // 7: red smoke pillar seen from a distance
        STEPS.add(new Step(10, s -> cam(s, -26, 4, -30, -40, -12), null));
        STEPS.add(new Step(220, s -> {}, () -> shot("smoke_pillar")));
        // 8: the cargo plane, close fly-by view and from below
        STEPS.add(new Step(10, s -> {
            clear();
            CargoPlaneEntity pl = new CargoPlaneEntity(ModRegistry.CARGO_PLANE.get(), lvl(s));
            pl.addTag("showcase");
            pl.setPos(bx, by + 14, bz + 10);
            pl.setFlight(60, 0F, false);
            lvl(s).addFreshEntity(pl);
            spawned.add(pl);
            cam(s, -24, 12, -14, -60, 8);
        }, null));
        STEPS.add(new Step(30, s -> {}, () -> shot("plane_side")));
        STEPS.add(new Step(10, s -> cam(s, 14, 4, 24, 150, -30), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("plane_front")));
        STEPS.add(new Step(10, s -> cam(s, 0, 1, 10, 0, -90), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("plane_below")));
        STEPS.add(new Step(10, s -> cam(s, 0, 40, 10, 0, 90), null));
        STEPS.add(new Step(30, s -> {}, () -> shot("plane_top")));
        // 9: flare gun in hand, then a flare at dusk
        STEPS.add(new Step(10, s -> {
            clear();
            sp(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.FLARE_GUN.get()));
            cam(s, -4, 0, -4, -30, -20);
        }, () -> Minecraft.getInstance().options.hideGui = false));
        STEPS.add(new Step(40, s -> {}, () -> shot("flaregun_hand")));
        STEPS.add(new Step(10, s -> {}, () -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)));
        STEPS.add(new Step(30, s -> {}, () -> shot("flaregun_third")));
        STEPS.add(new Step(10, s -> {}, () -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
        STEPS.add(new Step(10, s -> {
            cmd(s, "time set 18000");
            SignalFlareEntity f = new SignalFlareEntity(lvl(s), bx, by + 1, bz + 18);
            lvl(s).addFreshEntity(f);
            spawned.add(f);
            cam(s, -14, 1, -10, -40, -35);
        }, () -> Minecraft.getInstance().options.hideGui = true));
        STEPS.add(new Step(50, s -> {}, null));
        STEPS.add(new Step(45, s -> {}, () -> shot("flare_sky")));
        STEPS.add(new Step(40, s -> { cmd(s, "time set 5000"); }, () -> Minecraft.getInstance().stop()));
    }

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer s = mc.getSingleplayerServer();
        if (s == null || mc.player == null || s.getPlayerList().getPlayers().isEmpty()) return;
        if (--timer > 0) return;
        idx++;
        if (idx >= STEPS.size()) return;
        Step st = STEPS.get(idx);
        if (st.server() != null) s.execute(() -> st.server().accept(s));
        if (st.client() != null) st.client().run();
        timer = st.delay();
    }

    @SuppressWarnings("unused")
    private static File f() { return null; }
}
