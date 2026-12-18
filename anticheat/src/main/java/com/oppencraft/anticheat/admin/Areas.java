package com.oppencraft.anticheat.admin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.admin.AdminStore.Area;

/**
 * Protected areas and the combat tag.
 *
 * Inside an area nothing may change a block (players, explosions, fire, lava, pistons, Create machines, mobs)
 * except operators. OppenCraft missiles can't either (unless missilesHurtAreas is on). Players and mobs inside take
 * no damage (per area switch), except players who are in combat: you cannot escape a fight into an area.
 *
 * Combat logging: hitting or being hit by a player or hostile NPC tags you for combatTagSeconds.
 * Logging out while tagged kills you where you stand.
 */
public final class Areas {
    private static volatile List<Area> areas = List.of();
    /** Set while an operator's own action or any command is running: those may edit protected blocks. */
    public static final ThreadLocal<Boolean> ALLOW = ThreadLocal.withInitial(() -> false);
    public static final ThreadLocal<int[]> COMMAND_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private static final Map<UUID, Long> COMBAT = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_OUTSIDE = new HashMap<>();
    private static final Set<UUID> EXCUSED_LOGOUT = new HashSet<>();
    private static final Set<UUID> INSIDE = new HashSet<>();

    private Areas() {}

    public static void reload() { areas = List.copyOf(AdminStore.data.areas); }

    public static boolean any() { return ACConfig.AREAS_ENABLED.get() && !areas.isEmpty(); }

    public static Area at(Level level, double x, double z) {
        if (!any()) return null;
        String dim = level.dimension().location().toString();
        for (Area a : areas) if (a.contains(dim, x, z)) return a;
        return null;
    }

    public static Area at(Level level, BlockPos pos) { return at(level, pos.getX() + 0.5, pos.getZ() + 0.5); }

    // ------------------------------------------------------------------ who may edit

    private static boolean isOp(Entity e) {
        return e instanceof ServerPlayer sp && !(e instanceof net.neoforged.neoforge.common.util.FakePlayer)
                && sp.server.getPlayerList().isOp(sp.getGameProfile());
    }

    /** Is an OppenCraft missile / fallout behind what is happening right now? (only asked when something is about to be refused) */
    public static boolean missileCause() {
        if (!ACConfig.MISSILES_HURT_AREAS.get()) return false;
        return StackWalker.getInstance().walk(s -> s.anyMatch(f -> f.getClassName().startsWith("com.vince.oppencraft")));
    }

    /** Raw block change (from the Level.setBlock / destroyBlock hooks). @return true to refuse it */
    public static boolean refuseChange(Level level, BlockPos pos, BlockState newState) {
        if (level.isClientSide || !any() || ALLOW.get() || COMMAND_DEPTH.get()[0] > 0) return false;
        if (at(level, pos) == null) return false;
        BlockState old = level.getBlockState(pos);
        if (newState != null && naturalChange(old, newState)) return false;
        return !missileCause();
    }

    /** Things that may still happen inside an area: state changes of the same block, snow and ice, leaves, fire going out. */
    private static boolean naturalChange(BlockState old, BlockState now) {
        if (old.getBlock() == now.getBlock()) return true;                 // doors, redstone, crops growing, water levels
        if (old.is(Blocks.MOVING_PISTON) || now.is(Blocks.MOVING_PISTON)) return true;   // pistons inside the area
        if (isWeather(old) && (now.isAir() || isWeather(now)) || old.isAir() && isWeather(now)) return true;
        if (old.is(Blocks.WATER) && now.is(Blocks.ICE) || old.is(Blocks.ICE) && now.is(Blocks.WATER)) return true;
        if (old.is(BlockTags.LEAVES) && now.isAir()) return true;          // leaf decay
        if (old.is(BlockTags.FIRE) && now.isAir()) return true;            // fire burning out
        return false;
    }

    private static boolean isWeather(BlockState s) {
        return s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.ICE) || s.is(Blocks.FROSTED_ICE);
    }

    // ------------------------------------------------------------------ events

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, BlockEvent.BreakEvent.class, e -> {
            if (e.getLevel() instanceof Level l && at(l, e.getPos()) != null && !isOp(e.getPlayer())) {
                e.setCanceled(true);
                tell(e.getPlayer(), "This area is protected.");
            }
        });
        bus.addListener(EventPriority.HIGHEST, BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getLevel() instanceof Level l && at(l, e.getPos()) != null && !isOp(e.getEntity()) && !missileCause()) {
                e.setCanceled(true);
                if (e.getEntity() instanceof Player pl) tell(pl, "This area is protected.");
            }
        });
        bus.addListener(EventPriority.HIGHEST, BlockEvent.FluidPlaceBlockEvent.class, e -> {
            if (e.getLevel() instanceof Level l && at(l, e.getPos()) != null) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, BlockEvent.FarmlandTrampleEvent.class, e -> {
            if (e.getLevel() instanceof Level l && at(l, e.getPos()) != null) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickBlock.class, e -> {
            if (e.getLevel().isClientSide || isOp(e.getEntity())) return;
            BlockPos target = e.getPos().relative(e.getFace() == null ? net.minecraft.core.Direction.UP : e.getFace());
            if (at(e.getLevel(), e.getPos()) == null && at(e.getLevel(), target) == null) return;
            // doors, chests, buttons still work; using items on blocks (placing, buckets, flint and steel) does not
            if (!e.getItemStack().isEmpty()) e.setUseItem(TriState.FALSE);
        });
        bus.addListener(EventPriority.HIGHEST, PistonEvent.Pre.class, e -> {
            if (!(e.getLevel() instanceof Level l) || !any()) return;
            boolean pistonInside = at(l, e.getPos()) != null;
            var helper = e.getStructureHelper();
            if (helper == null) return;
            helper.resolve();
            List<BlockPos> touched = new ArrayList<>(helper.getToPush());
            touched.addAll(helper.getToDestroy());
            touched.add(e.getFaceOffsetPos());
            for (BlockPos q : new ArrayList<>(touched)) touched.add(q.relative(e.getDirection()));
            for (BlockPos q : touched) if ((at(l, q) != null) != pistonInside) { e.setCanceled(true); return; }
        });
        bus.addListener(EventPriority.LOWEST, ExplosionEvent.Detonate.class, e -> {
            if (!any() || missileCause()) return;
            Level l = e.getLevel();
            e.getAffectedBlocks().removeIf(pos -> at(l, pos) != null);
            e.getAffectedEntities().removeIf(en -> {
                Area a = at(l, en.getX(), en.getZ());
                return a != null && a.noDamage && !(en instanceof ServerPlayer sp && inCombat(sp));
            });
        });
        bus.addListener(EventPriority.HIGHEST, EntityMobGriefingEvent.class, e -> {
            if (e.getEntity() != null && at(e.getEntity().level(), e.getEntity().getX(), e.getEntity().getZ()) != null) e.setCanGrief(false);
            else if (e.getEntity() != null && any() && nearArea(e.getEntity())) e.setCanGrief(false);
        });
        bus.addListener(EventPriority.HIGHEST, LivingIncomingDamageEvent.class, e -> {
            if (!any()) return;
            LivingEntity v = e.getEntity();
            DamageSource src = e.getSource();
            if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;      // /kill, the void
            if (fromMissile(src)) return;
            Area va = at(v.level(), v.getX(), v.getZ());
            boolean victimTagged = v instanceof ServerPlayer sp && inCombat(sp);
            if (va != null && va.noDamage && !victimTagged) { e.setCanceled(true); return; }
            // no shooting out of a safe area at other players
            if (src.getEntity() instanceof ServerPlayer att && v instanceof Player && !isOp(att)) {
                Area aa = at(att.level(), att.getX(), att.getZ());
                if (aa != null && aa.noDamage && !inCombat(att)) {
                    e.setCanceled(true);
                    tell(att, "You cannot attack players from inside a protected area.");
                }
            }
        });
        // combat tag after damage really happened
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            LivingEntity v = e.getEntity();
            Entity att = e.getSource().getEntity();
            if (v instanceof ServerPlayer pv && (att instanceof Player || hostile(att))) tag(pv);
            if (att instanceof ServerPlayer pa && att != v && (v instanceof Player || hostile(v))) tag(pa);
        });
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) tickPlayer(p);
        });
        bus.addListener(EventPriority.HIGHEST, PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) onLogout(p);
        });
    }

    private static boolean nearArea(Entity e) {
        for (int dx = -3; dx <= 3; dx += 3) for (int dz = -3; dz <= 3; dz += 3)
            if (at(e.level(), e.getX() + dx, e.getZ() + dz) != null) return true;
        return false;
    }

    private static boolean fromMissile(DamageSource src) {
        if (!ACConfig.MISSILES_HURT_AREAS.get()) return false;
        if (ns(src.getDirectEntity()) || ns(src.getEntity())) return true;
        var key = src.typeHolder().unwrapKey();
        if (key.isPresent() && key.get().location().getNamespace().startsWith("oppencraft")) return true;
        return missileCause();
    }

    private static boolean ns(Entity e) {
        if (e == null) return false;
        var k = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return k != null && k.getNamespace().startsWith("oppencraft");
    }

    /** Players and anything hostile: monsters, TaCZ soldiers and other modded NPCs (not animals or golems). */
    private static boolean hostile(Entity e) {
        if (e instanceof Enemy) return true;
        if (!(e instanceof Mob m) || e instanceof Animal || e instanceof AbstractGolem) return false;
        var k = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return k != null && !k.getNamespace().equals("minecraft");
    }

    // ------------------------------------------------------------------ combat tag

    public static synchronized void tag(ServerPlayer p) {
        if (isOp(p) && p.isCreative()) return;
        boolean was = inCombat(p);
        COMBAT.put(p.getUUID(), System.currentTimeMillis() + ACConfig.COMBAT_TAG_SECONDS.get() * 1000L);
        if (!was) p.displayClientMessage(Component.literal("You are in combat - do not log out!").withStyle(ChatFormatting.RED), true);
    }

    public static synchronized boolean inCombat(ServerPlayer p) {
        Long until = COMBAT.get(p.getUUID());
        return until != null && until > System.currentTimeMillis();
    }

    public static synchronized long combatSecondsLeft(ServerPlayer p) {
        Long until = COMBAT.get(p.getUUID());
        return until == null ? 0 : Math.max(0, (until - System.currentTimeMillis() + 999) / 1000);
    }

    /** Staff kicks, anticheat kicks and bans do not count as combat logging. */
    public static synchronized void excuseLogout(UUID id) { EXCUSED_LOGOUT.add(id); }

    private static void tickPlayer(ServerPlayer p) {
        boolean tagged = inCombat(p);
        if (tagged && p.tickCount % 20 == 0) {
            long s = combatSecondsLeft(p);
            p.displayClientMessage(Component.literal("In combat: " + (s >= 60 ? s / 60 + "m " + s % 60 + "s" : s + "s") + " - do not log out")
                    .withStyle(ChatFormatting.RED), true);
        }
        if (!any()) return;
        Area a = at(p.level(), p.getX(), p.getZ());
        if (a == null) { LAST_OUTSIDE.put(p.getUUID(), p.position()); INSIDE.remove(p.getUUID()); return; }
        boolean wasInside = !INSIDE.add(p.getUUID());
        // you cannot run (or pearl) into a protected area while in combat (someone already inside just loses protection)
        if (tagged && !wasInside && !isOp(p)) {
            Vec3 back = LAST_OUTSIDE.get(p.getUUID());
            if (back != null && back.distanceToSqr(p.position()) < 256 * 256) {
                INSIDE.remove(p.getUUID());
                p.connection.teleport(back.x, back.y, back.z, p.getYRot(), p.getXRot());
                tell(p, "You are in combat and cannot enter " + a.name + " for " + combatSecondsLeft(p) + "s.");
            }
        }
    }

    private static void onLogout(ServerPlayer p) {
        boolean excused;
        synchronized (Areas.class) { excused = EXCUSED_LOGOUT.remove(p.getUUID()); }
        LAST_OUTSIDE.remove(p.getUUID());
        INSIDE.remove(p.getUUID());
        if (!inCombat(p)) return;
        synchronized (Areas.class) { COMBAT.remove(p.getUUID()); }
        if (excused || !ACConfig.COMBAT_LOG_KILL.get() || !p.server.isRunning() || p.isDeadOrDying() || p.isCreative() || p.isSpectator()) return;
        try {
            String name = p.getGameProfile().getName();
            AntiCheat.LOG.info("[Anticheat] {} logged out in combat and was killed", name);
            com.oppencraft.anticheat.Alerts.discord("☠ Combat log: " + name, "Logged out " + combatSecondsLeft(p) + "s before combat ended and was killed at "
                    + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ(), 0x7D3C98);
            p.server.getPlayerList().broadcastSystemMessage(Component.literal(name + " logged out during combat and died.")
                    .withStyle(ChatFormatting.RED), false);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
            if (!p.isDeadOrDying()) p.kill();
        } catch (Throwable t) { AntiCheat.oops(t); }
    }

    private static void tell(Player p, String msg) {
        if (p instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.RED), true);
    }

    /** Whether this level may run the area hooks (server worlds only). */
    public static boolean serverLevel(Level l) { return l instanceof ServerLevel; }
}
