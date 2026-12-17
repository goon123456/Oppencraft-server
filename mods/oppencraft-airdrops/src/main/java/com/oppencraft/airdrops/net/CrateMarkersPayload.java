package com.oppencraft.airdrops.net;

import com.oppencraft.airdrops.AirdropsMod;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> client: the crates that should be shown on the minimap. */
public record CrateMarkersPayload(List<Entry> entries) implements CustomPacketPayload {
    public record Entry(String id, String dim, BlockPos pos, int secondsLeft, boolean open) {
        static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Entry::id, ByteBufCodecs.STRING_UTF8, Entry::dim, BlockPos.STREAM_CODEC, Entry::pos,
                ByteBufCodecs.VAR_INT, Entry::secondsLeft, ByteBufCodecs.BOOL, Entry::open, Entry::new);
    }

    public static final Type<CrateMarkersPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "crate_markers"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CrateMarkersPayload> CODEC =
            Entry.CODEC.apply(ByteBufCodecs.list()).map(CrateMarkersPayload::new, CrateMarkersPayload::entries);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CrateMarkersPayload p, IPayloadContext ctx) {
        if (FMLEnvironment.dist.isClient()) ctx.enqueueWork(() -> com.oppencraft.airdrops.client.ClientMarkers.set(p.entries()));
    }
}
