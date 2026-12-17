package com.oppencraft.airdrops.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

/** Small helpers for emitting textured quads. */
final class Mesh {
    private Mesh() {}

    /** quad a-b-c-d (counter-clockwise seen from the front) with per-quad normal computed from the corners */
    static void quad(VertexConsumer vc, PoseStack.Pose pose, int light, int color,
                     float ax, float ay, float az, float au, float av,
                     float bx, float by, float bz, float bu, float bv,
                     float cx, float cy, float cz, float cu, float cv,
                     float dx, float dy, float dz, float du, float dv) {
        Vector3f n = new Vector3f(cx - ax, cy - ay, cz - az).cross(bx - dx, by - dy, bz - dz);
        if (n.lengthSquared() < 1e-12F) n.set(0, 1, 0); else n.normalize();
        // the cross product above points away from the visible side for CCW input, flip it
        n.negate();
        v(vc, pose, ax, ay, az, au, av, color, light, n);
        v(vc, pose, bx, by, bz, bu, bv, color, light, n);
        v(vc, pose, cx, cy, cz, cu, cv, color, light, n);
        v(vc, pose, dx, dy, dz, du, dv, color, light, n);
    }

    /** like quad(), but lit as if facing the other way (light shining through thin fabric) */
    static void quadLitFrom(VertexConsumer vc, PoseStack.Pose pose, int light, int color, boolean flipNormal,
                            float ax, float ay, float az, float au, float av,
                            float bx, float by, float bz, float bu, float bv,
                            float cx, float cy, float cz, float cu, float cv,
                            float dx, float dy, float dz, float du, float dv) {
        Vector3f n = new Vector3f(cx - ax, cy - ay, cz - az).cross(dx - bx, dy - by, dz - bz);
        if (n.lengthSquared() < 1e-12F) n.set(0, 1, 0); else n.normalize();
        if (flipNormal) n.negate();
        v(vc, pose, ax, ay, az, au, av, color, light, n);
        v(vc, pose, bx, by, bz, bu, bv, color, light, n);
        v(vc, pose, cx, cy, cz, cu, cv, color, light, n);
        v(vc, pose, dx, dy, dz, du, dv, color, light, n);
    }

    /** quad lit as if it faced straight up */
    static void quadUp(VertexConsumer vc, PoseStack.Pose pose, int light, int color,
                       float ax, float ay, float az, float au, float av,
                       float bx, float by, float bz, float bu, float bv,
                       float cx, float cy, float cz, float cu, float cv,
                       float dx, float dy, float dz, float du, float dv) {
        Vector3f n = new Vector3f(0, 1, 0);
        v(vc, pose, ax, ay, az, au, av, color, light, n);
        v(vc, pose, bx, by, bz, bu, bv, color, light, n);
        v(vc, pose, cx, cy, cz, cu, cv, color, light, n);
        v(vc, pose, dx, dy, dz, du, dv, color, light, n);
    }

    static void v(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float vv, int color, int light, Vector3f n) {
        vc.addVertex(pose, x, y, z).setColor(color).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }

    /** thin double-sided ribbon from p to q, width w, drawn as two crossed strips */
    static void ribbon(VertexConsumer vc, PoseStack.Pose pose, int light, int color, Vector3f p, Vector3f q, float w,
                       float u0, float u1, float v0, float v1) {
        Vector3f d = new Vector3f(q).sub(p);
        if (d.lengthSquared() < 1e-8F) return;
        d.normalize();
        Vector3f s1 = new Vector3f(d).cross(0, 1, 0);
        if (s1.lengthSquared() < 1e-4F) s1.set(1, 0, 0);
        s1.normalize().mul(w * 0.5F);
        Vector3f s2 = new Vector3f(d).cross(s1).normalize().mul(w * 0.5F);
        for (Vector3f s : new Vector3f[]{s1, s2}) {
            quad(vc, pose, light, color,
                    p.x - s.x, p.y - s.y, p.z - s.z, u0, v0,
                    p.x + s.x, p.y + s.y, p.z + s.z, u0, v1,
                    q.x + s.x, q.y + s.y, q.z + s.z, u1, v1,
                    q.x - s.x, q.y - s.y, q.z - s.z, u1, v0);
            quad(vc, pose, light, color,
                    q.x - s.x, q.y - s.y, q.z - s.z, u1, v0,
                    q.x + s.x, q.y + s.y, q.z + s.z, u1, v1,
                    p.x + s.x, p.y + s.y, p.z + s.z, u0, v1,
                    p.x - s.x, p.y - s.y, p.z - s.z, u0, v0);
        }
    }
}
