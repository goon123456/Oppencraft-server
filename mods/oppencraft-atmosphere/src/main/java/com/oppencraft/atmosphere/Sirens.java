package com.oppencraft.atmosphere;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;

public final class Sirens extends SavedData {
    public final LongLinkedOpenHashSet positions = new LongLinkedOpenHashSet();

    public static final SavedData.Factory<Sirens> FACTORY = new SavedData.Factory<>(Sirens::new, Sirens::load);

    private static Sirens load(CompoundTag tag, HolderLookup.Provider p) {
        Sirens s = new Sirens();
        for (long l : tag.getLongArray("positions")) s.positions.add(l);
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider p) {
        tag.putLongArray("positions", positions.toLongArray());
        return tag;
    }

    public static Sirens get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "oppencraft_sirens");
    }

    public static void add(ServerLevel level, BlockPos pos) {
        if (level != level.getServer().overworld()) return;
        Sirens s = get(level.getServer());
        if (s.positions.add(pos.asLong())) s.setDirty();
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        if (level != level.getServer().overworld()) return;
        Sirens s = get(level.getServer());
        if (s.positions.remove(pos.asLong())) s.setDirty();
    }

    public static int soundAll(MinecraftServer server) {
        ServerLevel level = server.overworld();
        float volume = AtmoConfig.SIREN_RANGE.get() / 16.0F;
        Sirens s = get(server);
        it.unimi.dsi.fastutil.longs.LongArrayList all = new it.unimi.dsi.fastutil.longs.LongArrayList(s.positions);
        all.addAll(SirenTowers.unbuilt(level));
        for (long l : all) {
            BlockPos p = BlockPos.of(l);
            level.playSound(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, ModRegistry.SIREN_SOUND.get(),
                    SoundSource.BLOCKS, volume, 1.0F);
        }
        return all.size();
    }
}
