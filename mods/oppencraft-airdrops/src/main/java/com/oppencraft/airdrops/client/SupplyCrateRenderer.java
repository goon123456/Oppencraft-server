package com.oppencraft.airdrops.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.oppencraft.airdrops.AirdropsMod;
import com.oppencraft.airdrops.entity.SupplyCrateEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class SupplyCrateRenderer extends EntityRenderer<SupplyCrateEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "supply_crate"), "main");
    static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "textures/entity/supply_crate.png");
    static final ResourceLocation CHUTE = ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "textures/entity/parachute.png");
    private static final int COLLAPSE_TICKS = 70;

    private final ModelPart root, lid, straps, light;

    public SupplyCrateRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        root = ctx.bakeLayer(LAYER);
        lid = root.getChild("lid");
        straps = root.getChild("straps");
        light = root.getChild("light");
        shadowRadius = 1.0F;
    }

    @Override
    public void render(SupplyCrateEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int packedLight) {
        float time = e.tickCount + pt;
        int state = e.getState();
        int landedAge = e.getLandedAge();
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
        if (state == SupplyCrateEntity.FALLING) {
            // swing gently under the canopy (pivot at the riser point above the crate)
            ps.translate(0, 3.3, 0);
            ps.mulPose(Axis.ZP.rotationDegrees(3.5F * (float) Math.sin(time * 0.045F)));
            ps.mulPose(Axis.XP.rotationDegrees(2.5F * (float) Math.cos(time * 0.037F)));
            ps.translate(0, -3.3, 0);
        }
        // ---- parachute
        boolean showChute = state == SupplyCrateEntity.FALLING || (state != SupplyCrateEntity.OPEN && landedAge >= 0) || (landedAge >= 0 && landedAge < COLLAPSE_TICKS);
        if (showChute) {
            float deploy = state == SupplyCrateEntity.FALLING ? Math.min(1F, (time - 6F) / 30F) : 1F;
            float collapse = landedAge < 0 ? 0 : Math.min(1F, (landedAge + pt) / COLLAPSE_TICKS);
            ParachuteMesh.render(ps, buf.getBuffer(RenderType.entityCutout(CHUTE)), packedLight, time, Math.max(0, deploy), collapse);
        }
        // ---- crate model (model space: y down, 16 units per block)
        ps.pushPose();
        ps.scale(-1, -1, 1);
        ps.translate(0, -1.501, 0);
        float open = 0;
        if (state == SupplyCrateEntity.OPEN) open = 1;
        lid.xRot = -1.85F * open;
        straps.visible = state != SupplyCrateEntity.OPEN;
        light.visible = false;
        var vc = buf.getBuffer(RenderType.entityCutout(TEX));
        root.render(ps, vc, packedLight, OverlayTexture.NO_OVERLAY);
        // status lamp: red blink = locked, fast amber = unlocking, green = open
        int col;
        boolean on;
        if (state == SupplyCrateEntity.OPEN) { col = 0xFF40FF60; on = true; }
        else if (state == SupplyCrateEntity.UNLOCKING) { col = 0xFFFFA020; on = ((int) (time / 5)) % 2 == 0; }
        else { col = 0xFFFF2A20; on = ((int) time % 40) < 8; }
        light.visible = true;
        light.render(ps, vc, on ? LightTexture.FULL_BRIGHT : packedLight, OverlayTexture.NO_OVERLAY, on ? col : 0xFF553333);
        light.visible = false;
        ps.popPose();
        ps.popPose();
        // ---- floating status text
        if (state != SupplyCrateEntity.FALLING) {
            Component text = null;
            double d = entityRenderDispatcher.distanceToSqr(e);
            if (state == SupplyCrateEntity.UNLOCKING && d < 48 * 48) {
                int s = e.getSecondsLeft();
                text = Component.translatable("oppencraft_airdrops.label.unlocking", String.format("%d:%02d", s / 60, s % 60));
            } else if (state == SupplyCrateEntity.LOCKED && d < 10 * 10) {
                text = Component.translatable("oppencraft_airdrops.label.locked");
            }
            if (text != null) renderNameTag(e, text, ps, buf, packedLight, pt);
        }
        super.render(e, yaw, pt, ps, buf, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SupplyCrateEntity e) { return TEX; }

    @SuppressWarnings("unused")
    private static Minecraft mc() { return Minecraft.getInstance(); }
}
