package com.oppencraft.atmosphere;

public final class FalloutClientState {
    private FalloutClientState() {}

    public static volatile int phase;
    public static float level;
    private static float prev;

    public static void setPhase(int p) {
        phase = p;
    }

    public static void tick() {
        prev = level;
        float target = phase == FalloutStorm.ACTIVE ? 1.0F : 0.0F;
        if (level < target) level = Math.min(target, level + 0.004F);
        else if (level > target) level = Math.max(target, level - 0.004F);
    }

    public static float get(float partialTick) {
        return prev + (level - prev) * partialTick;
    }

    public static void reset() {
        phase = 0;
        level = prev = 0.0F;
    }
}
