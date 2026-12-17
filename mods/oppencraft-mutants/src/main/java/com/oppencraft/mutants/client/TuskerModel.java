package com.oppencraft.mutants.client;

import com.oppencraft.mutants.entity.Tusker;
import net.minecraft.util.Mth;

public final class TuskerModel extends MeshModel<Tusker> {
    private final int body = bone("body"), head = bone("head"), jaw = bone("jaw"), tail = bone("tail");
    private final int[] fl = {bone("fl_u"), bone("fl_l")}, fr = {bone("fr_u"), bone("fr_l")}, bl = {bone("bl_u"), bone("bl_l")}, br = {bone("br_u"), bone("br_l")};

    public TuskerModel() { super("tusker", 1.0F); }

    private void leg(int[] l, float phase, float amp) {
        float s = sin(phase), lift = Math.max(0F, -cos(phase));
        pitch(l[0], s * amp); pitch(l[1], lift * 0.9F * amp - s * amp * 0.25F);
    }

    @Override
    protected void animate(Tusker e, float swing, float amount, float age, float hy, float hp) {
        float wind = e.stateWeight(Tusker.WINDUP, partial), charge = e.stateWeight(Tusker.CHARGE, partial), stun = e.stateWeight(Tusker.STUN, partial);
        float gore = bump(e.getAttackAnim(partial));
        float p = swing * 0.9F;
        float breath = sin(age * 0.1F + e.getId());

        move(body, 0, 0.12F * breath, 0);
        rot(head, 0.28F + hp * 0.5F + 0.3F * wind + 0.22F * charge - 0.75F * gore, -hy * 0.6F, 0);
        pitch(jaw, 0.1F + 0.05F * sin(age * 0.3F) + 0.2F * wind + 0.15F * charge + 0.3F * gore);
        rot(tail, -1.2F * charge - 0.5F * wind, 0.35F * sin(age * 0.25F) + 0.5F * sin(age * 0.9F) * wind, 0);

        float trot = (1F - charge) * 0.6F * amount, gal = charge * 0.95F * Math.max(amount, 0.6F);
        leg(fl, p, trot); leg(br, p, trot); leg(fr, p + Mth.PI, trot); leg(bl, p + Mth.PI, trot);
        float g = charge > 0.01F ? age * 0.95F : p;
        leg(fl, g, gal); leg(fr, g + 0.5F, gal); leg(bl, g + Mth.PI - 0.25F, gal); leg(br, g + Mth.PI + 0.25F, gal);
        rot(body, 0.07F * sin(g + 1F) * gal + 0.1F * charge + 0.06F * wind, 0, 0.03F * sin(p) * trot);
        move(body, 0, Math.abs(sin(p)) * 0.4F * trot + (0.5F + 0.7F * sin(g + 0.4F)) * gal - 0.5F * wind, 0);

        // pawing the ground before a charge, shaking the head
        if (wind > 0) {
            float s = age * 0.75F;
            rot(fl[0], -0.35F - 0.45F * sin(s), 0, 0, wind); rot(fl[1], 0.55F + 0.45F * sin(s + 1.1F), 0, 0, wind);
            rot(head, 0, 0.1F * sin(age * 1.4F), 0.05F * sin(age * 1.1F), wind);
        }
        // dazed after hitting a wall
        if (stun > 0) {
            rot(head, 0.25F, 0.35F * sin(age * 0.45F), 0.22F * sin(age * 0.33F), stun);
            rot(body, 0, 0, 0.05F * sin(age * 0.4F), stun);
            move(body, 0, -0.8F * stun, 0);
            for (int[] l : new int[][]{fl, fr, bl, br}) { pitch(l[0], 0.2F * stun); pitch(l[1], -0.35F * stun); }
        }
    }
}
