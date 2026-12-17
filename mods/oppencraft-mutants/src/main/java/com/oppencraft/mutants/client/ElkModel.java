package com.oppencraft.mutants.client;

import com.oppencraft.mutants.entity.RotElk;
import net.minecraft.util.Mth;

public final class ElkModel extends MeshModel<RotElk> {
    private final int body = bone("body"), neck = bone("neck"), head = bone("head"), jaw = bone("jaw"), tail = bone("tail");
    private final int[] fl = {bone("fl_u"), bone("fl_l")}, fr = {bone("fr_u"), bone("fr_l")},
            bl = {bone("bl_u"), bone("bl_l"), bone("bl_f")}, br = {bone("br_u"), bone("br_l"), bone("br_f")};

    public ElkModel() { super("rot_elk", 1.0F); }

    @Override
    protected void animate(RotElk e, float swing, float amount, float age, float hy, float hp) {
        float alert = e.stateWeight(RotElk.ALERT, partial), rear = e.stateWeight(RotElk.REAR, partial);
        float gore = bump(e.getAttackAnim(partial));
        float p = swing * 0.55F, ground = 1F - rear;
        float breath = sin(age * 0.09F + e.getId());
        float calm = 1F - alert;

        move(body, 0, 0.15F * breath, 0);
        rot(neck, 0.15F + hp * 0.3F - 0.28F * alert + 0.3F * rear + 0.7F * gore + 0.04F * breath * calm, -hy * 0.4F, 0);
        rot(head, 0.35F + hp * 0.3F - 0.12F * alert + 0.4F * rear + 0.25F * gore, -hy * 0.4F, 0.05F * sin(age * 0.06F) * calm);
        pitch(jaw, 0.08F + 0.07F * Math.max(0F, sin(age * 0.45F)) * calm + 0.4F * rear);
        float flick = Math.max(0F, sin(age * 0.04F + e.getId()));
        rot(tail, -0.5F * rear, 0.45F * sin(age * 0.5F) * flick, 0);

        // long-legged walk
        float a = 0.55F * amount * ground;
        legF(fl, p, a); legF(fr, p + Mth.PI, a); legH(br, p + 0.5F, a); legH(bl, p + Mth.PI + 0.5F, a);
        move(body, 0, Math.abs(sin(p)) * 0.5F * a, 0);
        rot(body, 0, 0, 0.025F * sin(p) * a);

        // rearing: hind legs planted, forelegs pawing the air
        if (rear > 0) {
            pitch(body, -0.75F * rear); move(body, 0, 3.5F * rear, -3F * rear);
            float paw = age * 0.9F;
            rot(fl[0], -0.9F + 0.3F * sin(paw), 0, 0, rear); rot(fl[1], 1.3F + 0.2F * sin(paw + 1F), 0, 0, rear);
            rot(fr[0], -0.5F - 0.3F * sin(paw), 0, 0, rear); rot(fr[1], 1.4F - 0.2F * sin(paw + 1F), 0, 0, rear);
            rot(bl[0], 0.65F, 0, 0, rear); rot(br[0], 0.85F, 0, 0, rear); rot(bl[2], 0.1F, 0, 0, rear); rot(br[2], -0.1F, 0, 0, rear);
        }
        // coming down with the antlers
        pitch(body, 0.2F * gore);
    }

    private void legF(int[] l, float phase, float amp) {
        float s = sin(phase), lift = Math.max(0F, -cos(phase));
        pitch(l[0], s * amp); pitch(l[1], lift * 1.1F * amp);
    }

    private void legH(int[] l, float phase, float amp) {
        float s = sin(phase), lift = Math.max(0F, -cos(phase));
        pitch(l[0], s * amp); pitch(l[1], lift * 0.5F * amp); pitch(l[2], -lift * 0.8F * amp - s * amp * 0.2F);
    }
}
