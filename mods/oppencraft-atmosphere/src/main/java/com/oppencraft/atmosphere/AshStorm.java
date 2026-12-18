package com.oppencraft.atmosphere;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;

public final class AshStorm extends SavedData {
    public boolean active;
    public int secondsLeft = -1;

    public static final SavedData.Factory<AshStorm> FACTORY = new SavedData.Factory<>(AshStorm::new, AshStorm::load);

    private static AshStorm load(CompoundTag tag, HolderLookup.Provider p) {
        AshStorm s = new AshStorm();
        s.active = tag.getBoolean("active");
        s.secondsLeft = tag.getInt("secondsLeft");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider p) {
        tag.putBoolean("active", active);
        tag.putInt("secondsLeft", secondsLeft);
        return tag;
    }

    public static AshStorm get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "oppencraft_ash_storm");
    }

    public record Payload(boolean active) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AtmosphereMod.MODID, "ash_storm"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC =
                StreamCodec.composite(ByteBufCodecs.BOOL, Payload::active, Payload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void sendTo(ServerPlayer player, boolean active) {
        if (player.connection.hasChannel(Payload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new Payload(active));
        }
    }

    public static void broadcast(MinecraftServer server) {
        boolean a = get(server).active;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendTo(p, a);
    }

    private static int minutes(RandomSource r, int min, int max) {
        return 60 * (min + r.nextInt(Math.max(1, max - min + 1)));
    }

    public static void start(MinecraftServer server, int seconds) {
        AshStorm s = get(server);
        s.active = true;
        s.secondsLeft = seconds > 0 ? seconds
                : minutes(server.overworld().random, AtmoConfig.ASH_LENGTH_MIN.get(), AtmoConfig.ASH_LENGTH_MAX.get());
        s.setDirty();
        broadcast(server);
    }

    public static void stop(MinecraftServer server) {
        AshStorm s = get(server);
        s.active = false;
        s.secondsLeft = minutes(server.overworld().random, AtmoConfig.ASH_GAP_MIN.get(), AtmoConfig.ASH_GAP_MAX.get());
        s.setDirty();
        broadcast(server);
    }

    public static void tickSecond(ServerLevel overworld) {
        MinecraftServer server = overworld.getServer();
        AshStorm s = get(server);
        if (!AtmoConfig.ASH_STORMS.get()) {
            if (s.active) stop(server);
            return;
        }
        if (s.secondsLeft < 0) {
            s.secondsLeft = minutes(overworld.random, AtmoConfig.ASH_GAP_MIN.get(), AtmoConfig.ASH_GAP_MAX.get());
            s.setDirty();
            return;
        }
        if (--s.secondsLeft <= 0) {
            if (s.active) stop(server);
            else if (FalloutStorm.busy(server)) { s.secondsLeft = 300; s.setDirty(); }
            else start(server, 0);
        } else if (s.secondsLeft % 30 == 0) {
            s.setDirty();
        }
    }
}
