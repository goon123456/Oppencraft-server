package com.oppencraft.radiation.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.oppencraft.radiation.ModRegistry;
import com.oppencraft.radiation.RadiationMod;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.util.Mth;
import com.oppencraft.radiation.GeigerCounterItem;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = RadiationMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    public static final ModelLayerLocation OUTER_LAYER = new ModelLayerLocation(ModRegistry.id("hazmat"), "outer");
    public static final ModelLayerLocation INNER_LAYER = new ModelLayerLocation(ModRegistry.id("hazmat"), "inner");
    private static final ResourceLocation MASK_OVERLAY = ModRegistry.id("textures/misc/gasmask_overlay.png");

    private static HumanoidModel<LivingEntity> outerModel;
    private static HumanoidModel<LivingEntity> innerModel;

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(ModRegistry.GEIGER_COUNTER.get(), ModRegistry.id("needle"),
                (stack, level, entity, seed) -> {
                    float v = GeigerCounterItem.getNeedle(stack);
                    if (v > 0.0F && entity != null) {
                        float t = entity.tickCount;
                        v += 0.035F * Mth.sin(t * 1.7F) + 0.02F * Mth.sin(t * 4.3F + 1.0F);
                    }
                    return Mth.clamp(v, 0.0F, 1.0F);
                }));
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(OUTER_LAYER, HazmatModel::outer);
        event.registerLayerDefinition(INNER_LAYER, HazmatModel::inner);
    }

    @SubscribeEvent
    public static void bakeModels(EntityRenderersEvent.AddLayers event) {
        outerModel = new HumanoidModel<>(event.getEntityModels().bakeLayer(OUTER_LAYER));
        innerModel = new HumanoidModel<>(event.getEntityModels().bakeLayer(INNER_LAYER));
    }

    private static HumanoidModel<?> pick(EquipmentSlot slot, HumanoidModel<?> original) {
        HumanoidModel<?> m = slot == EquipmentSlot.LEGS ? innerModel : outerModel;
        return m != null ? m : original;
    }

    @SubscribeEvent
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return pick(slot, original);
            }
        }, ModRegistry.HAZMAT_SUIT.get(), ModRegistry.HAZMAT_PANTS.get(), ModRegistry.HAZMAT_BOOTS.get());

        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return pick(slot, original);
            }

            @Override
            public void renderHelmetOverlay(ItemStack stack, Player player, GuiGraphics g, DeltaTracker delta) {
                int w = g.guiWidth(), h = g.guiHeight();
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                g.blit(MASK_OVERLAY, 0, 0, -90, 0.0F, 0.0F, w, h, w, h);
                RenderSystem.disableBlend();
                RenderSystem.depthMask(true);
                RenderSystem.enableDepthTest();
                g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }, ModRegistry.HAZMAT_HELMET.get());
    }
}
