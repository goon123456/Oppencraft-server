package com.oppencraft.airdrops;

import com.oppencraft.airdrops.entity.CargoPlaneEntity;
import com.oppencraft.airdrops.entity.SupplyCrateEntity;
import com.oppencraft.airdrops.net.CrateMarkersPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Brains of the airdrop system, one per dimension (saved with the world):
 * remembers player bases, schedules random drops, flies the planes, and runs the soldier waves.
 */
public class AirdropManager extends SavedData {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    public static final double PLANE_SPEED = 1.6; // blocks per tick
    private static final int APPROACH_TICKS = 700, DEPART_TICKS = 500;
    public static final TicketType<ChunkPos> TICKET = TicketType.create("oppencraft_airdrop", Comparator.comparingLong(ChunkPos::toLong), 20 * 60 * 4);

    final Map<UUID, Base> bases = new HashMap<>();
    final List<Flight> flights = new ArrayList<>();
    final Map<UUID, Marker> markers = new HashMap<>();
    long nextRandomAt = -1;
    private long nextFlightId = 1;
    private final Map<Long, UUID> planeEntities = new HashMap<>();

    record Base(String name, String dim, BlockPos pos, long lastSeenMs) {}

    static final class Flight {
        long id; double x, z; float yaw; long dropTime; boolean dropped, flare; String caller = "", dim = "minecraft:overworld";
        Vec3 pos(long now, double y) {
            double r = Math.toRadians(yaw), t = (now - dropTime) * PLANE_SPEED;
            return new Vec3(x - Math.sin(r) * t, y, z + Math.cos(r) * t);
        }
    }

    record Marker(String dim, BlockPos pos, long endsAt, UUID onlyFor, boolean open) {}

    /** one manager for the whole server, saved with the overworld */
    public static AirdropManager get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(AirdropManager::new, AirdropManager::load, null), "oppencraft_airdrops");
    }

    // ------------------------------------------------------------------ main tick
    void tick(ServerLevel overworld) {
        long now = overworld.getGameTime();
        if (now % 200 == 0) for (ServerLevel l : overworld.getServer().getAllLevels()) trackBases(l);
        tickRandom(overworld, now);
        tickFlights(overworld, now);
    }

    private void tickRandom(ServerLevel level, long now) {
        if (!AirdropConfig.RANDOM_ENABLED.get()) return;
        if (nextRandomAt < 0) { scheduleNextRandom(level, now); return; }
        if (now < nextRandomAt) return;
        scheduleNextRandom(level, now);
        if (level.getServer().getPlayerCount() < AirdropConfig.RANDOM_MIN_PLAYERS.get()) return;
        startRandomDrop(level, null);
    }

    void scheduleNextRandom(ServerLevel level, long now) {
        int a = AirdropConfig.RANDOM_MIN_MINUTES.get(), b = Math.max(a, AirdropConfig.RANDOM_MAX_MINUTES.get());
        nextRandomAt = now + (a + level.random.nextInt(b - a + 1)) * 1200L;
        setDirty();
    }

    /** returns an error key or null */
    public String startRandomDrop(ServerLevel level, Integer delayTicks) {
        if (activeCount(level) >= AirdropConfig.MAX_ACTIVE_DROPS.get()) return "oppencraft_airdrops.err.too_many";
        BlockPos spot = findRandomSpot(level);
        if (spot == null) return "oppencraft_airdrops.err.no_spot";
        Flight f = newFlight(level, spot, delayTicks == null ? APPROACH_TICKS : delayTicks, false, "");
        announce(level, f);
        return null;
    }

    Flight newFlight(ServerLevel level, BlockPos target, long delay, boolean flare, String caller) {
        Flight f = new Flight();
        f.id = nextFlightId++;
        f.x = target.getX() + 0.5; f.z = target.getZ() + 0.5;
        f.yaw = level.random.nextFloat() * 360F;
        f.dropTime = level.getGameTime() + delay;
        f.flare = flare; f.caller = caller;
        f.dim = level.dimension().location().toString();
        flights.add(f);
        setDirty();
        return f;
    }

    private void announce(ServerLevel level, Flight f) {
        String mode = AirdropConfig.ANNOUNCE.get();
        if ("none".equalsIgnoreCase(mode)) return;
        int x = (int) f.x, z = (int) f.z;
        Component msg;
        if ("exact".equalsIgnoreCase(mode)) {
            msg = Component.translatable("oppencraft_airdrops.announce.exact", x, z);
        } else {
            int r = AirdropConfig.ANNOUNCE_ROUNDING.get();
            msg = Component.translatable("oppencraft_airdrops.announce.approx", Math.round(x / (double) r) * r, Math.round(z / (double) r) * r, r);
        }
        for (ServerPlayer p : level.players()) p.sendSystemMessage(msg.copy().withStyle(ChatFormatting.GOLD));
    }

    int activeCount(ServerLevel level) {
        int n = flights.size();
        for (ServerLevel l : level.getServer().getAllLevels())
            for (Entity e : l.getAllEntities()) if (e instanceof SupplyCrateEntity) n++;
        return n;
    }

    private void tickFlights(ServerLevel overworld, long now) {
        for (Iterator<Flight> it = flights.iterator(); it.hasNext(); ) {
            Flight f = it.next();
            ResourceLocation dimId = ResourceLocation.tryParse(f.dim);
            ServerLevel level = dimId == null ? null : overworld.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
            if (level == null) { it.remove(); setDirty(); continue; }
            BlockPos col = BlockPos.containing(f.x, 0, f.z);
            if (!f.dropped && now >= f.dropTime - APPROACH_TICKS - 40 && now % 20 == 0) {
                // keep the drop area loaded while the plane arrives and the crate floats down
                level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(col), 2, new ChunkPos(col));
            }
            double ground = groundY(level, col);
            double y = Math.min(level.getMaxBuildHeight() - 12, ground + AirdropConfig.PLANE_HEIGHT.get());
            if (!f.dropped && now >= f.dropTime) {
                f.dropped = true;
                Vec3 p = f.pos(now, y);
                SupplyCrateEntity.drop(level, f.x, y - 3, f.z, ground, AirdropConfig.FALL_SECONDS.get() * 20, f.flare);
                level.playSound(null, BlockPos.containing(p), net.minecraft.sounds.SoundEvents.WOOL_PLACE, net.minecraft.sounds.SoundSource.AMBIENT, 6F, 0.5F);
                setDirty();
            }
            boolean visible = now >= f.dropTime - APPROACH_TICKS && now <= f.dropTime + DEPART_TICKS;
            updatePlane(level, f, visible, now, y);
            if (now > f.dropTime + DEPART_TICKS) { it.remove(); setDirty(); }
        }
    }

    private void updatePlane(ServerLevel level, Flight f, boolean visible, long now, double y) {
        UUID id = planeEntities.get(f.id);
        Entity e = id == null ? null : level.getEntity(id);
        Vec3 p = f.pos(now, y);
        BlockPos bp = BlockPos.containing(p);
        boolean here = visible && level.isLoaded(bp) && level.isPositionEntityTicking(bp);
        if (!here) {
            if (e != null) e.discard();
            planeEntities.remove(f.id);
            return;
        }
        boolean ramp = Math.abs(now - f.dropTime) < 160;
        if (e instanceof CargoPlaneEntity plane) {
            plane.setPos(p.x, p.y, p.z);
            plane.setFlight(f.yaw, (float) PLANE_SPEED, ramp);
        } else {
            CargoPlaneEntity plane = new CargoPlaneEntity(ModRegistry.CARGO_PLANE.get(), level);
            plane.flightId = f.id;
            plane.setPos(p.x, p.y, p.z);
            plane.setFlight(f.yaw, (float) PLANE_SPEED, ramp);
            level.addFreshEntity(plane);
            planeEntities.put(f.id, plane.getUUID());
        }
    }

    static double groundY(ServerLevel level, BlockPos col) {
        level.getChunk(col.getX() >> 4, col.getZ() >> 4); // load it if needed
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ());
    }

    // ------------------------------------------------------------------ choosing spots
    BlockPos findRandomSpot(ServerLevel level) {
        WorldBorder wb = level.getWorldBorder();
        double margin = AirdropConfig.WORLD_MARGIN.get();
        double minX = wb.getMinX() + margin, maxX = wb.getMaxX() - margin, minZ = wb.getMinZ() + margin, maxZ = wb.getMaxZ() - margin;
        // a vanilla-sized border is effectively infinite: stay within 10k of spawn
        BlockPos spawn = level.getSharedSpawnPos();
        minX = Math.max(minX, spawn.getX() - 10000); maxX = Math.min(maxX, spawn.getX() + 10000);
        minZ = Math.max(minZ, spawn.getZ() - 10000); maxZ = Math.min(maxZ, spawn.getZ() + 10000);
        if (maxX <= minX || maxZ <= minZ) return null;
        RandomSource r = level.random;
        int loads = 0;
        for (int i = 0; i < 400 && loads < 25; i++) {
            int x = Mth.floor(minX + r.nextDouble() * (maxX - minX));
            int z = Mth.floor(minZ + r.nextDouble() * (maxZ - minZ));
            if (nearestBase(level, x, z) < AirdropConfig.BASE_DISTANCE.get()) continue;
            loads++;
            BlockPos col = new BlockPos(x, 0, z);
            int y = (int) groundY(level, col);
            if (isGoodLanding(level, new BlockPos(x, y, z))) return new BlockPos(x, y, z);
        }
        return null;
    }

    static boolean isGoodLanding(ServerLevel level, BlockPos pos) {
        if (pos.getY() <= level.getMinBuildHeight() + 2) return false;
        BlockState below = level.getBlockState(pos.below());
        return below.getFluidState().isEmpty() && below.isSolid() && level.getFluidState(pos).isEmpty();
    }

    /** distance to the nearest active base in this dimension (Double.MAX_VALUE if none) */
    public double nearestBase(ServerLevel level, double x, double z) {
        long cutoff = System.currentTimeMillis() - AirdropConfig.BASE_ACTIVE_DAYS.get() * 86_400_000L;
        String dim = level.dimension().location().toString();
        double best = Double.MAX_VALUE;
        for (Base b : bases.values()) {
            if (!b.dim().equals(dim) || b.lastSeenMs() < cutoff) continue;
            best = Math.min(best, Math.hypot(b.pos().getX() - x, b.pos().getZ() - z));
        }
        return best;
    }

    void trackBases(ServerLevel level) {
        for (ServerPlayer p : level.players()) updateBase(p);
    }

    void updateBase(ServerPlayer p) {
        BlockPos rp = p.getRespawnPosition();
        Base old = bases.get(p.getUUID());
        if (rp == null) {
            if (old != null) bases.remove(p.getUUID());
        } else {
            bases.put(p.getUUID(), new Base(p.getGameProfile().getName(), p.getRespawnDimension().location().toString(), rp, System.currentTimeMillis()));
        }
        setDirty();
    }

    // ------------------------------------------------------------------ flare gun
    /** returns an error translation key, or null if a flare may be fired here */
    public String checkFlareSpot(ServerLevel level, ServerPlayer p) {
        if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()) return "oppencraft_airdrops.err.no_sky";
        if (!level.canSeeSky(BlockPos.containing(p.getEyePosition()).above())) return "oppencraft_airdrops.err.no_sky";
        int d = AirdropConfig.FLARE_BASE_DISTANCE.get();
        if (d > 0 && nearestBase(level, p.getX(), p.getZ()) < d) return "oppencraft_airdrops.err.near_base";
        if (activeCount(level) >= AirdropConfig.MAX_ACTIVE_DROPS.get()) return "oppencraft_airdrops.err.too_many";
        return null;
    }

    public void scheduleFlareDrop(ServerLevel level, ServerPlayer p, BlockPos at) {
        int scatter = AirdropConfig.FLARE_SCATTER.get();
        BlockPos target = at;
        for (int i = 0; i < 20; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = scatter * (0.4 + 0.6 * level.random.nextDouble());
            BlockPos c = BlockPos.containing(at.getX() + Math.cos(a) * r, 0, at.getZ() + Math.sin(a) * r);
            BlockPos g = new BlockPos(c.getX(), (int) groundY(level, c), c.getZ());
            if (isGoodLanding(level, g)) { target = g; break; }
        }
        newFlight(level, target, AirdropConfig.FLARE_DELAY_SECONDS.get() * 20L, true, p.getGameProfile().getName());
        int s = AirdropConfig.FLARE_DELAY_SECONDS.get();
        p.sendSystemMessage(Component.translatable("oppencraft_airdrops.flare.called", String.format("%d:%02d", s / 60, s % 60),
                AirdropConfig.FALL_SECONDS.get()).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ crate events
    public void onCrateLanded(ServerLevel level, SupplyCrateEntity c) {}

    public void onUnlockStarted(ServerLevel level, SupplyCrateEntity c, ServerPlayer who) {
        List<? extends String> types = AirdropConfig.NPC_FACTIONS.get();
        if (!types.isEmpty()) c.setFaction(types.get(level.random.nextInt(types.size())));
        boolean onlyActivator = "activator".equalsIgnoreCase(AirdropConfig.MARKER_VISIBILITY.get());
        if (who == null) onlyActivator = false;
        markers.put(c.getUUID(), new Marker(level.dimension().location().toString(), c.blockPosition(), c.unlockEndsAt(), onlyActivator ? who.getUUID() : null, false));
        setDirty();
        syncMarkers(level);
        Component msg = Component.translatable("oppencraft_airdrops.unlock_started", who == null ? Component.literal("An admin") : who.getDisplayName(), c.blockPosition().getX(), c.blockPosition().getZ());
        if (onlyActivator) who.sendSystemMessage(msg.copy().withStyle(ChatFormatting.RED));
        else for (ServerPlayer p : level.players()) p.sendSystemMessage(msg.copy().withStyle(ChatFormatting.RED));
    }

    public void onCrateOpened(ServerLevel level, SupplyCrateEntity c) {
        Marker m = markers.get(c.getUUID());
        if (m != null) markers.put(c.getUUID(), new Marker(m.dim(), m.pos(), m.endsAt(), m.onlyFor(), true));
        setDirty();
        syncMarkers(level);
    }

    public void onCrateGone(ServerLevel level, SupplyCrateEntity c) {
        if (markers.remove(c.getUUID()) != null) { setDirty(); syncMarkers(level); }
    }

    /** called every tick by an unlocking crate */
    public void tickWaves(ServerLevel level, SupplyCrateEntity c, long now) {
        if (!AirdropConfig.NPC_ENABLED.get()) return;
        int waves = AirdropConfig.NPC_WAVES.get();
        long total = AirdropConfig.UNLOCK_SECONDS.get() * 20L;
        long start = c.unlockEndsAt() - total;
        if (c.wavesSpawned() < waves && now - start >= c.wavesSpawned() * total / waves && now >= c.waveRetryAt()) {
            // a wave that found no spot (chunks still loading, water...) is retried every 2 s, then given up after 20 s
            boolean late = now - start - c.wavesSpawned() * total / waves > 400;
            if (spawnWave(level, c, late) || late) c.setWavesSpawned(c.wavesSpawned() + 1);
            else c.setWaveRetryAt(now + 40);
        }
        if (now % 20 == 0) steerSoldiers(level, c);
    }

    private boolean spawnWave(ServerLevel level, SupplyCrateEntity c, boolean lastTry) {
        ResourceLocation id = ResourceLocation.tryParse(c.faction());
        EntityType<?> type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null) { LOG.warn("Airdrop soldiers: unknown entity type {}", c.faction()); return true; }
        c.soldiers().removeIf(u -> { Entity e = level.getEntity(u); return e == null || !e.isAlive(); });
        int n = AirdropConfig.NPC_PER_WAVE.get();
        int min = AirdropConfig.NPC_MIN_DISTANCE.get(), max = Math.max(min, AirdropConfig.NPC_MAX_DISTANCE.get());
        RandomSource r = level.random;
        int notLoaded = 0, badGround = 0;
        List<BlockPos> best = new ArrayList<>();
        for (int attempt = 0; attempt < 40; attempt++) {
            // widen the ring after every few misses (water, cliffs...) up to 150 blocks further out
            int extra = Math.min(150, (attempt / 4) * 15);
            double a = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min) + extra;
            int cx = Mth.floor(c.getX() + Math.cos(a) * d), cz = Mth.floor(c.getZ() + Math.sin(a) * d);
            BlockPos centre = new BlockPos(cx, 0, cz);
            if (!level.isLoaded(centre) || !level.isPositionEntityTicking(centre)) { notLoaded++; continue; }
            // find standing room for the whole squad around this point; keep the best point seen
            List<BlockPos> spots = new ArrayList<>();
            for (int k = 0; k < n * 12 && spots.size() < n; k++) {
                int x = cx + r.nextInt(9) - 4, z = cz + r.nextInt(9) - 4;
                BlockPos g = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (spots.contains(g)) continue;
                if (!isGoodLanding(level, g) || !level.getBlockState(g.above()).isAir()) { badGround++; continue; }
                if (Math.hypot(x - c.getX(), z - c.getZ()) < min) continue;
                // not on a mountain or down a ravine: they must be able to walk to the crate
                if (Math.abs(g.getY() - c.getY()) > 16) { badGround++; continue; }
                spots.add(g);
            }
            if (spots.size() > best.size()) best = spots;
            if (best.size() >= n) break;
        }
        if (!best.isEmpty() && (best.size() >= n || lastTry || best.size() >= Math.max(1, n - 1))) {
            int placed = 0;
            for (BlockPos g : best) {
                Entity e = type.create(level);
                if (!(e instanceof Mob mob)) { if (e != null) e.discard(); LOG.warn("Airdrop soldiers: {} is not a mob", c.faction()); return true; }
                mob.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, r.nextFloat() * 360F, 0);
                EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(g), MobSpawnType.EVENT, null);
                level.addFreshEntityWithPassengers(mob);
                c.soldiers().add(mob.getUUID());
                placed++;
            }
            LOG.info("Airdrop at {} {}: wave {} spawned {} soldiers ({}) near {} {}", c.blockPosition().getX(), c.blockPosition().getZ(), c.wavesSpawned() + 1, placed, c.faction(), best.get(0).getX(), best.get(0).getZ());
            return true;
        }
        if (lastTry) LOG.warn("Airdrop at {} {}: gave up on soldier wave {} (unloaded {}, bad ground {})", c.blockPosition().getX(), c.blockPosition().getZ(), c.wavesSpawned() + 1, notLoaded, badGround);
        return false;
    }

    public void steerSoldiers(ServerLevel level, SupplyCrateEntity c) {
        for (UUID u : c.soldiers()) {
            if (!(level.getEntity(u) instanceof Mob m) || !m.isAlive()) continue;
            if (m.getTarget() != null && m.getTarget().isAlive()) continue;
            double d = m.distanceTo(c);
            if (d > 10 && !m.getNavigation().isDone() && level.getGameTime() % 100 >= 20) continue; // still walking its leg
            if (d > 10) {
                // walk in legs of up to 24 blocks: long paths fail past the mob's follow range
                double k = Math.min(1.0, 24.0 / d);
                double tx = m.getX() + (c.getX() - m.getX()) * k, tz = m.getZ() + (c.getZ() - m.getZ()) * k;
                int ty = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz));
                boolean ok = m.getNavigation().moveTo(tx, ty, tz, 1.25) || m.getNavigation().moveTo(c.getX(), c.getY(), c.getZ(), 1.25);
                if (!ok) m.getMoveControl().setWantedPosition(tx, ty, tz, 1.0); // no path: just head that way
            } else {
                Player p = level.getNearestPlayer(c.getX(), c.getY(), c.getZ(), 48, pl -> pl instanceof Player pp && !pp.isCreative() && !pp.isSpectator());
                if (p != null) m.setTarget(p);
            }
        }
    }

    // ------------------------------------------------------------------ minimap markers
    void syncMarkers(ServerLevel level) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) sendMarkers(p);
    }

    void sendMarkers(ServerPlayer p) {
        List<CrateMarkersPayload.Entry> list = new ArrayList<>();
        long now = p.serverLevel().getGameTime();
        for (var e : markers.entrySet()) {
            Marker mk = e.getValue();
            if (mk.onlyFor() != null && !mk.onlyFor().equals(p.getUUID())) continue;
            list.add(new CrateMarkersPayload.Entry(e.getKey().toString(), mk.dim(), mk.pos(),
                    (int) Math.max(0, (mk.endsAt() - now) / 20), mk.open()));
        }
        PacketDistributor.sendToPlayer(p, new CrateMarkersPayload(list));
    }

    // ------------------------------------------------------------------ save / load
    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
        t.putLong("NextRandom", nextRandomAt);
        t.putLong("NextFlight", nextFlightId);
        ListTag bl = new ListTag();
        for (var e : bases.entrySet()) {
            CompoundTag b = new CompoundTag();
            b.putUUID("Id", e.getKey()); b.putString("Name", e.getValue().name()); b.putString("Dim", e.getValue().dim());
            b.putLong("Pos", e.getValue().pos().asLong()); b.putLong("Seen", e.getValue().lastSeenMs());
            bl.add(b);
        }
        t.put("Bases", bl);
        ListTag fl = new ListTag();
        for (Flight f : flights) {
            CompoundTag c = new CompoundTag();
            c.putLong("Id", f.id); c.putDouble("X", f.x); c.putDouble("Z", f.z); c.putFloat("Yaw", f.yaw);
            c.putLong("Drop", f.dropTime); c.putBoolean("Dropped", f.dropped); c.putBoolean("Flare", f.flare); c.putString("Caller", f.caller); c.putString("Dim", f.dim);
            fl.add(c);
        }
        t.put("Flights", fl);
        ListTag ml = new ListTag();
        for (var e : markers.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Crate", e.getKey()); c.putString("Dim", e.getValue().dim()); c.putLong("Pos", e.getValue().pos().asLong()); c.putLong("Ends", e.getValue().endsAt());
            if (e.getValue().onlyFor() != null) c.putUUID("For", e.getValue().onlyFor());
            c.putBoolean("Open", e.getValue().open());
            ml.add(c);
        }
        t.put("Markers", ml);
        return t;
    }

    static AirdropManager load(CompoundTag t, HolderLookup.Provider reg) {
        AirdropManager m = new AirdropManager();
        m.nextRandomAt = t.getLong("NextRandom");
        m.nextFlightId = Math.max(1, t.getLong("NextFlight"));
        for (Tag x : t.getList("Bases", Tag.TAG_COMPOUND)) {
            CompoundTag b = (CompoundTag) x;
            m.bases.put(b.getUUID("Id"), new Base(b.getString("Name"), b.getString("Dim"), BlockPos.of(b.getLong("Pos")), b.getLong("Seen")));
        }
        for (Tag x : t.getList("Flights", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Flight f = new Flight();
            f.id = c.getLong("Id"); f.x = c.getDouble("X"); f.z = c.getDouble("Z"); f.yaw = c.getFloat("Yaw");
            f.dropTime = c.getLong("Drop"); f.dropped = c.getBoolean("Dropped"); f.flare = c.getBoolean("Flare"); f.caller = c.getString("Caller"); if (c.contains("Dim")) f.dim = c.getString("Dim");
            m.flights.add(f);
        }
        for (Tag x : t.getList("Markers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            m.markers.put(c.getUUID("Crate"), new Marker(c.getString("Dim"), BlockPos.of(c.getLong("Pos")), c.getLong("Ends"), c.hasUUID("For") ? c.getUUID("For") : null, c.getBoolean("Open")));
        }
        return m;
    }

    // ------------------------------------------------------------------ events
    public static final class Events {
        @SubscribeEvent
        public static void onLevelTick(LevelTickEvent.Post e) {
            if (e.getLevel() instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD) get(sl).tick(sl);
        }

        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
            if (e.getEntity() instanceof ServerPlayer p) {
                get(p.serverLevel()).updateBase(p);
                get(p.serverLevel()).sendMarkers(p);
            }
        }

        @SubscribeEvent
        public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
            if (e.getEntity() instanceof ServerPlayer p) get(p.serverLevel()).updateBase(p);
        }

        @SubscribeEvent
        public static void onSpawnSet(PlayerEvent.PlayerChangedDimensionEvent e) {
            if (e.getEntity() instanceof ServerPlayer p) get(p.serverLevel()).sendMarkers(p);
        }

        @SubscribeEvent
        public static void onCommands(RegisterCommandsEvent e) {
            AirdropCommand.register(e.getDispatcher());
        }
    }
}
