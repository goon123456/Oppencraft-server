package com.oppencraft.airdrops.client;

import com.oppencraft.airdrops.AirdropsMod;
import com.oppencraft.airdrops.net.CrateMarkersPayload;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.JourneyMapPlugin;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.DisplayType;
import journeymap.api.v2.client.display.MarkerOverlay;
import journeymap.api.v2.client.model.MapImage;
import journeymap.api.v2.client.model.TextProperties;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Shows unlocking supply crates on the JourneyMap minimap and full map. Only loaded when JourneyMap is installed. */
@JourneyMapPlugin(apiVersion = "2.0.0")
public class JourneyMapCompat implements IClientPlugin {
    private static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "textures/gui/crate_marker.png");
    private IClientAPI api;
    private int tick;

    @Override public String getModId() { return AirdropsMod.MODID; }

    @Override
    public void initialize(IClientAPI api) {
        this.api = api;
        NeoForge.EVENT_BUS.addListener(this::onTick);
    }

    private void onTick(ClientTickEvent.Post e) {
        if (++tick % 20 != 0 || api == null) return;
        var mc = Minecraft.getInstance();
        api.removeAll(AirdropsMod.MODID, DisplayType.Marker);
        if (mc.level == null) return;
        for (CrateMarkersPayload.Entry en : ClientMarkers.get()) {
            ResourceLocation dim = ResourceLocation.tryParse(en.dim());
            if (dim == null) continue;
            int s = ClientMarkers.secondsLeft(en);
            String label = en.open() ? "Supply crate (open)" : String.format("Supply crate %d:%02d", s / 60, s % 60);
            MapImage icon = new MapImage(ICON, 32, 32).setDisplayWidth(18).setDisplayHeight(18).centerAnchors();
            MarkerOverlay m = new MarkerOverlay(AirdropsMod.MODID, en.pos(), icon);
            m.setDimension(ResourceKey.create(Registries.DIMENSION, dim));
            m.setLabel(label);
            m.setTitle("Supply drop at " + en.pos().getX() + ", " + en.pos().getZ());
            m.setTextProperties(new TextProperties().setColor(0xFF5040).setScale(1.2F));
            m.setActiveUIs(Context.UI.Minimap, Context.UI.Fullscreen);
            try { api.show(m); } catch (Exception ignored) {}
        }
    }
}
