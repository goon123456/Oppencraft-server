package com.oppencraft.airdrops.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.oppencraft.airdrops.AirdropsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.Optional;

/**
 * Draws the flare gun from a smooth 3D mesh (made by art/flaregun3d.py) instead of a block model,
 * so the barrel, grip and trigger guard can be properly round.
 */
public class FlareGunRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ResourceLocation MESH = ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "models/mesh/flare_gun.bin");
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "textures/item/flare_gun_3d.png");
    private static FlareGunRenderer instance;
    /** x y z u v nx ny nz per vertex, 4 vertices per quad */
    private float[] data = new float[0];

    private FlareGunRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static FlareGunRenderer get() {
        if (instance == null) instance = new FlareGunRenderer();
        return instance;
    }

    @Override
    public void onResourceManagerReload(ResourceManager rm) {
        Optional<Resource> r = rm.getResource(MESH);
        if (r.isEmpty()) { data = new float[0]; return; }
        try (InputStream in = r.get().open(); DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(in))) {
            int n = d.readInt();
            float[] f = new float[n * 8];
            for (int i = 0; i < f.length; i++) f[i] = d.readFloat();
            data = f;
        } catch (Exception e) {
            AirdropsMod.LOGGER.error("Could not load the flare gun mesh", e);
            data = new float[0];
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (data.length == 0) onResourceManagerReload(Minecraft.getInstance().getResourceManager());
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(TEXTURE));
        PoseStack.Pose p = pose.last();
        float[] f = data;
        for (int i = 0; i + 7 < f.length; i += 8) {
            vc.addVertex(p, f[i], f[i + 1], f[i + 2]).setColor(0xFFFFFFFF).setUv(f[i + 3], f[i + 4])
                    .setOverlay(overlay).setLight(light).setNormal(p, f[i + 5], f[i + 6], f[i + 7]);
        }
    }
}
