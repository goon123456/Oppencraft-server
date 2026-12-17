package com.oppencraft.airdrops.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;

/**
 * Four-engine cargo plane, about 26 blocks long with a 36 block wingspan. Nose points to +z, up is +y.
 * The static geometry is built once; propellers are drawn separately because they spin.
 */
final class PlaneMesh {
    private PlaneMesh() {}

    /** a quad: 4 x (x,y,z,u,v) */
    private static final List<float[]> QUADS = new ArrayList<>();
    static final float[] ENGINE_X = {-11.2F, -5.6F, 5.6F, 11.2F};
    static final float ENGINE_Y = 0.95F, ENGINE_Z0 = -0.2F, ENGINE_Z1 = 5.6F, ENGINE_R = 0.72F;
    private static final float TEX = 1024F;

    static {
        fuselage();
        wing();
        for (float ex : ENGINE_X) nacelle(ex);
        tail();
        sponson(1);
        sponson(-1);
    }

    static void render(PoseStack ps, VertexConsumer vc, int light) {
        PoseStack.Pose pose = ps.last();
        for (float[] q : QUADS) {
            Mesh.quad(vc, pose, light, 0xFFFFFFFF,
                    q[0], q[1], q[2], q[3], q[4], q[5], q[6], q[7], q[8], q[9],
                    q[10], q[11], q[12], q[13], q[14], q[15], q[16], q[17], q[18], q[19]);
        }
    }

    /** spinning blurred propeller discs (translucent) */
    static void renderProps(PoseStack ps, VertexConsumer vc, int light, float time) {
        float r = 2.0F;
        float u0 = 512 / TEX, u1 = 768 / TEX, v0 = 832 / TEX, v1 = 1024 / TEX;
        for (float ex : ENGINE_X) {
            ps.pushPose();
            ps.translate(ex, ENGINE_Y, ENGINE_Z1 + 0.25F);
            ps.mulPose(com.mojang.math.Axis.ZP.rotation(time * 1.7F + ex));
            PoseStack.Pose pose = ps.last();
            // front and back faces
            Mesh.quad(vc, pose, light, 0xFFFFFFFF, -r, -r, 0, u0, v1, r, -r, 0, u1, v1, r, r, 0, u1, v0, -r, r, 0, u0, v0);
            Mesh.quad(vc, pose, light, 0xFFFFFFFF, -r, r, 0, u0, v0, r, r, 0, u1, v0, r, -r, 0, u1, v1, -r, -r, 0, u0, v1);
            ps.popPose();
        }
    }

    // ---------------------------------------------------------------- builders
    private static void q(float ax, float ay, float az, float au, float av, float bx, float by, float bz, float bu, float bv,
                          float cx, float cy, float cz, float cu, float cv, float dx, float dy, float dz, float du, float dv) {
        QUADS.add(new float[]{ax, ay, az, au, av, bx, by, bz, bu, bv, cx, cy, cz, cu, cv, dx, dy, dz, du, dv});
    }

    /** fuselage cross-section at z: centre y, half width, half height */
    private static float[] prof(float z) {
        if (z >= 8) {
            float t = Math.min(1, (z - 8) / 5.2F);
            float k = (float) Math.sqrt(Math.max(0.0, 1 - t * t));
            return new float[]{-0.25F * t, Math.max(0.12F, 1.6F * k), Math.max(0.12F, 1.75F * (0.25F + 0.75F * k))};
        }
        if (z >= -5) return new float[]{0, 1.6F, 1.75F};
        float t = Math.min(1, (-5 - z) / 8.2F);
        float top = 1.75F - 0.25F * t, bottom = -1.75F + 2.9F * (float) Math.pow(t, 1.2);
        return new float[]{(top + bottom) / 2, 1.6F * (1 - 0.62F * t), (top - bottom) / 2};
    }

    private static void fuselage() {
        int K = 40, M = 24;
        float z0 = -13.2F, z1 = 13.2F;
        for (int k = 0; k < K; k++) {
            float za = z0 + (z1 - z0) * k / K, zb = z0 + (z1 - z0) * (k + 1) / K;
            float[] pa = prof(za), pb = prof(zb);
            float ua = (13.2F - za) / 26.4F, ub = (13.2F - zb) / 26.4F;
            for (int m = 0; m < M; m++) {
                float a0 = (float) (m * 2 * Math.PI / M), a1 = (float) ((m + 1) * 2 * Math.PI / M);
                float va = 0.5F * m / M, vb = 0.5F * (m + 1) / M;
                // around: angle 0 = top, increasing towards +x
                q(pa[1] * sin(a0), pa[0] + pa[2] * cos(a0), za, ua, va,
                  pb[1] * sin(a0), pb[0] + pb[2] * cos(a0), zb, ub, va,
                  pb[1] * sin(a1), pb[0] + pb[2] * cos(a1), zb, ub, vb,
                  pa[1] * sin(a1), pa[0] + pa[2] * cos(a1), za, ua, vb);
            }
        }
        // tail cap
        float[] p = prof(z0);
        float du = 800 / TEX, dv = 900 / TEX;
        for (int m = 0; m < 24; m++) {
            float a0 = (float) (m * 2 * Math.PI / 24), a1 = (float) ((m + 1) * 2 * Math.PI / 24);
            q(0, p[0], z0, du, dv, p[1] * sin(a0), p[0] + p[2] * cos(a0), z0, du, dv,
              p[1] * sin(a1), p[0] + p[2] * cos(a1), z0, du, dv, 0, p[0], z0, du, dv);
        }
    }

    private static void wing() {
        float yTop = 1.95F, yBot = 1.45F;
        // per side: root (x=0) chord z 3.9 .. -0.6, tip (x=18) chord z 2.9 .. 0.3
        for (int side = -1; side <= 1; side += 2) {
            int N = 6;
            for (int i = 0; i < N; i++) {
                float t0 = (float) i / N, t1 = (float) (i + 1) / N;
                float x0 = side * 18 * t0, x1 = side * 18 * t1;
                float le0 = 3.9F - 1.0F * t0, te0 = -0.6F + 0.9F * t0, le1 = 3.9F - 1.0F * t1, te1 = -0.6F + 0.9F * t1;
                float th0 = 1 - 0.45F * t0, th1 = 1 - 0.45F * t1;
                float yt0 = yBot + (yTop - yBot) * th0, yt1 = yBot + (yTop - yBot) * th1;
                float u0 = 0.5F + side * 0.5F * t0, u1 = 0.5F + side * 0.5F * t1;
                float vL = 512 / TEX, vT = 704 / TEX, vB = 690 / TEX;
                boolean flip = side < 0;
                // top
                quadOriented(flip, x0, yt0, le0, u0, vL, x1, yt1, le1, u1, vL, x1, yt1, te1, u1, vT, x0, yt0, te0, u0, vT);
                // bottom
                quadOriented(!flip, x0, yBot, le0, u0, vL, x1, yBot, le1, u1, vL, x1, yBot, te1, u1, vB, x0, yBot, te0, u0, vB);
                // leading edge
                quadOriented(!flip, x0, yt0, le0, u0, vL, x1, yt1, le1, u1, vL, x1, yBot, le1, u1, vL + 0.01F, x0, yBot, le0, u0, vL + 0.01F);
                // trailing edge
                quadOriented(flip, x0, yt0, te0, u0, vT - 0.01F, x1, yt1, te1, u1, vT - 0.01F, x1, yBot, te1, u1, vT, x0, yBot, te0, u0, vT);
                if (i == N - 1) {
                    float xs = x1;
                    quadOriented(!flip, xs, yt1, le1, u1, vL, xs, yt1, te1, u1, vT, xs, yBot, te1, u1, vT, xs, yBot, le1, u1, vL);
                }
            }
        }
    }

    /** add a quad, reversing the winding if flip is true */
    private static void quadOriented(boolean flip, float ax, float ay, float az, float au, float av, float bx, float by, float bz, float bu, float bv,
                                     float cx, float cy, float cz, float cu, float cv, float dx, float dy, float dz, float du, float dv) {
        if (flip) q(ax, ay, az, au, av, dx, dy, dz, du, dv, cx, cy, cz, cu, cv, bx, by, bz, bu, bv);
        else q(ax, ay, az, au, av, bx, by, bz, bu, bv, cx, cy, cz, cu, cv, dx, dy, dz, du, dv);
    }

    private static void nacelle(float ex) {
        int M = 14, K = 6;
        float u0 = 512 / TEX, u1 = 1.0F, v0 = 704 / TEX, v1 = 832 / TEX;
        for (int k = 0; k < K; k++) {
            float za = ENGINE_Z0 + (ENGINE_Z1 - ENGINE_Z0) * k / K, zb = ENGINE_Z0 + (ENGINE_Z1 - ENGINE_Z0) * (k + 1) / K;
            float ra = nr(k / (float) K), rb = nr((k + 1) / (float) K);
            float ua = u1 - (u1 - u0) * k / K, ub = u1 - (u1 - u0) * (k + 1) / K;
            for (int m = 0; m < M; m++) {
                float a0 = (float) (m * 2 * Math.PI / M), a1 = (float) ((m + 1) * 2 * Math.PI / M);
                float va = v0 + (v1 - v0) * m / M, vb = v0 + (v1 - v0) * (m + 1) / M;
                q(ex + ra * sin(a0), ENGINE_Y + ra * cos(a0), za, ua, va,
                  ex + rb * sin(a0), ENGINE_Y + rb * cos(a0), zb, ub, va,
                  ex + rb * sin(a1), ENGINE_Y + rb * cos(a1), zb, ub, vb,
                  ex + ra * sin(a1), ENGINE_Y + ra * cos(a1), za, ua, vb);
            }
        }
        // spinner cone
        float du = 900 / TEX, dv = 950 / TEX;
        for (int m = 0; m < M; m++) {
            float a0 = (float) (m * 2 * Math.PI / M), a1 = (float) ((m + 1) * 2 * Math.PI / M);
            float r = 0.32F, zt = ENGINE_Z1 + 0.9F;
            q(ex, ENGINE_Y, zt, du, dv, ex + r * sin(a1), ENGINE_Y + r * cos(a1), ENGINE_Z1, du, dv,
              ex + r * sin(a0), ENGINE_Y + r * cos(a0), ENGINE_Z1, du, dv, ex, ENGINE_Y, zt, du, dv);
            // front face of the nacelle (intake ring)
            float R = nr(1);
            q(ex + r * sin(a1), ENGINE_Y + r * cos(a1), ENGINE_Z1, du, dv, ex + R * sin(a1), ENGINE_Y + R * cos(a1), ENGINE_Z1, du, dv,
              ex + R * sin(a0), ENGINE_Y + R * cos(a0), ENGINE_Z1, du, dv, ex + r * sin(a0), ENGINE_Y + r * cos(a0), ENGINE_Z1, du, dv);
        }
    }

    private static float nr(float t) { // nacelle radius along its length (t=0 rear, 1 front)
        return ENGINE_R * (t < 0.2F ? 0.55F + 0.45F * t / 0.2F : (t > 0.85F ? 1 - 0.2F * (t - 0.85F) / 0.15F : 1));
    }

    private static void tail() {
        float u0 = 0, u1 = 512 / TEX, v0 = 704 / TEX, v1 = 896 / TEX;
        // vertical fin: root (y=1.4) z -12.9..-7.0, tip (y=7.4) z -13.1..-10.6
        float w = 0.16F;
        float ry = 1.4F, ty = 7.4F, rz0 = -12.9F, rz1 = -7.0F, tz0 = -13.1F, tz1 = -10.6F;
        for (int s = -1; s <= 1; s += 2) {
            float x = s * w;
            quadOriented(s < 0, x, ry, rz1, u0, v1, x, ry, rz0, u1 * 0.6F, v1, x, ty, tz0, u1 * 0.6F, v0, x, ty, tz1, u0, v0);
        }
        q(-w, ty, tz1, u0, v0, w, ty, tz1, u0, v0, w, ty, tz0, u0, v0, -w, ty, tz0, u0, v0);       // top
        q(-w, ry, rz1, u0, v1, w, ry, rz1, u0, v1, w, ty, tz1, u0, v0, -w, ty, tz1, u0, v0);       // leading edge
        q(w, ry, rz0, u0, v1, -w, ry, rz0, u0, v1, -w, ty, tz0, u0, v0, w, ty, tz0, u0, v0);       // trailing edge
        // horizontal stabilisers
        float y0 = 1.55F, y1 = 1.8F;
        for (int s = -1; s <= 1; s += 2) {
            float xr = s * 0.5F, xt = s * 6.8F;
            float rl = -9.3F, rt = -13.0F, tl = -11.3F, tt = -12.8F;
            boolean f = s < 0;
            float ua = u1 * 0.62F, ub = u1;
            quadOriented(f, xr, y1, rl, ua, v0, xt, y1, tl, ub, v0, xt, y1, tt, ub, v1, xr, y1, rt, ua, v1);
            quadOriented(!f, xr, y0, rl, ua, v0, xt, y0, tl, ub, v0, xt, y0, tt, ub, v1, xr, y0, rt, ua, v1);
            quadOriented(!f, xr, y1, rl, ua, v0, xt, y1, tl, ub, v0, xt, y0, tl, ub, v0, xr, y0, rl, ua, v0);
            quadOriented(f, xr, y1, rt, ua, v1, xt, y1, tt, ub, v1, xt, y0, tt, ub, v1, xr, y0, rt, ua, v1);
            quadOriented(!f, xt, y1, tl, ub, v0, xt, y1, tt, ub, v1, xt, y0, tt, ub, v1, xt, y0, tl, ub, v0);
        }
    }

    private static void sponson(int s) {
        float x0 = s * 1.25F, x1 = s * 2.05F, y0 = -1.75F, y1 = -0.5F, z0 = -3.4F, z1 = 3.6F;
        float u = 300 / TEX, v = 256 / TEX, u2 = 600 / TEX, v2 = 300 / TEX;
        boolean f = s < 0;
        quadOriented(!f, x1, y1, z1, u, v, x1, y1, z0, u2, v, x1, y0, z0, u2, v2, x1, y0, z1, u, v2);  // outer side
        quadOriented(f, x0, y0, z1, u, v, x0, y0, z0, u2, v, x1, y0, z0, u2, v2, x1, y0, z1, u, v2);  // bottom
        quadOriented(!f, x0, y1, z1, u, v, x1, y1, z1, u2, v, x1, y0, z1, u2, v2, x0, y0, z1, u, v2);  // front
        quadOriented(!f, x1, y1, z0, u, v, x0, y1, z0, u2, v, x0, y0, z0, u2, v2, x1, y0, z0, u, v2);  // back
    }

    private static float sin(float a) { return (float) Math.sin(a); }
    private static float cos(float a) { return (float) Math.cos(a); }
}
