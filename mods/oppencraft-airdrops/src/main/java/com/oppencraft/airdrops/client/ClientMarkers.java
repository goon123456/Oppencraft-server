package com.oppencraft.airdrops.client;

import com.oppencraft.airdrops.net.CrateMarkersPayload;
import java.util.List;

/** Crates the server says we should see on the minimap. */
public final class ClientMarkers {
    private ClientMarkers() {}
    private static volatile List<CrateMarkersPayload.Entry> entries = List.of();
    private static volatile long receivedAtMs;

    public static void set(List<CrateMarkersPayload.Entry> e) {
        entries = List.copyOf(e);
        receivedAtMs = System.currentTimeMillis();
    }

    public static List<CrateMarkersPayload.Entry> get() { return entries; }

    /** seconds left for an entry, counted down locally since the last update */
    public static int secondsLeft(CrateMarkersPayload.Entry e) {
        return (int) Math.max(0, e.secondsLeft() - (System.currentTimeMillis() - receivedAtMs) / 1000);
    }
}
