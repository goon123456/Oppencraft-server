package com.oppencraft.mutants.client;

import com.oppencraft.mutants.entity.AshHound;
import net.minecraft.util.Mth;

public final class HoundModel extends MeshModel<AshHound> {
    private final int hips = bone("hips"), spine = bone("spine"), chest = bone("chest"), neck = bone("neck"), head = bone("head"), jaw = bone("jaw"),
            tail0 = bone("tail0"), tail1 = bone("tail1"), tail2 = bone("tail2");
    private final int[] fl = {bone("fl_u"), bone("fl_l"), bone("fl_p")}, fr = {bone("fr_u"), bone("fr_l"), bone("fr_p")},
            bl = {bone("bl_u"), bone("bl_l"), bone("bl_f")}, br = {bone("br_u"), bone("br_l"), bone("br_f")};

    public HoundModel() { super("ash_hound", 1.0F); }

    private void front(int[] leg, float phase, float amp) {
        float s = sin(phase), lift = Math.max(0F, -cos(phase));
        pitch(leg[0], s * amp); pitch(leg[1], lift * 0.9F * amp); pitch(leg[2], -lift * 0.3F * amp - s * amp * 0.3F);
    }

    private void hind(int[] leg, float phase, float amp) {
        float s = sin(phase), lift = Math.max(0F, -cos(phase));
        pitch(leg[0], s * amp); pitch(leg[1], lift * 0.5F * amp); pitch(leg[2], -lift * 0.7F * amp - s * amp * 0.25F);
    }

    @Override
    protected void animate(AshHound e, float swing, float amount, float age, float hy, float hp) {
        float prowl = e.stateWeight(AshHound.PROWL, partial), chase = e.stateWeight(AshHound.CHASE, partial), lunge = e.stateWeight(AshHound.LUNGE, partial);
        float atk = e.getAttackAnim(partial), bite = bump(atk);
        float p = swing * 0.8F, ground = 1F - lunge;
        float breath = sin(age * 0.12F + e.getId());

        // idle life: breathing, panting jaw, tail
        pitch(chest, 0.02F * breath); pitch(spine, -0.015F * breath);
        rot(neck, 0.2F + hp * 0.4F + 0.35F * prowl - 0.25F * bite, -hy * 0.5F, 0);
        rot(head, 0.08F + hp * 0.5F - 0.3F * prowl + 0.2F * bite, -hy * 0.5F, 0.06F * prowl * sin(age * 0.2F));
        pitch(jaw, 0.12F + 0.07F * sin(age * 0.4F) + 0.32F * prowl + 0.25F * chase + 0.85F * lunge + 0.85F * bite);
        float wag = age * 0.16F;
        rot(tail0, 0.1F - 0.45F * chase - 0.5F * lunge + 0.3F * prowl, 0.16F * sin(wag) + 0.25F * sin(p) * amount, 0);
        rot(tail1, -0.2F * chase - 0.3F * lunge, 0.2F * sin(wag - 0.8F), 0);
        rot(tail2, -0.2F * lunge, 0.26F * sin(wag - 1.6F), 0);

        // gait: trot normally, gallop when chasing
        float trot = (1F - chase) * 0.75F * amount * ground, gal = chase * 1.05F * amount * ground;
        front(fl, p, trot); hind(br, p, trot); front(fr, p + Mth.PI, trot); hind(bl, p + Mth.PI, trot);
        float g = p * 0.85F;
        front(fl, g, gal); front(fr, g + 0.6F, gal); hind(bl, g + Mth.PI - 0.3F, gal); hind(br, g + Mth.PI + 0.3F, gal);
        pitch(hips, 0.16F * sin(g + 1.2F) * gal); pitch(chest, -0.12F * sin(g + 1.2F) * gal);
        move(hips, 0, Math.abs(sin(p)) * 0.5F * trot + (0.6F + 0.9F * sin(g * 1F + 0.4F)) * gal, 0);
        rot(hips, 0, 0, 0.03F * sin(p) * amount * ground);

        // prowl: low to the ground, head under the shoulders
        move(hips, 0, -1.7F * prowl, 0);
        for (int[] l : new int[][]{fl, fr}) { pitch(l[0], 0.32F * prowl); pitch(l[1], -0.62F * prowl); pitch(l[2], 0.3F * prowl); }
        for (int[] l : new int[][]{bl, br}) { pitch(l[0], -0.28F * prowl); pitch(l[1], 0.42F * prowl); pitch(l[2], -0.14F * prowl); }

        // leap: stretched out in the air
        if (lunge > 0) {
            pitch(hips, -0.2F * lunge); pitch(spine, 0.08F * lunge); pitch(chest, 0.1F * lunge); pitch(neck, -0.15F * lunge); pitch(head, -0.18F * lunge);
            rot(fl[0], -1.0F, 0, 0, lunge); rot(fl[1], 0.5F, 0, 0, lunge); rot(fl[2], 0.6F, 0, 0, lunge);
            rot(fr[0], -0.75F, 0, 0, lunge); rot(fr[1], 0.3F, 0, 0, lunge); rot(fr[2], 0.5F, 0, 0, lunge);
            rot(bl[0], 0.85F, 0, 0, lunge); rot(bl[1], -0.3F, 0, 0, lunge); rot(bl[2], 0.55F, 0, 0, lunge);
            rot(br[0], 0.6F, 0, 0, lunge); rot(br[1], -0.15F, 0, 0, lunge); rot(br[2], 0.5F, 0, 0, lunge);
        }
    }
}
