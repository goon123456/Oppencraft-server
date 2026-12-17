package com.oppencraft.airdrops.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

final class SmokeParticles {
    private SmokeParticles() {}

    /** Thick red signal smoke: big puffs that climb into a tall column, spread and fade. */
    static final class RedSmoke extends TextureSheetParticle {
        private final float startSize, endSize, spin;

        RedSmoke(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx; yd = dy; zd = dz;
            lifetime = 360 + random.nextInt(200);
            startSize = 0.7F + random.nextFloat() * 0.5F;
            endSize = 6.0F + random.nextFloat() * 4F;
            quadSize = startSize;
            float shade = 0.85F + random.nextFloat() * 0.15F;
            rCol = shade; gCol = 0.03F + random.nextFloat() * 0.06F; bCol = 0.03F + random.nextFloat() * 0.05F;
            alpha = 0.95F;
            spin = (random.nextFloat() - 0.5F) * 0.02F;
            roll = random.nextFloat() * Mth.TWO_PI; oRoll = roll;
            hasPhysics = false;
            friction = 1F;
            setSprite(sprites.get(random));
        }

        @Override
        public void tick() {
            xo = x; yo = y; zo = z; oRoll = roll;
            if (age++ >= lifetime) { remove(); return; }
            float t = (float) age / lifetime;
            // climb, slow down near the top, drift with a light wind and spread out
            yd = yd * 0.997 + 0.0004;
            xd = xd * 0.99 + 0.0012; zd = zd * 0.99 + 0.0004;
            move(xd, yd, zd);
            roll += spin;
            quadSize = Mth.lerp((float) Math.sqrt(t), startSize, endSize);
            // red when fresh, fading to a dirty pink-grey as it thins
            gCol = Math.min(0.28F, gCol + 0.0005F); bCol = Math.min(0.26F, bCol + 0.0005F);
            alpha = t < 0.05F ? t / 0.05F * 0.95F : 0.95F * (1 - (float) Math.pow(t, 1.6));
        }

        @Override
        public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    }

    static final class RedSmokeProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        RedSmokeProvider(SpriteSet s) { sprites = s; }
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new RedSmoke(l, x, y, z, dx, dy, dz, sprites);
        }
    }

    /** Glowing falling sparks from the flare. */
    static final class Spark extends TextureSheetParticle {
        Spark(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx; yd = dy; zd = dz;
            lifetime = 12 + random.nextInt(14);
            quadSize = 0.12F + random.nextFloat() * 0.1F;
            rCol = 1F; gCol = 0.35F + random.nextFloat() * 0.3F; bCol = 0.2F;
            hasPhysics = false;
            gravity = 0.4F;
            setSprite(sprites.get(random));
        }

        @Override protected int getLightColor(float pt) { return 0xF000F0; }
        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
        @Override public void tick() { super.tick(); alpha = 1F - (float) age / lifetime; }
    }

    static final class SparkProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        SparkProvider(SpriteSet s) { sprites = s; }
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Spark(l, x, y, z, dx, dy, dz, sprites);
        }
    }
}
