package com.oppencraft.atmosphere;

public final class AshClientState {
    private AshClientState() {}

    public static volatile boolean serverAsh;
    public static float level;
    private static float prev;

    public static void setServerAsh(boolean a) {
        serverAsh = a;
    }

    public static void tick() {
        prev = level;
        float target = serverAsh ? 1.0F : 0.0F;
        if (level < target) level = Math.min(target, level + 0.005F);
        else if (level > target) level = Math.max(target, level - 0.005F);
    }

    public static float get(float partialTick) {
        return prev + (level - prev) * partialTick;
    }

    public static void reset() {
        serverAsh = false;
        level = prev = 0.0F;
    }
}
