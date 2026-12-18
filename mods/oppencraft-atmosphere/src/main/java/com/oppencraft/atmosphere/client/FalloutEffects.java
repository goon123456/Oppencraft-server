package com.oppencraft.atmosphere.client;

import org.joml.Vector3f;

import com.oppencraft.atmosphere.AtmoConfig;
import com.oppencraft.atmosphere.FalloutClientState;
import com.oppencraft.atmosphere.ModRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

final class FalloutEffects {
    private FalloutEffects() {}

    private static final DustParticleOptions[] SPECKS = {
            new DustParticleOptions(new Vector3f(0.62F, 0.78F, 0.18F), 0.7F),
            new DustParticleOptions(new Vector3f(0.80F, 0.80F, 0.25F), 0.6F),
            new DustParticleOptions(new Vector3f(0.45F, 0.55F, 0.20F), 0.9F)};
    private static Rumble rumble;

    static void reset() {
        rumble = null;
    }

    static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        float f = FalloutClientState.level;
        if (level == null || p == null || level.dimension() != Level.OVERWORLD) return;

        if (f > 0.0F && AtmoConfig.FALLOUT_SOUNDS.get() && (rumble == null || rumble.isStopped())) {
            rumble = new Rumble();
            mc.getSoundManager().play(rumble);
        }

        int n = Math.round(f * AtmoConfig.FALLOUT_PARTICLES.get());
        if (n <= 0) return;
        RandomSource r = level.random;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) {
            double x = p.getX() + (r.nextDouble() - 0.5) * 28.0;
            double z = p.getZ() + (r.nextDouble() - 0.5) * 28.0;
            double y = p.getY() + r.nextDouble() * 12.0 - 2.0;
            pos.set(x, y, z);
            if (y < level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ())) continue;
            level.addParticle(SPECKS[r.nextInt(SPECKS.length)], x, y, z, 0.0, -0.4, 0.0);
        }
    }

    private static final class Rumble extends AbstractTickableSoundInstance {
        Rumble() {
            super(ModRegistry.FALLOUT_RUMBLE.get(), SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            volume = 0.01F;
        }

        @Override
        public void tick() {
            float f = FalloutClientState.level;
            Minecraft mc = Minecraft.getInstance();
            if (f <= 0.0F || mc.level == null || !AtmoConfig.FALLOUT_SOUNDS.get()) {
                stop();
                return;
            }
            volume = Math.max(0.01F, f * 0.75F);
        }
    }
}
