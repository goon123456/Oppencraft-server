package com.oppencraft.atmosphere.client;

import com.oppencraft.atmosphere.AtmoConfig;
import com.oppencraft.atmosphere.AshClientState;
import com.oppencraft.atmosphere.AtmosphereMod;
import com.oppencraft.atmosphere.FalloutClientState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.client.renderer.FogRenderer;

public final class ClientAtmosphere {
    private ClientAtmosphere() {}

    @EventBusSubscriber(modid = AtmosphereMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void registerEffects(RegisterDimensionSpecialEffectsEvent event) {
            event.register(BuiltinDimensionTypes.OVERWORLD_EFFECTS, new WinterSkyEffects());
        }
    }

    private static boolean active(ClientLevel level) {
        return level != null && level.dimension() == Level.OVERWORLD;
    }

    static float daylight(ClientLevel level, float partialTick) {
        float a = level.getTimeOfDay(partialTick);
        float d = Mth.clamp(Mth.cos(a * ((float) Math.PI * 2F)) * 2.0F + 0.5F, 0.0F, 1.0F);
        float dayMax = AtmoConfig.DAY_LIGHT.get().floatValue();
        float moon = Math.min(AtmoConfig.NIGHT_LIGHT.get().floatValue(), dayMax);
        return (moon + (dayMax - moon) * d) / dayMax;
    }

    @EventBusSubscriber(modid = AtmosphereMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameEvents {

        @SubscribeEvent
        public static void fogColor(ViewportEvent.ComputeFogColor event) {
            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = mc.level;
            if (!active(level) || event.getCamera().getFluidInCamera() != FogType.NONE) return;
            if (mc.player != null && (mc.player.hasEffect(MobEffects.BLINDNESS) || mc.player.hasEffect(MobEffects.DARKNESS))) return;
            float pt = (float) event.getPartialTick();
            float light = daylight(level, pt);
            if (level.getSkyFlashTime() > 0) light = Math.max(light, 0.8F);
            double y = event.getCamera().getPosition().y - level.getMinBuildHeight();
            float voidDark = (float) Mth.clamp(y * level.getLevelData().getClearColorScale(), 0.0, 1.0);
            light *= voidDark * voidDark;
            if (mc.player != null && mc.player.hasEffect(MobEffects.NIGHT_VISION)) {
                light = Math.max(light, GameRenderer.getNightVisionScale(mc.player, pt));
            }
            float[] c = AtmoConfig.skyColor();
            float[] a = AtmoConfig.ashSkyColor();
            float ash = AshClientState.get(pt);
            float[] f = AtmoConfig.falloutSkyColor();
            float fo = FalloutClientState.get(pt);
            event.setRed(Mth.lerp(fo, Mth.lerp(ash, c[0], a[0]), f[0]) * light);
            event.setGreen(Mth.lerp(fo, Mth.lerp(ash, c[1], a[1]), f[1]) * light);
            event.setBlue(Mth.lerp(fo, Mth.lerp(ash, c[2], a[2]), f[2]) * light);
        }

        @SubscribeEvent
        public static void fogDistance(ViewportEvent.RenderFog event) {
            Minecraft mc = Minecraft.getInstance();
            if (!active(mc.level) || event.getType() != FogType.NONE) return;
            if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
            if (mc.player != null && (mc.player.hasEffect(MobEffects.BLINDNESS) || mc.player.hasEffect(MobEffects.DARKNESS))) return;
            float ash = AshClientState.get((float) event.getPartialTick());
            float wanted = Mth.lerp(ash, AtmoConfig.FOG_END.get().floatValue(), AtmoConfig.ASH_FOG_END.get().floatValue());
            wanted = Mth.lerp(FalloutClientState.get((float) event.getPartialTick()), wanted, AtmoConfig.FALLOUT_FOG_END.get().floatValue());
            float end = Math.min(event.getFarPlaneDistance(), wanted);
            float start = Math.min(AtmoConfig.FOG_START.get().floatValue(), end * 0.9F);
            event.setNearPlaneDistance(start);
            event.setFarPlaneDistance(end);
            event.setCanceled(true);
        }

        @SubscribeEvent
        public static void clientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = mc.level;
            LocalPlayer p = mc.player;
            if (level == null) {
                AshClientState.reset();
                FalloutClientState.reset();
                FalloutEffects.reset();
                return;
            }
            if (mc.isPaused()) return;
            AshClientState.tick();
            FalloutClientState.tick();
            FalloutEffects.tick(mc);
            int n = AtmoConfig.ASH_PARTICLES.get() + Math.round(AshClientState.level * AtmoConfig.ASH_STORM_PARTICLES.get());
            if (!active(level) || p == null || n <= 0) return;
            RandomSource r = level.random;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int i = 0; i < n; i++) {
                double x = p.getX() + (r.nextDouble() - 0.5) * 32.0;
                double z = p.getZ() + (r.nextDouble() - 0.5) * 32.0;
                double y = p.getY() + r.nextDouble() * 14.0 - 3.0;
                pos.set(x, y, z);
                if (y < level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ())) continue;
                level.addParticle(r.nextInt(3) == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, x, y, z, 0.0, -0.02, 0.0);
            }
        }
    }
}
