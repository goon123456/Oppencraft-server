package com.oppencraft.airdrops.client;

import com.oppencraft.airdrops.ModRegistry;
import com.oppencraft.airdrops.entity.CargoPlaneEntity;
import com.oppencraft.airdrops.entity.SignalFlareEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Engine drone that follows a plane (heard from far away), and the hiss of a burning flare. */
final class LoopSounds {
    private LoopSounds() {}

    static void start(Entity e) {
        if (e instanceof CargoPlaneEntity) Minecraft.getInstance().getSoundManager().play(new Follow(e, ModRegistry.PLANE_ENGINE.get(), 420, 1.0F));
        if (e instanceof SignalFlareEntity) Minecraft.getInstance().getSoundManager().play(new Follow(e, ModRegistry.FLARE_BURN.get(), 96, 0.8F));
    }

    static final class Follow extends AbstractTickableSoundInstance {
        private final Entity entity;
        private final float range, maxVol;

        Follow(Entity e, SoundEvent ev, float range, float maxVol) {
            super(ev, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.entity = e; this.range = range; this.maxVol = maxVol;
            looping = true; delay = 0;
            attenuation = Attenuation.NONE;   // we fade it ourselves so it carries much further than normal sounds
            relative = false;
            volume = 0.001F;
            x = e.getX(); y = e.getY(); z = e.getZ();
        }

        @Override
        public void tick() {
            if (!entity.isAlive()) { stop(); return; }
            x = entity.getX(); y = entity.getY(); z = entity.getZ();
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            double d = cam.distanceTo(entity.position());
            float k = Mth.clamp(1F - (float) (d / range), 0F, 1F);
            volume = Math.max(0.001F, maxVol * k * k);
            pitch = 1.0F;
        }

        @Override public boolean canStartSilent() { return true; }
    }
}
