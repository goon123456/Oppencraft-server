package com.oppencraft.atmosphere.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.oppencraft.atmosphere.AtmoConfig;
import com.oppencraft.atmosphere.AshClientState;
import com.oppencraft.atmosphere.FalloutClientState;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;

public class WinterSkyEffects extends DimensionSpecialEffects.OverworldEffects {

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelView, Camera camera,
                             Matrix4f projection, boolean isFoggy, Runnable setupFog) {
        return AtmoConfig.GREY_SKY.get();
    }

    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY,
                                double camZ, Matrix4f modelView, Matrix4f projection) {
        return !AtmoConfig.SHOW_CLOUDS.get();
    }

    @Override
    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture,
                                     double camX, double camY, double camZ) {
        if (!AtmoConfig.DARK_NIGHTS.get() && AshClientState.get(partialTick) <= 0.0F && FalloutClientState.get(partialTick) <= 0.0F) return false;
        SnowRenderer.render(level, ticks, partialTick, lightTexture, camX, camY, camZ);
        return true;
    }

    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker,
                                     float skyLight, int pixelX, int pixelY, Vector3f colors) {
        boolean dark = AtmoConfig.DARK_NIGHTS.get();
        float dayMax = AtmoConfig.DAY_LIGHT.get().floatValue() * (1.0F - 0.25F * AshClientState.get(partialTicks)) * (1.0F - 0.3F * FalloutClientState.get(partialTicks));
        if (!dark && dayMax >= 0.999F) return;
        float a = level.getTimeOfDay(partialTicks);
        float day = level.getSkyFlashTime() > 0 ? 1.0F : Mth.clamp(Mth.cos(a * ((float) Math.PI * 2F)) * 2.0F + 0.5F, 0.0F, 1.0F);
        if (!dark) {
            colors.mul(1.0F - (1.0F - dayMax) * day * LightTexture.getBrightness(level.dimensionType(), pixelY));
            return;
        }
        float moon = Math.min(AtmoConfig.NIGHT_LIGHT.get().floatValue(), dayMax);
        float sky = LightTexture.getBrightness(level.dimensionType(), pixelY) * (moon + (dayMax - moon) * day);
        float block = LightTexture.getBrightness(level.dimensionType(), pixelX) * blockLightRedFlicker;
        float g = block * ((block * 0.6F + 0.4F) * 0.6F + 0.4F);
        float b = block * (block * block * 0.6F + 0.4F);
        Vector3f skyTint = new Vector3f(skyDarken, skyDarken, 1.0F).lerp(new Vector3f(1.0F, 1.0F, 1.0F), 0.35F).mul(sky);
        colors.set(block + skyTint.x, g + skyTint.y, b + skyTint.z);
    }
}
