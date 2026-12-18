package com.oppencraft.atmosphere.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

final class SnowRenderer {
    private SnowRenderer() {}

    private static final ResourceLocation RAIN = ResourceLocation.withDefaultNamespace("textures/environment/rain.png");
    private static final ResourceLocation SNOW = ResourceLocation.withDefaultNamespace("textures/environment/snow.png");
    private static final ResourceLocation ASH = ResourceLocation.fromNamespaceAndPath("oppencraft_atmosphere", "textures/environment/ash.png");
    private static final ResourceLocation FALLOUT = ResourceLocation.fromNamespaceAndPath("oppencraft_atmosphere", "textures/environment/fallout.png");
    private static final float[] SIZE_X = new float[1024];
    private static final float[] SIZE_Z = new float[1024];

    static {
        for (int i = 0; i < 32; i++) {
            for (int j = 0; j < 32; j++) {
                float f = j - 16, f1 = i - 16;
                float f2 = Mth.sqrt(f * f + f1 * f1);
                SIZE_X[i << 5 | j] = -f1 / f2;
                SIZE_Z[i << 5 | j] = f / f2;
            }
        }
    }

    static void render(ClientLevel level, int ticks, float pt, LightTexture lightTexture, double camX, double camY, double camZ) {
        float fo = com.oppencraft.atmosphere.FalloutClientState.get(pt);
        float ash = com.oppencraft.atmosphere.AshClientState.get(pt) * (1.0F - fo);
        float rain = level.getRainLevel(pt);
        float other = Math.max(ash, fo);
        float ashAmount = Math.max(rain, ash) * ash;
        float falloutAmount = Math.max(rain, fo) * fo;
        if (rain * (1.0F - other) > 0.0F) pass(level, ticks, pt, lightTexture, camX, camY, camZ, rain * (1.0F - other), 0);
        if (ashAmount > 0.0F) pass(level, ticks, pt, lightTexture, camX, camY, camZ, Math.min(1.0F, ashAmount * 1.15F), 1);
        if (falloutAmount > 0.0F) pass(level, ticks, pt, lightTexture, camX, camY, camZ, Math.min(1.0F, falloutAmount * 1.2F), 2);
    }

    private static void pass(ClientLevel level, int ticks, float pt, LightTexture lightTexture, double camX, double camY, double camZ,
                             float rain, int kind) {
        boolean ashPass = kind != 0;
        lightTexture.turnOnLightLayer();
        int cx = Mth.floor(camX), cy = Mth.floor(camY), cz = Mth.floor(camZ);
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = null;
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        int r = Minecraft.useFancyGraphics() ? 10 : 5;
        RenderSystem.depthMask(Minecraft.useShaderTransparency());
        int mode = -1;
        float time = ticks + pt;
        RenderSystem.setShader(GameRenderer::getParticleShader);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int z = cz - r; z <= cz + r; z++) {
            for (int x = cx - r; x <= cx + r; x++) {
                int idx = (z - cz + 16) * 32 + x - cx + 16;
                double sx = SIZE_X[idx] * 0.5, sz = SIZE_Z[idx] * 0.5;
                pos.set(x, camY, z);
                Biome biome = level.getBiome(pos).value();
                if (!ashPass && !biome.hasPrecipitation()) continue;
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                int y0 = Math.max(cy - r, ground);
                int y1 = Math.max(cy + r, ground);
                int lightY = Math.max(ground, cy);
                if (y0 == y1) continue;
                RandomSource rnd = RandomSource.create((long) (x * x * 3121 + x * 45238971 ^ z * z * 418711 + z * 13761));
                pos.set(x, y0, z);
                Biome.Precipitation p = ashPass ? Biome.Precipitation.SNOW : biome.getPrecipitationAt(pos);
                double dx = x + 0.5 - camX, dz = z + 0.5 - camZ;
                float dist = (float) Math.sqrt(dx * dx + dz * dz) / r;
                pos.set(x, lightY, z);
                int light = LevelRenderer.getLightColor(level, pos);
                if (kind == 2) light = Math.max(light & 0xFFFF, 9 << 4) | (light & 0xFFFF0000);
                float x0 = (float) (x - camX - sx + 0.5), x1 = (float) (x - camX + sx + 0.5);
                float z0 = (float) (z - camZ - sz + 0.5), z1 = (float) (z - camZ + sz + 0.5);
                float top = (float) (y1 - camY), bot = (float) (y0 - camY);
                if (p == Biome.Precipitation.RAIN) {
                    if (mode != 0) {
                        if (mode >= 0) BufferUploader.drawWithShader(buf.buildOrThrow());
                        mode = 0;
                        RenderSystem.setShaderTexture(0, RAIN);
                        buf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                    }
                    int t = ticks & 131071;
                    int off = x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761 & 0xFF;
                    float speed = 3.0F + rnd.nextFloat();
                    float v = (-((float) (t + off) + pt) / 32.0F * speed) % 32.0F;
                    float a = ((1.0F - dist * dist) * 0.5F + 0.5F) * rain;
                    buf.addVertex(x0, top, z0).setUv(0.0F, y0 * 0.25F + v).setColor(1.0F, 1.0F, 1.0F, a).setLight(light);
                    buf.addVertex(x1, top, z1).setUv(1.0F, y0 * 0.25F + v).setColor(1.0F, 1.0F, 1.0F, a).setLight(light);
                    buf.addVertex(x1, bot, z1).setUv(1.0F, y1 * 0.25F + v).setColor(1.0F, 1.0F, 1.0F, a).setLight(light);
                    buf.addVertex(x0, bot, z0).setUv(0.0F, y1 * 0.25F + v).setColor(1.0F, 1.0F, 1.0F, a).setLight(light);
                } else if (p == Biome.Precipitation.SNOW) {
                    if (mode != 1) {
                        if (mode >= 0) BufferUploader.drawWithShader(buf.buildOrThrow());
                        mode = 1;
                        RenderSystem.setShaderTexture(0, kind == 2 ? FALLOUT : ashPass ? ASH : SNOW);
                        buf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                    }
                    float v = kind == 2 ? -((float) (ticks & 127) + pt) / 128.0F : ashPass ? -((float) (ticks & 255) + pt) / 256.0F : -((float) (ticks & 511) + pt) / 512.0F;
                    float u2 = (float) (rnd.nextDouble() + time * 0.01 * (float) rnd.nextGaussian());
                    float v2 = (float) (rnd.nextDouble() + (time * (float) rnd.nextGaussian()) * 0.001);
                    float a = ((1.0F - dist * dist) * 0.3F + 0.5F) * rain;
                    buf.addVertex(x0, top, z0).setUv(0.0F + u2, y0 * 0.25F + v + v2).setColor(1.0F, 1.0F, 1.0F, a).setLight(light);
                    buf.addVertex(x1, top, z1).setUv(1.0F + u2, y0 * 0.25F + v + v2).setColor(1.0F, 1.0F, 1.0F, a).setLight(light);
                    buf.addVertex(x1, bot, z1).setUv(1.0F + u2, y1 * 0.25F + v + v2).setColor(1.0F, 1.0F, 1.0F, a).setLight(light);
                    buf.addVertex(x0, bot, z0).setUv(0.0F + u2, y1 * 0.25F + v + v2).setColor(1.0F, 1.0F, 1.0F, a).setLight(light);
                }
            }
        }
        if (mode >= 0) BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        lightTexture.turnOffLightLayer();
    }
}
