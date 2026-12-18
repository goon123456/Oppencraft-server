package com.oppencraft.cold;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ColdPayload(float body, float feels, float change, float wet, boolean active) implements CustomPacketPayload {
    public static final Type<ColdPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ColdMod.MODID, "body_temp"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ColdPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeFloat(p.body);
                buf.writeFloat(p.feels);
                buf.writeFloat(p.change);
                buf.writeFloat(p.wet);
                buf.writeBoolean(p.active);
            },
            buf -> new ColdPayload(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static volatile ColdPayload latest;

    public static void handle(ColdPayload p, IPayloadContext ctx) {
        latest = p;
    }
}
