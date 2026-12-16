package com.oppencraft.anticheat.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.xray.AntiXray;

/** Chunk packets carry the x-ray-safe copy of each section instead of the real one. */
@Mixin(ClientboundLevelChunkPacketData.class)
public abstract class ChunkPacketDataMixin {

    private static AntiXray.Ctx oac$ctx(LevelChunk chunk) {
        AntiXray.Ctx ctx = AntiXray.CTX.get();
        if (ctx != null && ctx.chunk == chunk) return ctx;
        try {
            ctx = AntiXray.compute(chunk);
        } catch (Throwable t) {
            AntiCheat.oops(t);
            ctx = new AntiXray.Ctx(chunk, chunk.getSections(), new it.unimi.dsi.fastutil.longs.LongOpenHashSet());
        }
        AntiXray.CTX.set(ctx);
        return ctx;
    }

    @Inject(method = "calculateChunkSize", at = @At("HEAD"), cancellable = true)
    private static void oac$size(LevelChunk chunk, CallbackInfoReturnable<Integer> cir) {
        int size = 0;
        for (LevelChunkSection s : oac$ctx(chunk).sections) size += s.getSerializedSize();
        cir.setReturnValue(size);
    }

    @Inject(method = "extractChunkData", at = @At("HEAD"), cancellable = true)
    private static void oac$write(FriendlyByteBuf buf, LevelChunk chunk, CallbackInfo ci) {
        for (LevelChunkSection s : oac$ctx(chunk).sections) s.write(buf);
        ci.cancel();
    }

    @Redirect(method = "<init>(Lnet/minecraft/world/level/chunk/LevelChunk;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;getBlockEntities()Ljava/util/Map;"))
    private Map<BlockPos, BlockEntity> oac$blockEntities(LevelChunk chunk) {
        Map<BlockPos, BlockEntity> all = chunk.getBlockEntities();
        AntiXray.Ctx ctx = AntiXray.CTX.get();
        if (ctx == null || ctx.chunk != chunk || ctx.hiddenBlockEntities.isEmpty()) return all;
        Map<BlockPos, BlockEntity> out = new java.util.HashMap<>(all);
        out.keySet().removeIf(p -> ctx.hiddenBlockEntities.contains(p.asLong()));
        return out;
    }

    @Inject(method = "<init>(Lnet/minecraft/world/level/chunk/LevelChunk;)V", at = @At("RETURN"))
    private void oac$done(LevelChunk chunk, CallbackInfo ci) {
        AntiXray.CTX.remove();
    }
}
