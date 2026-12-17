package com.oppencraft.airdrops.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.oppencraft.airdrops.AirdropsMod;
import com.oppencraft.airdrops.entity.SignalFlareEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Bright flickering red glow, always facing the camera. */
public class SignalFlareRenderer extends EntityRenderer<SignalFlareEntity> {
    static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "textures/entity/flare_glow.png");

    public SignalFlareRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public void render(SignalFlareEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float time = e.tickCount + pt;
        float fade = Math.min(1F, (SignalFlareEntity.LIFE - time) / 30F);
        if (fade <= 0) return;
        float size = (2.4F + 0.5F * (float) Math.sin(time * 1.9F) + 0.2F * (float) Math.sin(time * 3.7F)) * Math.max(0.2F, fade);
        ps.pushPose();
        ps.mulPose(entityRenderDispatcher.cameraOrientation());
        ps.mulPose(Axis.ZP.rotation(time * 0.3F));
        var vc = buf.getBuffer(RenderType.eyes(TEX));
        for (float s : new float[]{size * 3.6F, size * 1.2F}) {
            Mesh.quad(vc, ps.last(), LightTexture.FULL_BRIGHT, 0xFFFFFFFF, -s, -s, 0, 0, 1, s, -s, 0, 1, 1, s, s, 0, 1, 0, -s, s, 0, 0, 0);
        }
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(SignalFlareEntity e) { return TEX; }
}
