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

public final class FalloutStorm extends SavedData {
    public static final int NONE = 0, WARNING = 1, ACTIVE = 2;

    public int phase = NONE;
    public int secondsLeft = -1;
    public int nextLength;

    public static volatile float serverIntensity;

    public static final SavedData.Factory<FalloutStorm> FACTORY = new SavedData.Factory<>(FalloutStorm::new, FalloutStorm::load);

    private static FalloutStorm load(CompoundTag tag, HolderLookup.Provider p) {
        FalloutStorm s = new FalloutStorm();
        s.phase = tag.getInt("phase");
        s.secondsLeft = tag.getInt("secondsLeft");
        s.nextLength = tag.getInt("nextLength");
        if (s.phase == ACTIVE) serverIntensity = 1.0F;
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider p) {
        tag.putInt("phase", phase);
        tag.putInt("secondsLeft", secondsLeft);
        tag.putInt("nextLength", nextLength);
        return tag;
    }

    public static FalloutStorm get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "oppencraft_fallout_storm");
    }

    public static boolean busy(MinecraftServer server) {
        return get(server).phase != NONE;
    }

    public record Payload(int phase) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AtmosphereMod.MODID, "fallout_storm"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Payload::phase, Payload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void sendTo(ServerPlayer player, int phase) {
        if (player.connection.hasChannel(Payload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new Payload(phase));
        }
    }

    private static void broadcast(MinecraftServer server) {
        int ph = get(server).phase;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendTo(p, ph);
    }

    private static int minutes(RandomSource r, int min, int max) {
        return 60 * (min + r.nextInt(Math.max(1, max - min + 1)));
    }

    public static void warn(MinecraftServer server, int stormSeconds) {
        FalloutStorm s = get(server);
        s.phase = WARNING;
        s.secondsLeft = Math.max(1, AtmoConfig.FALLOUT_WARNING_SECONDS.get());
        s.nextLength = stormSeconds;
        s.setDirty();
        broadcast(server);
        Sirens.soundAll(server);
    }

    public static void start(MinecraftServer server, int seconds) {
        FalloutStorm s = get(server);
        if (AshStorm.get(server).active) AshStorm.stop(server);
        s.phase = ACTIVE;
        s.secondsLeft = seconds > 0 ? seconds
                : minutes(server.overworld().random, AtmoConfig.FALLOUT_LENGTH_MIN.get(), AtmoConfig.FALLOUT_LENGTH_MAX.get());
        s.nextLength = 0;
        s.setDirty();
        broadcast(server);
    }

    public static void stop(MinecraftServer server) {
        FalloutStorm s = get(server);
        s.phase = NONE;
        s.nextLength = 0;
        s.secondsLeft = minutes(server.overworld().random, AtmoConfig.FALLOUT_GAP_MIN.get(), AtmoConfig.FALLOUT_GAP_MAX.get());
        s.setDirty();
        broadcast(server);
    }

    public static void tick(ServerLevel overworld) {
        float target = 0.0F;
        MinecraftServer server = overworld.getServer();
        FalloutStorm s = get(server);
        if (s.phase == ACTIVE) target = 1.0F;
        float i = serverIntensity;
        if (i < target) serverIntensity = Math.min(target, i + 0.0025F);
        else if (i > target) serverIntensity = Math.max(target, i - 0.0025F);
        if (overworld.getGameTime() % 20 == 0) tickSecond(server, s);
    }

    private static void tickSecond(MinecraftServer server, FalloutStorm s) {
        if (!AtmoConfig.FALLOUT_STORMS.get()) {
            if (s.phase == NONE) return;
            stop(server);
            return;
        }
        if (s.secondsLeft < 0) {
            s.secondsLeft = minutes(server.overworld().random, AtmoConfig.FALLOUT_GAP_MIN.get(), AtmoConfig.FALLOUT_GAP_MAX.get());
            s.setDirty();
            return;
        }
        if (--s.secondsLeft <= 0) {
            switch (s.phase) {
                case NONE -> warn(server, 0);
                case WARNING -> start(server, s.nextLength);
                default -> stop(server);
            }
        } else {
            if (s.secondsLeft % 30 == 0) s.setDirty();
        }
    }
}
