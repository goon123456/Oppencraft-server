package com.oppencraft.mutants.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.oppencraft.mutants.ModRegistry;
import com.oppencraft.mutants.entity.Mutant;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class MutantRenderer<T extends Mutant> extends MobRenderer<T, MeshModel<T>> {
    private final ResourceLocation texture;

    public MutantRenderer(EntityRendererProvider.Context ctx, MeshModel<T> model, String name, float shadow) {
        super(ctx, model, shadow);
        this.texture = ModRegistry.id("textures/entity/" + name + ".png");
        addLayer(new Glow<>(this, texture));
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) { return texture; }

    @Override
    protected float getFlipDegrees(T entity) { return 90F; }

    /** eyes and radioactive sores stay bright in the dark */
    private static final class Glow<T extends Mutant> extends RenderLayer<T, MeshModel<T>> {
        private final RenderType type;

        Glow(RenderLayerParent<T, MeshModel<T>> parent, ResourceLocation tex) {
            super(parent);
            this.type = RenderType.eyes(tex);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float swing, float amount, float partial, float age, float yaw, float pitch) {
            if (e.isInvisible()) return;
            getParentModel().draw(ps, buf.getBuffer(type), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, true);
        }
    }
}
