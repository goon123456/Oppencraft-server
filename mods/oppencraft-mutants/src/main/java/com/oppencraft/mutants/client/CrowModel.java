package com.oppencraft.mutants.client;

import com.oppencraft.mutants.entity.CarrionCrow;

public final class CrowModel extends MeshModel<CarrionCrow> {
    private final int body = bone("body"), head = bone("head"), jaw = bone("jaw"), tail = bone("tail"),
            wl1 = bone("wl1"), wl2 = bone("wl2"), wr1 = bone("wr1"), wr2 = bone("wr2"), legl = bone("legl"), legr = bone("legr");

    public CrowModel() { super("carrion_crow", 1.5F); }

    @Override
    protected void animate(CarrionCrow e, float swing, float amount, float age, float hy, float hp) {
        float flap = e.stateWeight(CarrionCrow.FLAP, partial), glide = e.stateWeight(CarrionCrow.GLIDE, partial), dive = e.stateWeight(CarrionCrow.DIVE, partial);
        float t = age + e.getId() * 3.7F;
        float beat = sin(t * 0.8F), beat2 = sin(t * 0.8F - 0.75F), soar = sin(t * 0.22F);
        if (e.isDeadOrDying()) { flap = 0; glide = 0; dive = 1; }

        // the model is built 20 units up; bring the body down to the middle of the hit box
        move(body, 0, -16.3F - 0.7F * beat * flap + 0.25F * soar * glide, 0);
        rot(body, hp * 0.9F, 0, 0.12F * soar * glide);
        rot(head, 0.15F - hp * 0.35F, -hy * 0.5F, 0);
        float caw = (float) Math.pow(Math.max(0F, sin(t * 0.11F)), 12);
        pitch(jaw, 0.08F + 0.5F * dive + 0.45F * caw * (1F - dive) + 0.6F * bump(e.getAttackAnim(partial)));
        rot(tail, -0.12F * beat * flap + 0.25F * dive, 0, 0);

        float a1 = flap * (0.12F + 0.8F * beat) + glide * (0.14F + 0.16F * soar) + dive * 0.22F;
        float a2 = flap * (0.6F * beat2) + glide * (-0.12F + 0.1F * soar) - dive * 0.3F;
        float sweep = dive * 0.95F + flap * 0.1F * beat;
        rot(wl1, 0, sweep, a1); rot(wl2, 0, sweep * 0.6F, a2);
        rot(wr1, 0, -sweep, -a1); rot(wr2, 0, -sweep * 0.6F, -a2);

        float tuck = 1.2F * (1F - dive) - 0.85F * dive;
        pitch(legl, tuck); pitch(legr, tuck + 0.15F * dive);
    }
}
