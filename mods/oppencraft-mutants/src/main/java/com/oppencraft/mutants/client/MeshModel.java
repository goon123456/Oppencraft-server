package com.oppencraft.mutants.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.oppencraft.mutants.entity.Mutant;
import net.minecraft.client.model.EntityModel;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a MeshData with a posed skeleton. Model space: 16 units = 1 block, x = the animal's left, y = up (feet at 0), z = forward.
 * Bone angles are (pitch, yaw, roll) in radians: +pitch tips the nose / swings a leg's foot backwards... applied as yaw * pitch * roll.
 */
public abstract class MeshModel<T extends Mutant> extends EntityModel<T> {
    protected final MeshData mesh;
    private final float scale;
    private final float[] rx, ry, rz, tx, ty, tz;
    private final Matrix4f[] world;
    private final Matrix3f nm = new Matrix3f();
    private final Vector3f tmp = new Vector3f();
    protected float partial;

    protected MeshModel(String meshName, float scale) {
        this.mesh = MeshData.get(meshName);
        this.scale = scale;
        int n = mesh.boneNames.length;
        rx = new float[n]; ry = new float[n]; rz = new float[n]; tx = new float[n]; ty = new float[n]; tz = new float[n];
        world = new Matrix4f[n];
        for (int i = 0; i < n; i++) world[i] = new Matrix4f();
    }

    protected int bone(String name) { return mesh.bone(name); }

    protected void rot(int b, float x, float y, float z) { rx[b] += x; ry[b] += y; rz[b] += z; }
    protected void rot(int b, float x, float y, float z, float w) { rx[b] += x * w; ry[b] += y * w; rz[b] += z * w; }
    protected void pitch(int b, float x) { rx[b] += x; }
    protected void move(int b, float x, float y, float z) { tx[b] += x; ty[b] += y; tz[b] += z; }

    @Override
    public void prepareMobModel(T entity, float limbSwing, float limbSwingAmount, float partialTick) {
        this.partial = partialTick;
    }

    @Override
    public final void setupAnim(T e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        java.util.Arrays.fill(rx, 0); java.util.Arrays.fill(ry, 0); java.util.Arrays.fill(rz, 0);
        java.util.Arrays.fill(tx, 0); java.util.Arrays.fill(ty, 0); java.util.Arrays.fill(tz, 0);
        animate(e, limbSwing, Math.min(1F, limbSwingAmount), age, headYaw * Mth.DEG_TO_RAD, headPitch * Mth.DEG_TO_RAD);
    }

    /** head angles in radians; headYaw is positive when looking to the animal's right (Minecraft convention) */
    protected abstract void animate(T e, float swing, float amount, float age, float headYaw, float headPitch);

    private void solve() {
        MeshData m = mesh;
        for (int i = 0; i < world.length; i++) {
            int p = m.parent[i];
            Matrix4f w = world[i];
            if (p < 0) w.identity().translate(m.ox[i] + tx[i], m.oy[i] + ty[i], m.oz[i] + tz[i]);
            else w.set(world[p]).translate(m.ox[i] - m.ox[p] + tx[i], m.oy[i] - m.oy[p] + ty[i], m.oz[i] - m.oz[p] + tz[i]);
            w.rotateY(ry[i]).rotateX(rx[i]).rotateZ(rz[i]);
        }
        for (int i = 0; i < world.length; i++) world[i].translate(-m.ox[i], -m.oy[i], -m.oz[i]);
    }

    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, int color) {
        draw(ps, vc, light, overlay, color, false);
    }

    /** glowOnly: draw just the glowing cubes (eyes, sores) for the full-bright layer */
    public void draw(PoseStack ps, VertexConsumer vc, int light, int overlay, int color, boolean glowOnly) {
        solve();
        ps.pushPose();
        // LivingEntityRenderer hands us a flipped space with the origin 1.501 above the feet; turn it back into ours
        ps.translate(0F, 1.501F, 0F);
        ps.scale(1F, -1F, -1F);
        float s = scale / 16F;
        ps.scale(s, s, s);
        PoseStack.Pose pose = ps.last();
        Matrix4f base = pose.pose();
        Matrix4f full = new Matrix4f();
        MeshData m = mesh;
        int lastBone = -1;
        for (int q = 0; q < m.quadCount; q++) {
            if (glowOnly && !m.glow[q]) continue;
            int b = m.quadBone[q];
            if (b != lastBone) {
                base.mul(world[b], full);
                pose.normal().mul(world[b].normal(nm), nm);
                lastBone = b;
            }
            tmp.set(m.normals[q * 3], m.normals[q * 3 + 1], m.normals[q * 3 + 2]).mul(nm).normalize();
            float nx = tmp.x, ny = tmp.y, nz = tmp.z;
            int o = q * 20;
            for (int k = 0; k < 4; k++, o += 5) {
                tmp.set(m.verts[o], m.verts[o + 1], m.verts[o + 2]).mulPosition(full);
                vc.addVertex(tmp.x, tmp.y, tmp.z).setColor(color).setUv(m.verts[o + 3], m.verts[o + 4]).setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
            }
        }
        ps.popPose();
    }

    // ---- small helpers for the animations
    protected static float sin(float a) { return Mth.sin(a); }
    protected static float cos(float a) { return Mth.cos(a); }
    /** 0..1..0 over a 0..1 input */
    protected static float bump(float t) { return t <= 0 || t >= 1 ? 0 : Mth.sin(t * Mth.PI); }
    protected static float smooth(float t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }
}
