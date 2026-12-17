package com.oppencraft.mutants.client;

import com.oppencraft.mutants.entity.TwoHead;
import net.minecraft.util.Mth;

public final class BearModel extends MeshModel<TwoHead> {
    private final int hips = bone("hips"), chest = bone("chest"), tail = bone("tail"),
            neckL = bone("neckL"), headL = bone("headL"), jawL = bone("jawL"), neckR = bone("neckR"), headR = bone("headR"), jawR = bone("jawR");
    private final int[] fl = {bone("fl_u"), bone("fl_l"), bone("fl_p")}, fr = {bone("fr_u"), bone("fr_l"), bone("fr_p")},
            bl = {bone("bl_u"), bone("bl_l"), bone("bl_p")}, br = {bone("br_u"), bone("br_l"), bone("br_p")};

    public BearModel() { super("two_head", 1.3F); }

    private void leg(int[] l, float phase, float amp) {
        float s = sin(phase), lift = Math.max(0F, -cos(phase));
        float u = s * amp, lo = lift * 0.7F * amp;
        pitch(l[0], u); pitch(l[1], lo); pitch(l[2], -(u + lo) * 0.85F);
    }

    @Override
    protected void animate(TwoHead e, float swing, float amount, float age, float hy, float hp) {
        float roar = e.stateWeight(TwoHead.ROAR, partial), rear = e.stateWeight(TwoHead.REAR, partial), slam = e.stateWeight(TwoHead.SLAM, partial);
        float atk = e.getAttackAnim(partial), sw = bump(atk);
        float p = swing * 0.5F, ground = 1F - rear;
        float breath = sin(age * 0.07F);

        // heavy breathing; the live head tracks you, the dead one lolls about
        pitch(chest, 0.02F * breath); move(hips, 0, 0.25F * breath, 0);
        rot(neckL, 0.1F + hp * 0.3F - 0.45F * roar + 0.75F * rear + 0.3F * slam, 0.15F - hy * 0.45F, 0);
        rot(headL, 0.2F + hp * 0.3F - 0.25F * roar + 0.25F * rear, -hy * 0.45F, 0.07F * sin(age * 2.3F) * roar);
        pitch(jawL, 0.25F + 0.08F * sin(age * 0.14F) + 0.7F * roar + 0.45F * rear + 0.6F * sw + 0.3F * slam);
        rot(neckR, 0.3F - 0.2F * roar + 0.85F * rear + 0.3F * slam, -0.1F - hy * 0.2F, 0);
        rot(headR, 0.3F + 0.08F * sin(age * 0.07F) + 0.2F * rear, 0.2F + 0.25F * sin(age * 0.05F + 2F), 0.3F + 0.12F * sin(age * 0.09F));
        pitch(jawR, 0.55F + 0.1F * sin(age * 0.23F + 1F) + 0.3F * roar + 0.2F * sin(age * 1.7F) * roar);
        rot(tail, 0, 0.2F * sin(age * 0.2F), 0);

        // lumbering walk
        float a = 0.5F * amount * ground;
        leg(fl, p, a); leg(fr, p + Mth.PI, a); leg(bl, p + Mth.PI * 1.5F, a); leg(br, p + Mth.PI * 0.5F, a);
        rot(hips, 0, 0.05F * sin(p) * a * 2F, 0.05F * sin(p) * a * 2F);
        rot(chest, 0, -0.07F * sin(p) * a * 2F, -0.03F * sin(p) * a * 2F);
        move(hips, 0, Math.abs(sin(p)) * 0.6F * a * 2F, 0);

        // roar: braced, chest up
        if (roar > 0) {
            pitch(chest, -0.12F * roar);
            rot(fl[0], 0.1F, 0, 0.12F, roar); rot(fr[0], 0.1F, 0, -0.12F, roar);
            move(hips, 0, 0.12F * sin(age * 2.6F) * roar, 0);
        }
        // rearing up on the hind legs, arms overhead
        if (rear > 0) {
            pitch(hips, -1.05F * rear); move(hips, 0, 2F * rear, 0); pitch(chest, -0.1F * rear);
            rot(bl[0], 1.0F, 0, 0, rear); rot(br[0], 1.1F, 0, 0, rear); rot(bl[2], 0.05F, 0, 0, rear);
            float shake = 0.06F * sin(age * 1.9F);
            rot(fl[0], -0.15F + shake, 0, 0.5F, rear); rot(fl[1], -0.55F, 0, 0, rear); rot(fl[2], 0.6F, 0, 0, rear);
            rot(fr[0], 0.05F - shake, 0, -0.5F, rear); rot(fr[1], -0.7F, 0, 0, rear); rot(fr[2], 0.6F, 0, 0, rear);
        }
        // crashing down
        if (slam > 0) {
            pitch(chest, 0.18F * slam); move(hips, 0, -1.6F * slam, 0);
            rot(fl[0], -0.45F, 0, 0.1F, slam); rot(fr[0], -0.45F, 0, -0.1F, slam);
            rot(fl[2], 0.4F, 0, 0, slam); rot(fr[2], 0.4F, 0, 0, slam);
        }
        // swipe with the left paw: wind back, then rake across
        if (atk > 0) {
            float back = bump(Math.min(1F, atk * 3.3F)), strike = bump(Mth.clamp((atk - 0.2F) / 0.8F, 0F, 1F));
            rot(fl[0], 0.5F * back - 1.35F * strike, 0, 0.45F * strike);
            pitch(fl[1], -0.45F * strike); pitch(fl[2], 0.8F * strike);
            rot(chest, 0.08F * strike, 0.3F * back - 0.4F * strike, 0);
        }
    }
}
