package com.oppencraft.airdrops.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.oppencraft.airdrops.AirdropsMod;
import com.oppencraft.airdrops.entity.CargoPlaneEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class CargoPlaneRenderer extends EntityRenderer<CargoPlaneEntity> {
    static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, "textures/entity/cargo_plane.png");

    public CargoPlaneRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0;
    }

    @Override
    public void render(CargoPlaneEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float time = e.tickCount + pt;
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
        // light bank and bob so it doesn't look like it's on rails
        ps.mulPose(Axis.ZP.rotationDegrees(1.5F * (float) Math.sin(time * 0.02F)));
        ps.translate(0, 0.25F * Math.sin(time * 0.03F), 0);
        PlaneMesh.render(ps, buf.getBuffer(RenderType.entityCutout(TEX)), light);
        PlaneMesh.renderProps(ps, buf.getBuffer(RenderType.entityTranslucent(TEX)), light, time);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    @Override
    public boolean shouldRender(CargoPlaneEntity e, Frustum f, double x, double y, double z) {
        return e.shouldRenderAtSqrDistance(e.distanceToSqr(x, y, z)) && f.isVisible(e.getBoundingBoxForCulling());
    }

    @Override
    public ResourceLocation getTextureLocation(CargoPlaneEntity e) { return TEX; }
}
