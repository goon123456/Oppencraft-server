package com.oppencraft.anticheat.xray;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.AntiCheat;

/**
 * Anti x-ray, done on the server so it works against every x-ray mod, resource pack and freecam.
 *
 * 1) Ores (and a few extra blocks) that are completely buried are sent as plain stone.
 *    As soon as a block next to them opens up, the real block is sent.
 * 2) Base blocks (anything with stored data: chests, barrels, furnaces, beds, Create machines...)
 *    that have something above them are only sent to a player who is within baseRevealDistance.
 *    Further away they look like air or stone, and their contents are not sent at all.
 */
public final class AntiXray {
    private AntiXray() {}

    private static final Set<Block> HIDE_WHEN_BURIED = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private static final Set<Block> NEVER = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private static volatile boolean ready;

    /** The player a chunk packet is being built for (set around PlayerChunkSender.sendChunk). */
    public static final ThreadLocal<ServerPlayer> VIEWER = new ThreadLocal<>();

    /** Per player: chunk -> positions of base blocks that player has NOT been shown yet. */
    private static final Map<UUID, Long2ObjectOpenHashMap<LongOpenHashSet>> HIDDEN = new ConcurrentHashMap<>();

    /** Data computed once per chunk packet. */
    public static final class Ctx {
        public final LevelChunk chunk;
        public final LevelChunkSection[] sections;
        public final LongOpenHashSet hiddenBlockEntities;
        public Ctx(LevelChunk chunk, LevelChunkSection[] sections, LongOpenHashSet hidden) {
            this.chunk = chunk; this.sections = sections; this.hiddenBlockEntities = hidden;
        }
    }

    public static final ThreadLocal<Ctx> CTX = new ThreadLocal<>();

    // ------------------------------------------------------------------ setup

    /** Rebuild block lists (server start and every /reload, because tags can change). */
    public static void rebuild() {
        HIDE_WHEN_BURIED.clear();
        NEVER.clear();
        try {
            for (String id : ACConfig.XRAY_NEVER_HIDE.get()) block(id, NEVER);
            if (ACConfig.XRAY_HIDE_ORES.get()) {
                for (var h : BuiltInRegistries.BLOCK.getTagOrEmpty(Tags.Blocks.ORES)) HIDE_WHEN_BURIED.add(h.value());
                HIDE_WHEN_BURIED.add(Blocks.ANCIENT_DEBRIS);
            }
            for (String id : ACConfig.XRAY_EXTRA_BLOCKS.get()) block(id, HIDE_WHEN_BURIED);
            HIDE_WHEN_BURIED.removeAll(NEVER);
            ready = true;
            AntiCheat.LOG.info("Anti x-ray: hiding {} block types when buried, base hiding {}", HIDE_WHEN_BURIED.size(),
                    ACConfig.XRAY_HIDE_BASES.get() ? "on (" + ACConfig.XRAY_BASE_REVEAL.get() + " blocks)" : "off");
        } catch (IllegalStateException notLoaded) {
            ready = false;
        }
    }

    private static void block(String id, Set<Block> into) {
        ResourceLocation rl = ResourceLocation.tryParse(id.trim());
        if (rl != null && BuiltInRegistries.BLOCK.containsKey(rl)) into.add(BuiltInRegistries.BLOCK.get(rl));
    }

    public static boolean active() {
        return ready && ACConfig.ENABLED.get() && ACConfig.XRAY_ENABLED.get();
    }

    static boolean isOre(BlockState s) { return HIDE_WHEN_BURIED.contains(s.getBlock()); }

    public static boolean isBase(BlockState s) {
        return s.hasBlockEntity() && !NEVER.contains(s.getBlock()) && !HIDE_WHEN_BURIED.contains(s.getBlock());
    }

    private static boolean wantsBases() { return ACConfig.XRAY_HIDE_BASES.get(); }

    // ------------------------------------------------------------------ chunk packets

    /** Builds the sections a client should see. Never changes the real world. */
    public static Ctx compute(LevelChunk chunk) {
        LevelChunkSection[] real = chunk.getSections();
        LevelChunkSection[] out = real.clone();
        LongOpenHashSet hiddenBE = new LongOpenHashSet();
        if (!active() || !(chunk.getLevel() instanceof ServerLevel level)) return new Ctx(chunk, out, hiddenBE);
        ServerPlayer viewer = VIEWER.get();
        boolean bases = wantsBases();
        int reveal = ACConfig.XRAY_BASE_REVEAL.get();
        double revealSq = (double) reveal * reveal;
        boolean mainThread = level.getServer().isSameThread();
        int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
        BlockState fakeStone = fakeFor(level, 64), fakeDeep = fakeFor(level, -1);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        LongOpenHashSet newlyHidden = viewer != null ? new LongOpenHashSet() : null;

        for (int i = 0; i < real.length; i++) {
            LevelChunkSection sec = real[i];
            if (sec == null || sec.hasOnlyAir()) continue;
            if (!sec.maybeHas(s -> isOre(s) || bases && isBase(s))) continue;
            int sy = chunk.getSectionYFromSectionIndex(i) << 4;
            PalettedContainer<BlockState> copy = null;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState s = sec.getBlockState(x, y, z);
                if (s.isAir()) continue;
                int wx = baseX + x, wy = sy + y, wz = baseZ + z;
                BlockState fake = null;
                if (isOre(s)) {
                    if (buried(level, chunk, m, wx, wy, wz, mainThread)) fake = wy < 0 ? fakeDeep : fakeStone;
                } else if (bases && isBase(s)) {
                    boolean covered = wy < chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                    boolean far = viewer == null || viewer.distanceToSqr(wx + 0.5, wy + 0.5, wz + 0.5) > revealSq;
                    if (covered && far) {
                        fake = openNeighbour(level, chunk, m, wx, wy, wz, mainThread) ? Blocks.AIR.defaultBlockState()
                                : (wy < 0 ? fakeDeep : fakeStone);
                        long key = BlockPos.asLong(wx, wy, wz);
                        hiddenBE.add(key);
                        if (newlyHidden != null) newlyHidden.add(key);
                    }
                }
                if (fake != null) {
                    if (copy == null) copy = sec.getStates().copy();
                    copy.getAndSetUnchecked(x, y, z, fake);
                }
            }
            if (copy != null) out[i] = new LevelChunkSection(copy, sec.getBiomes());
        }
        if (viewer != null) {
            var map = HIDDEN.computeIfAbsent(viewer.getUUID(), u -> new Long2ObjectOpenHashMap<>());
            synchronized (map) {
                if (newlyHidden.isEmpty()) map.remove(chunk.getPos().toLong());
                else map.put(chunk.getPos().toLong(), newlyHidden);
            }
        }
        return new Ctx(chunk, out, hiddenBE);
    }

    private static BlockState fakeFor(Level level, int y) {
        if (level.dimension() == Level.NETHER) return Blocks.NETHERRACK.defaultBlockState();
        if (level.dimension() == Level.END) return Blocks.END_STONE.defaultBlockState();
        return y < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
    }

    /** True when all six neighbours hide the block from view. */
    private static boolean buried(ServerLevel level, LevelChunk chunk, BlockPos.MutableBlockPos m, int x, int y, int z, boolean main) {
        for (Direction d : Direction.values()) {
            BlockState n = neighbour(level, chunk, m, x + d.getStepX(), y + d.getStepY(), z + d.getStepZ(), main);
            if (n == null) continue;                 // unknown (unloaded chunk / below world): assume solid
            if (!n.canOcclude() && !isOre(n)) return false;
        }
        return true;
    }

    private static boolean openNeighbour(ServerLevel level, LevelChunk chunk, BlockPos.MutableBlockPos m, int x, int y, int z, boolean main) {
        for (Direction d : Direction.values()) {
            BlockState n = neighbour(level, chunk, m, x + d.getStepX(), y + d.getStepY(), z + d.getStepZ(), main);
            if (n != null && n.isAir()) return true;
        }
        return false;
    }

    private static BlockState neighbour(ServerLevel level, LevelChunk chunk, BlockPos.MutableBlockPos m, int x, int y, int z, boolean main) {
        if (y < level.getMinBuildHeight()) return null;
        if (y >= level.getMaxBuildHeight()) return Blocks.AIR.defaultBlockState();
        m.set(x, y, z);
        if ((x >> 4) == chunk.getPos().x && (z >> 4) == chunk.getPos().z) return chunk.getBlockState(m);
        if (!main) return null;
        LevelChunk other = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return other == null ? null : other.getBlockState(m);
    }

    // ------------------------------------------------------------------ live updates

    /** A block changed in the world: show players any buried ore it just uncovered. */
    public static void onBlockChanged(ServerLevel level, BlockPos pos, BlockState newState) {
        if (!active() || newState.canOcclude()) return;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (isOre(level.getBlockState(n))) level.getChunkSource().blockChanged(n);
        }
    }

    /** For single block updates: if a buried ore is being sent, send the fake instead. */
    public static BlockState fakeIfBuriedOre(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isOre(state)) return null;
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        if (!buried(level, chunk, m, pos.getX(), pos.getY(), pos.getZ(), level.getServer().isSameThread())) return null;
        return fakeFor(level, pos.getY());
    }

    /** Is this position currently hidden from this player? Used to filter block update packets. */
    public static boolean hiddenFor(ServerPlayer p, BlockPos pos) {
        var map = HIDDEN.get(p.getUUID());
        if (map == null) return false;
        synchronized (map) {
            LongOpenHashSet set = map.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
            return set != null && set.contains(pos.asLong());
        }
    }

    /** The real block changed so it no longer needs hiding (e.g. chest broken). */
    public static void unhide(ServerPlayer p, BlockPos pos) {
        var map = HIDDEN.get(p.getUUID());
        if (map == null) return;
        synchronized (map) {
            LongOpenHashSet set = map.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
            if (set != null) set.remove(pos.asLong());
        }
    }

    /** Every half second: send the real base blocks the player has come close to. */
    public static void revealNearby(ServerPlayer p) {
        var map = HIDDEN.get(p.getUUID());
        if (map == null || map.isEmpty()) return;
        ServerLevel level = p.serverLevel();
        int reveal = ACConfig.XRAY_BASE_REVEAL.get();
        double revealSq = (double) reveal * reveal;
        int r = (reveal >> 4) + 1;
        int pcx = p.blockPosition().getX() >> 4, pcz = p.blockPosition().getZ() >> 4;
        Map<BlockPos, BlockEntity> toSend = new HashMap<>();
        synchronized (map) {
            for (int cx = pcx - r; cx <= pcx + r; cx++) for (int cz = pcz - r; cz <= pcz + r; cz++) {
                LongOpenHashSet set = map.get(ChunkPos.asLong(cx, cz));
                if (set == null || set.isEmpty()) continue;
                for (LongIterator it = set.iterator(); it.hasNext(); ) {
                    long key = it.nextLong();
                    BlockPos pos = BlockPos.of(key);
                    if (p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= revealSq) {
                        it.remove();
                        toSend.put(pos, level.getBlockEntity(pos));
                    }
                }
            }
        }
        for (var e : toSend.entrySet()) {
            p.connection.send(new ClientboundBlockUpdatePacket(level, e.getKey()));
            BlockEntity be = e.getValue();
            if (be != null) {
                var pkt = be.getUpdatePacket();
                if (pkt != null) p.connection.send(pkt);
            }
        }
    }

    public static void forgetChunk(ServerPlayer p, ChunkPos pos) {
        var map = HIDDEN.get(p.getUUID());
        if (map != null) synchronized (map) { map.remove(pos.toLong()); }
    }

    public static void forgetPlayer(UUID id) { HIDDEN.remove(id); }

    public static void forgetAll(ServerPlayer p) {
        var map = HIDDEN.get(p.getUUID());
        if (map != null) synchronized (map) { map.clear(); }
    }
}
