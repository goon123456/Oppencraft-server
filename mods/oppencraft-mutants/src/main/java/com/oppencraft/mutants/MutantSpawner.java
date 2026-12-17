package com.oppencraft.mutants;

import com.oppencraft.mutants.entity.Mutant;
import com.oppencraft.mutants.entity.TwoHead;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Spawns packs near players; chance, pack size and the mix of animals all rise with "heat" (closeness to Ground Zero / craters). */
public final class MutantSpawner {
    private MutantSpawner() {}

    public enum Kind { ASH_HOUND, TUSKER, ROT_ELK, CARRION_CROW, TWO_HEAD }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (!MutantConfig.SPAWN_ENABLED.get()) return;
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null || level.getDifficulty() == Difficulty.PEACEFUL) return;
        int every = MutantConfig.CHECK_SECONDS.get() * 20;
        List<ServerPlayer> players = level.players();
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer p = players.get(i);
            if ((server.getTickCount() + p.getId() * 37) % every != 0) continue;
            if (p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
            attempt(level, p, players);
        }
    }

    public static double chance(ServerLevel level, double x, double z) {
        double h = MutantConfig.heat(x, z);
        double c = Mth.lerp(h * h * 0.6 + h * 0.4, MutantConfig.CHANCE_FAR.get(), MutantConfig.CHANCE_GZ.get());
        if (level.isNight()) c *= MutantConfig.NIGHT_MULT.get();
        return Math.min(1.0, c);
    }

    public static int cap(double heat) {
        return (int) Math.round(Mth.lerp(heat, MutantConfig.CAP_FAR.get(), MutantConfig.CAP_GZ.get()));
    }

    private static void attempt(ServerLevel level, ServerPlayer p, List<ServerPlayer> players) {
        RandomSource rnd = level.random;
        double heat = MutantConfig.heat(p.getX(), p.getZ());
        if (rnd.nextDouble() >= chance(level, p.getX(), p.getZ())) return;
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ());
        if (p.getY() < surface - 12) return;      // deep in a bunker or cave: leave them alone
        int near = level.getEntitiesOfClass(Mutant.class, new AABB(p.blockPosition()).inflate(72, 128, 72)).size();
        if (near >= cap(heat)) return;
        Kind kind = pick(level, p, heat, rnd);
        for (int tries = 0; tries < 8; tries++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double r = Mth.lerp(rnd.nextDouble(), MutantConfig.MIN_DIST.get(), Math.max(MutantConfig.MIN_DIST.get(), MutantConfig.MAX_DIST.get()));
            int x = Mth.floor(p.getX() + Math.cos(a) * r), z = Mth.floor(p.getZ() + Math.sin(a) * r);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            if (!clearOfPlayers(x, z, players)) continue;
            int n = packSize(kind, heat, rnd);
            if (spawnPack(level, kind, x, z, n, MobSpawnType.NATURAL) > 0) return;
        }
    }

    private static boolean clearOfPlayers(int x, int z, List<ServerPlayer> players) {
        int min = MutantConfig.MIN_DIST.get() - 6, base = MutantConfig.BASE_DISTANCE.get();
        for (ServerPlayer o : players) {
            double dx = o.getX() - x, dz = o.getZ() - z;
            if (dx * dx + dz * dz < (double) min * min) return false;
            BlockPos rp = o.getRespawnPosition();
            if (rp != null && base > 0 && o.getRespawnDimension() == Level.OVERWORLD) {
                double bx = rp.getX() - x, bz = rp.getZ() - z;
                if (bx * bx + bz * bz < (double) base * base) return false;
            }
        }
        return true;
    }

    private static Kind pick(ServerLevel level, ServerPlayer p, double heat, RandomSource rnd) {
        double hound = 5, elk = 3.0 - 1.5 * heat, tusker = 1 + 4 * heat, crow = 1.5 + 3 * heat, bear = 0;
        if (MutantConfig.distToGroundZero(p.getX(), p.getZ()) < MutantConfig.BOSS_RING.get()
                && level.getEntitiesOfClass(TwoHead.class, new AABB(p.blockPosition()).inflate(160, 256, 160)).isEmpty()) bear = 0.9;
        double roll = rnd.nextDouble() * (hound + elk + tusker + crow + bear);
        if ((roll -= hound) < 0) return Kind.ASH_HOUND;
        if ((roll -= elk) < 0) return Kind.ROT_ELK;
        if ((roll -= tusker) < 0) return Kind.TUSKER;
        if ((roll -= crow) < 0) return Kind.CARRION_CROW;
        return Kind.TWO_HEAD;
    }

    private static int packSize(Kind k, double heat, RandomSource rnd) {
        return switch (k) {
            case ASH_HOUND -> heat < 0.2 ? 2 + rnd.nextInt(2) : 3 + rnd.nextInt(3);
            case TUSKER -> 1 + (rnd.nextDouble() < heat ? 1 : 0);
            case ROT_ELK -> 1 + rnd.nextInt(2);
            case CARRION_CROW -> 3 + rnd.nextInt(heat < 0.3 ? 2 : 4);
            case TWO_HEAD -> 1;
        };
    }

    public static EntityType<? extends Mutant> type(Kind k) {
        return switch (k) {
            case ASH_HOUND -> ModRegistry.ASH_HOUND.get();
            case TUSKER -> ModRegistry.TUSKER.get();
            case ROT_ELK -> ModRegistry.ROT_ELK.get();
            case CARRION_CROW -> ModRegistry.CARRION_CROW.get();
            case TWO_HEAD -> ModRegistry.TWO_HEAD.get();
        };
    }

    /** puts up to n animals on the surface around x,z; returns how many it placed */
    public static int spawnPack(ServerLevel level, Kind kind, int x, int z, int n, MobSpawnType reason) {
        RandomSource rnd = level.random;
        List<Mutant> made = new ArrayList<>();
        for (int i = 0; i < n * 4 && made.size() < n; i++) {
            int sx = x + (i == 0 ? 0 : rnd.nextInt(9) - 4), sz = z + (i == 0 ? 0 : rnd.nextInt(9) - 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
            BlockPos pos = new BlockPos(sx, y, sz);
            BlockState below = level.getBlockState(pos.below());
            if (!below.getFluidState().isEmpty() || !below.isSolid()) continue;
            Mutant m = type(kind).create(level);
            if (m == null) return 0;
            double yy = y + (kind == Kind.CARRION_CROW ? 9 + rnd.nextInt(5) : 0);
            m.moveTo(sx + 0.5, yy, sz + 0.5, rnd.nextFloat() * 360F, 0);
            if (!level.noCollision(m)) { m.discard(); continue; }
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
            level.addFreshEntity(m);
            made.add(m);
        }
        return made.size();
    }
}
