package com.oppencraft.anticheat.admin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import com.oppencraft.anticheat.AntiCheat;

/**
 * The link to the small "Oppencraft Guard" client mod in the modpack. Both channels are REQUIRED,
 * so NeoForge refuses players whose game does not have that mod. All messages are small JSON texts.
 * The client mod only shows things; every decision is made here on the server.
 */
public final class GuardNet {
    public static final String PROTOCOL = "1";
    private static final StreamCodec<ByteBuf, String> BIG_STRING = ByteBufCodecs.stringUtf8(1 << 20);

    public record ToServer(String json) implements CustomPacketPayload {
        public static final Type<ToServer> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("oppencraft_guard", "c2s"));
        public static final StreamCodec<ByteBuf, ToServer> CODEC = BIG_STRING.map(ToServer::new, ToServer::json);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ToClient(String json) implements CustomPacketPayload {
        public static final Type<ToClient> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("oppencraft_guard", "s2c"));
        public static final StreamCodec<ByteBuf, ToClient> CODEC = BIG_STRING.map(ToClient::new, ToClient::json);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private GuardNet() {}

    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar(PROTOCOL);   // not optional: clients without the Guard mod cannot join
        // test servers only (java -Doppencraft.guardOptional=true): let plain test bots in
        if (Boolean.getBoolean("oppencraft.guardOptional")) r = r.optional();
        r.playToServer(ToServer.TYPE, ToServer.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            try {
                JsonObject o = JsonParser.parseString(msg.json()).getAsJsonObject();
                AdminService.handle(p, o);
            } catch (Exception ex) {
                AntiCheat.LOG.warn("Bad Guard message from {}: {}", p.getGameProfile().getName(), ex.toString());
            }
        }));
        r.playToClient(ToClient.TYPE, ToClient.CODEC, (msg, ctx) -> {});
    }

    public static void send(ServerPlayer p, JsonObject o) {
        PacketDistributor.sendToPlayer(p, new ToClient(o.toString()));
    }
}
