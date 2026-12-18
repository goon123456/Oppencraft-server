package com.oppencraft.atmosphere;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.longs.LongArrayList;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

public final class SirenTowers extends SavedData {
    public final List<String> built = new ArrayList<>();

    public static final SavedData.Factory<SirenTowers> FACTORY = new SavedData.Factory<>(SirenTowers::new, SirenTowers::load);

    private static SirenTowers load(CompoundTag tag, HolderLookup.Provider p) {
        SirenTowers s = new SirenTowers();
        CompoundTag b = tag.getCompound("built");
        s.built.addAll(b.getAllKeys());
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider p) {
        CompoundTag b = new CompoundTag();
        for (String k : built) b.putBoolean(k, true);
        tag.put("built", b);
        return tag;
    }

    public static SirenTowers get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FACTORY, "oppencraft_siren_towers");
    }

    private static int[] parse(String line) {
        try {
            String[] p = line.split(",");
            return new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())};
        } catch (Exception e) {
            return null;
        }
    }

    public static LongArrayList unbuilt(ServerLevel overworld) {
        LongArrayList out = new LongArrayList();
        SirenTowers s = get(overworld);
        for (String line : AtmoConfig.SIREN_TOWERS.get()) {
            int[] xz = parse(line);
            if (xz != null && !s.built.contains(key(xz))) out.add(BlockPos.asLong(xz[0], 90, xz[1]));
        }
        return out;
    }

    private static String key(int[] xz) {
        return xz[0] + "," + xz[1];
    }

    private static final int SEARCH = 48;

    public static void tick(ServerLevel level) {
        SirenTowers s = get(level);
        for (String line : AtmoConfig.SIREN_TOWERS.get()) {
            int[] xz = parse(line);
            if (xz == null || s.built.contains(key(xz))) continue;
            int r = SEARCH + 4;
            if (!level.hasChunksAt(xz[0] - r, xz[1] - r, xz[0] + r, xz[1] + r)) continue;
            BlockPos spot = findSpot(level, xz[0], xz[1]);
            if (spot == null) {
                AtmosphereMod.LOG.warn("No clear spot for a siren tower near {} {}; skipping it", xz[0], xz[1]);
            } else {
                build(level, spot, RandomSource.create(spot.asLong()));
                AtmosphereMod.LOG.info("Built siren tower at {}", spot.toShortString());
            }
            s.built.add(key(xz));
            s.setDirty();
        }
    }

    private static boolean natural(BlockState st) {
        return st.is(BlockTags.DIRT) || st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.SNOW) || st.is(BlockTags.BASE_STONE_OVERWORLD)
                || st.is(Blocks.GRAVEL) || st.is(BlockTags.SAND) || st.is(Blocks.PACKED_ICE) || st.is(Blocks.CLAY)
                || st.is(Blocks.COARSE_DIRT) || st.is(Blocks.MUD);
    }

    private static int ground(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
        BlockState st = level.getBlockState(p);
        if (st.is(Blocks.SNOW)) { p.move(Direction.DOWN); st = level.getBlockState(p); top--; }
        if (!natural(st) || !st.getFluidState().isEmpty()) return Integer.MIN_VALUE;
        for (int y = top + 1; y <= top + 14; y++) {
            BlockState a = level.getBlockState(p.set(x, y, z));
            if (!(a.isAir() || a.is(Blocks.SNOW) || (a.canBeReplaced() && a.getFluidState().isEmpty()))) return Integer.MIN_VALUE;
        }
        return top;
    }

    private static BlockPos findSpot(ServerLevel level, int cx, int cz) {
        BlockPos best = null;
        int bestD = Integer.MAX_VALUE;
        for (int dx = -SEARCH; dx <= SEARCH; dx++) {
            for (int dz = -SEARCH; dz <= SEARCH; dz++) {
                int d = dx * dx + dz * dz;
                if (d > SEARCH * SEARCH || d >= bestD) continue;
                int x = cx + dx, z = cz + dz;
                int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                boolean ok = true;
                for (int ox = -2; ox <= 2 && ok; ox++) {
                    for (int oz = -2; oz <= 2; oz++) {
                        int g = ground(level, x + ox, z + oz);
                        if (g == Integer.MIN_VALUE) { ok = false; break; }
                        lo = Math.min(lo, g);
                        hi = Math.max(hi, g);
                    }
                }
                if (!ok || hi - lo > 1) continue;
                best = new BlockPos(x, hi, z);
                bestD = d;
            }
        }
        return best;
    }

    private static void put(ServerLevel level, List<BlockPos> placed, BlockPos p, BlockState s) {
        level.setBlock(p, s, Block.UPDATE_CLIENTS);
        placed.add(p.immutable());
    }

    public static void build(ServerLevel level, BlockPos ground, RandomSource rnd) {
        List<BlockPos> placed = new ArrayList<>();
        int gx = ground.getX(), gy = ground.getY(), gz = ground.getZ();
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                for (int y = gy - 1; y <= gy + 14; y++) {
                    BlockPos p = new BlockPos(gx + dx, y, gz + dz);
                    if (y > gy && !level.getBlockState(p).isAir()) put(level, placed, p, Blocks.AIR.defaultBlockState());
                }
        BlockState[] pad = {Blocks.POLISHED_ANDESITE.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(),
                Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()};
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                BlockState st = dx == 0 && dz == 0 ? pad[0] : pad[1 + rnd.nextInt(3)];
                put(level, placed, new BlockPos(gx + dx, gy, gz + dz), st);
                for (int y = gy - 1; y >= gy - 4; y--) {
                    BlockPos p = new BlockPos(gx + dx, y, gz + dz);
                    if (level.getBlockState(p).isSolidRender(level, p)) break;
                    put(level, placed, p, Blocks.ANDESITE.defaultBlockState());
                }
            }
        if (rnd.nextBoolean()) put(level, placed, new BlockPos(gx + 1, gy, gz + 1), Blocks.ANDESITE_SLAB.defaultBlockState());
        put(level, placed, new BlockPos(gx, gy + 1, gz), Blocks.POLISHED_ANDESITE.defaultBlockState());
        for (int y = gy + 2; y <= gy + 9; y++) put(level, placed, new BlockPos(gx, y, gz), Blocks.ANDESITE_WALL.defaultBlockState());
        put(level, placed, new BlockPos(gx + 1, gy + 1, gz), Blocks.DROPPER.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
        put(level, placed, new BlockPos(gx + 1, gy + 2, gz), Blocks.IRON_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.HALF, Half.BOTTOM).setValue(TrapDoorBlock.FACING, Direction.EAST));
        BlockPos signPos = new BlockPos(gx + 1, gy + 1, gz + 1);
        put(level, placed, signPos, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        if (level.getBlockEntity(signPos) instanceof SignBlockEntity sign) {
            SignText t = new SignText()
                    .setMessage(0, Component.literal("ГРАЖДАНСКАЯ"))
                    .setMessage(1, Component.literal("ОБОРОНА"))
                    .setMessage(2, Component.literal("☢"))
                    .setMessage(3, Component.literal("CIVIL DEFENCE"));
            sign.setText(t, true);
            sign.setWaxed(true);
            sign.setChanged();
        }
        for (int y = gy + 3; y <= gy + 9; y++) put(level, placed, new BlockPos(gx, y, gz - 1), y == gy + 9
                ? Blocks.IRON_BARS.defaultBlockState() : Blocks.CHAIN.defaultBlockState());
        int py = gy + 10;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                put(level, placed, new BlockPos(gx + dx, py, gz + dz), Blocks.IRON_TRAPDOOR.defaultBlockState()
                        .setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.FACING, Direction.NORTH));
                if (dx != 0 && dz != 0 && rnd.nextInt(4) != 0)
                    put(level, placed, new BlockPos(gx + dx, py + 1, gz + dz), Blocks.IRON_BARS.defaultBlockState());
            }
        put(level, placed, new BlockPos(gx, py - 1, gz + 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        BlockPos siren = new BlockPos(gx, py + 1, gz);
        put(level, placed, siren, ModRegistry.SIREN.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        for (BlockPos p : placed) {
            BlockState st = level.getBlockState(p);
            BlockState fixed = Block.updateFromNeighbourShapes(st, level, p);
            if (fixed != st) level.setBlock(p, fixed, Block.UPDATE_CLIENTS);
        }
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && rnd.nextInt(3) != 0) continue;
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(gx + dx, 0, gz + dz));
                if (top.getY() <= gy + 2 && level.getBlockState(top).isAir()
                        && Blocks.SNOW.defaultBlockState().canSurvive(level, top)) {
                    level.setBlock(top, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        Sirens.add(level, siren);
    }
}
