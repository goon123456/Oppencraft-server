package com.oppencraft.airdrops.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Round cargo parachute built from 24 gores, with suspension lines and four risers.
 * deploy: 0 (packed streamer) .. 1 (fully open).  collapse: 0 (flying) .. 1 (lying deflated beside the crate).
 * Units are blocks; origin is the bottom centre of the crate.
 */
final class ParachuteMesh {
    private ParachuteMesh() {}

    static final int GORES = 24, SUB = 4, RINGS = 14;
    static final float RMAX = 4.4F, DOME = 3.3F, CONF_Y = 3.3F, SKIRT_Y = 11.0F;
    static final float TH0 = 0.08F, TH1 = 1.78F;
    static final float CANOPY_V = 480F / 512F;

    static void render(PoseStack ps, VertexConsumer vc, int light, float time, float deploy, float collapse) {
        PoseStack.Pose pose = ps.last();
        float c = Mth.clamp(collapse, 0, 1);
        float cs = c * c * (3 - 2 * c);
        float d = Mth.clamp(deploy, 0, 1);
        float de = 1 - (float) Math.pow(1 - d, 3);
        float overshoot = 1 + 0.10F * (float) Math.sin(d * Math.PI) * (1 - c);
        float breathe = 1 + 0.025F * (float) Math.sin(time * 0.13F) * (1 - c);
        float radial = Mth.lerp(de, 0.10F, 1.0F) * overshoot * breathe;
        float domeH = DOME * (1 + 1.6F * (1 - de)) * (2 - breathe);
        float skirtY = SKIRT_Y + 2.5F * (1 - de);

        int cols = GORES * SUB;
        Vector3f[][] pts = new Vector3f[RINGS + 1][cols + 1];
        float[] us = new float[cols + 1];
        for (int i = 0; i <= RINGS; i++) {
            float th = TH0 + (TH1 - TH0) * i / RINGS;
            float frac = (float) i / RINGS;
            for (int j = 0; j <= cols; j++) {
                int g = j / SUB; float s = (j % SUB) / (float) SUB;
                if (j == cols) { g = GORES; s = 0; }
                float phi = (float) ((g + s) / GORES * Math.PI * 2);
                float bulge = 1 + 0.06F * (float) Math.sin(Math.PI * s) * frac;
                float wob = 1 + 0.012F * (float) Math.sin(time * 0.21F + g * 1.7F + i * 0.4F) * (1 - c);
                float r = RMAX * (float) Math.sin(th) * radial * bulge * wob;
                float y = skirtY + domeH * (float) Math.cos(th);
                if (i == RINGS) y += 0.30F * (float) Math.sin(Math.PI * s) * de;  // scalloped skirt
                float x = r * (float) Math.cos(phi), z = r * (float) Math.sin(phi);
                Vector3f up = new Vector3f(x, y, z);
                if (cs > 0) up.lerp(flat(th, phi, s, frac, time), cs);
                pts[i][j] = up;
                us[j] = ((g % 2) * 0.5F) + s * 0.5F;
            }
        }
        int outer = 0xFFFFFFFF, inner = cs > 0.5F ? 0xFFE8E4D8 : 0xFFB8B4A8;
        boolean flatLight = cs > 0.5F;   // lying on the ground: light both sides from above
        for (int i = 0; i < RINGS; i++) {
            float v0 = CANOPY_V * i / RINGS, v1 = CANOPY_V * (i + 1) / RINGS;
            for (int j = 0; j < cols; j++) {
                Vector3f a = pts[i][j], b = pts[i + 1][j], cc = pts[i + 1][j + 1], dd = pts[i][j + 1];
                float u0 = us[j], u1 = (j + 1) % SUB == 0 ? us[j] + 0.5F / SUB : us[j + 1];
                // outside (seen from above / outside)
                if (flatLight) Mesh.quadUp(vc, pose, light, outer, a.x, a.y, a.z, u0, v0, dd.x, dd.y, dd.z, u1, v0, cc.x, cc.y, cc.z, u1, v1, b.x, b.y, b.z, u0, v1);
                else Mesh.quad(vc, pose, light, outer, a.x, a.y, a.z, u0, v0, dd.x, dd.y, dd.z, u1, v0, cc.x, cc.y, cc.z, u1, v1, b.x, b.y, b.z, u0, v1);
                // inside, darker
                if (flatLight) Mesh.quadUp(vc, pose, light, inner, a.x, a.y, a.z, u0, v0, b.x, b.y, b.z, u0, v1, cc.x, cc.y, cc.z, u1, v1, dd.x, dd.y, dd.z, u1, v0);
                else Mesh.quadLitFrom(vc, pose, light, inner, true, a.x, a.y, a.z, u0, v0, b.x, b.y, b.z, u0, v1, cc.x, cc.y, cc.z, u1, v1, dd.x, dd.y, dd.z, u1, v0);
            }
        }
        // vent hole rim is left open (real canopies have one)
        if (c > 0.85F) return;
        Vector3f conf = new Vector3f(0, CONF_Y, 0).lerp(new Vector3f(0.9F, 1.45F, 0), cs);
        int lineCol = 0xFFFFFFFF;
        for (int g = 0; g < GORES; g++) {
            Vector3f p = pts[RINGS][g * SUB];
            Mesh.ribbon(vc, pose, light, lineCol, p, conf, 0.045F, 0, 1, 480F / 512F, 494F / 512F);
        }
        float[][] anchors = {{0.72F, 0.72F}, {-0.72F, 0.72F}, {0.72F, -0.72F}, {-0.72F, -0.72F}};
        for (float[] an : anchors) {
            Vector3f q = new Vector3f(an[0], 1.42F, an[1]);
            Mesh.ribbon(vc, pose, light, 0xFFFFFFFF, conf, q, 0.13F, 0, 0.3F, 497F / 512F, 511F / 512F);
        }
    }

    /** where a canopy point ends up when the chute lies deflated on the ground beside the crate */
    private static Vector3f flat(float th, float phi, float s, float frac, float time) {
        float along = 1.4F + (1 - frac) * 6.5F;                    // apex lies furthest downwind
        float width = (float) Math.sin(th) * RMAX * 0.55F;
        float z = width * (float) Math.sin(phi);
        float top = Math.max(0, (float) Math.cos(phi));
        float crumple = 0.03F + top * (0.06F + 0.12F * (float) Math.sin(frac * Math.PI)) + 0.03F * (float) Math.sin(s * Math.PI) * top;
        float ripple = 0.03F * (float) Math.sin(time * 0.08F + phi * 3) * top;
        return new Vector3f(along, crumple + ripple, z);
    }
}
