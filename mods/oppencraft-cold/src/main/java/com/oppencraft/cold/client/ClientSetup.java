package com.oppencraft.cold.client;

import com.oppencraft.cold.ColdConfig;
import com.oppencraft.cold.ColdMod;
import com.oppencraft.cold.ModRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public final class ClientSetup {
    private ClientSetup() {}

    @EventBusSubscriber(modid = ColdMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void layers(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.HOTBAR, ModRegistry.id("thermometer"), ColdHud::render);
        }

        public static final ModelLayerLocation OUTER_LAYER = new ModelLayerLocation(ModRegistry.id("winter"), "outer");
        public static final ModelLayerLocation INNER_LAYER = new ModelLayerLocation(ModRegistry.id("winter"), "inner");
        private static HumanoidModel<LivingEntity> outerModel, innerModel;

        @SubscribeEvent
        public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(OUTER_LAYER, WinterModel::outer);
            event.registerLayerDefinition(INNER_LAYER, WinterModel::inner);
        }

        @SubscribeEvent
        public static void bakeModels(EntityRenderersEvent.AddLayers event) {
            outerModel = new HumanoidModel<>(event.getEntityModels().bakeLayer(OUTER_LAYER));
            innerModel = new HumanoidModel<>(event.getEntityModels().bakeLayer(INNER_LAYER));
        }

        private static void swingSkirt(HumanoidModel<?> pose, HumanoidModel<?> coat) {
            float bx = pose.body.xRot;
            float cos = Mth.cos(bx), sin = Mth.sin(bx);
            skirtHalf(coat.body.getChild("skirt_r"), pose.rightLeg, pose.body, bx, cos, sin);
            skirtHalf(coat.body.getChild("skirt_l"), pose.leftLeg, pose.body, bx, cos, sin);
        }

        private static void skirtHalf(ModelPart half, ModelPart leg, ModelPart body, float bx, float cos, float sin) {
            float dy = leg.y - body.y, dz = leg.z - body.z;
            half.x = leg.x - body.x;
            half.y = dy * cos + dz * sin;
            half.z = -dy * sin + dz * cos;
            half.xRot = leg.xRot - bx;
            half.yRot = leg.yRot;
            half.zRot = leg.zRot;
        }

        @SubscribeEvent
        public static void registerExtensions(RegisterClientExtensionsEvent event) {
            event.registerItem(new IClientItemExtensions() {
                @Override
                public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                    HumanoidModel<?> m = slot == EquipmentSlot.LEGS ? innerModel : outerModel;
                    if (m == null) return original;
                    if (slot == EquipmentSlot.CHEST) swingSkirt(original, m);
                    return m;
                }
            }, ModRegistry.USHANKA.get(), ModRegistry.GREATCOAT.get(), ModRegistry.WOOL_TROUSERS.get(), ModRegistry.JACKBOOTS.get());
        }
    }

    @EventBusSubscriber(modid = ColdMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent
        public static void tooltip(ItemTooltipEvent event) {
            ItemStack stack = event.getItemStack();
            if (stack.getItem() instanceof ArmorItem) {
                double v = ColdConfig.insulation(stack);
                if (v != 0) {
                    double shown = ColdConfig.FAHRENHEIT.get() ? v * 1.8 : v;
                    event.getToolTip().add(1, v > 0
                            ? Component.literal(String.format("❄ Warmth +%.0f°", shown)).withStyle(ChatFormatting.GOLD)
                            : Component.literal(String.format("❄ Cold metal %.0f°", shown)).withStyle(ChatFormatting.AQUA));
                }
            } else if (ColdConfig.isHotFood(stack)) {
                event.getToolTip().add(1, Component.literal("Hot meal: warms you up for a while").withStyle(ChatFormatting.GOLD));
            }
        }

        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = mc.level;
            if (level == null || mc.isPaused() || level.dimension() != Level.OVERWORLD) return;
            if (!ColdConfig.ENABLED.get()) return;
            for (Player p : level.players()) {
                if (!p.isAlive() || p.isInvisible() || p.isUnderWater()) continue;
                if (p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) continue;
                if (p.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 32 * 32) continue;
                int period = p.isSprinting() ? 25 : 55;
                if ((p.tickCount + p.getId() * 13) % period != 0) continue;
                if (!level.canSeeSky(BlockPos.containing(p.getEyePosition()))) continue;
                Vec3 look = p.getLookAngle();
                Vec3 mouth = p.getEyePosition().add(look.scale(0.32)).add(0, -0.12, 0);
                for (int i = 0; i < 4; i++) {
                    level.addParticle(ParticleTypes.WHITE_SMOKE,
                            mouth.x + (level.random.nextDouble() - 0.5) * 0.06,
                            mouth.y + (level.random.nextDouble() - 0.5) * 0.06,
                            mouth.z + (level.random.nextDouble() - 0.5) * 0.06,
                            look.x * 0.035, 0.012 + look.y * 0.02, look.z * 0.035);
                }
            }
        }
    }
}
