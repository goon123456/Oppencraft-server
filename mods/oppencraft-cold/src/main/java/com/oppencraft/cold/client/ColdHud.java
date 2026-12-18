package com.oppencraft.cold.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.oppencraft.cold.ColdConfig;
import com.oppencraft.cold.ColdHandler;
import com.oppencraft.cold.ColdPayload;
import com.oppencraft.cold.ModRegistry;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class ColdHud {
    private ColdHud() {}

    private static final ResourceLocation BACK = ModRegistry.id("textures/gui/thermometer_back.png");
    private static final ResourceLocation FILL = ModRegistry.id("textures/gui/thermometer_fill.png");
    private static final ResourceLocation FRONT = ModRegistry.id("textures/gui/thermometer_front.png");
    private static final ResourceLocation DROP = ModRegistry.id("textures/gui/wet_drop.png");

    private static final int TW = 40, TH = 88;
    private static final int COL_TOP = 6, COL_BOTTOM = 66;

    private static float shown = ColdHandler.NORMAL;

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        ColdPayload p = ColdPayload.latest;
        if (p == null || !p.active() || mc.player == null || mc.options.hideGui || mc.player.isSpectator()
                || !mc.player.isAlive()) return;

        shown += (p.body() - shown) * 0.08F;
        float body = shown;
        int stage = ColdHandler.stageFor(p.body());

        int x = g.guiWidth() / 2 + 91 + 6;
        if (mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) x += 29;
        int y = g.guiHeight() - 22;

        float frac = Mth.clamp((body - ColdHandler.MIN) / (ColdHandler.NORMAL - ColdHandler.MIN), 0.0F, 1.0F);
        int cut = Math.round(COL_BOTTOM - frac * (COL_BOTTOM - COL_TOP));

        float t = Mth.clamp((body - 29.0F) / 8.0F, 0.0F, 1.0F);
        float r = Mth.lerp(t, 0.35F, 0.92F), gr = Mth.lerp(t, 0.72F, 0.20F), b = Mth.lerp(t, 1.00F, 0.16F);

        float flash = 1.0F;
        if (stage == 3) flash = 0.55F + 0.45F * Mth.sin((mc.player.tickCount + delta.getGameTimeDeltaPartialTick(false)) * 0.5F);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.25F, 0.25F, 1.0F);
        g.blit(BACK, 0, 0, 0, 0, TW, TH, TW, TH);
        g.setColor(r * flash + (1 - flash), gr * flash, b * flash, 1.0F);
        g.blit(FILL, 0, cut, 0, cut, TW, TH - cut, TW, TH);
        g.setColor(1, 1, 1, 1);
        g.blit(FRONT, 0, 0, 0, 0, TW, TH, TW, TH);
        g.pose().popPose();

        Font font = mc.font;
        int[] colors = {0xFFFFFF, 0x9FE3FF, 0x6FB8FF, 0xFF5544};
        String num = String.format("%.1f°", ColdConfig.toDisplay(p.body()));
        int tx = x + 12;
        g.drawString(font, num, tx, y + 3, colors[stage], true);

        float c = p.change();
        String arrows = "";
        int arrowColor = 0;
        if (c < -0.002F) {
            int n = c < -0.2F ? 3 : c < -0.06F ? 2 : 1;
            arrows = "▼".repeat(n);
            arrowColor = n == 3 ? 0xFF5544 : 0x7FD0FF;
        } else if (c > 0.002F) {
            int n = c > 0.2F ? 3 : c > 0.06F ? 2 : 1;
            arrows = "▲".repeat(n);
            arrowColor = 0xFFA040;
        }
        if (!arrows.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(tx, y + 13, 0);
            g.pose().scale(0.75F, 0.75F, 1.0F);
            g.drawString(font, arrows, 0, 0, arrowColor, true);
            g.pose().popPose();
        }

        if (p.wet() > 0.02F) {
            int dx = tx + font.width(num) + 2;
            RenderSystem.enableBlend();
            g.setColor(1, 1, 1, 0.35F + 0.65F * p.wet());
            g.pose().pushPose();
            g.pose().translate(dx, y + 3, 0);
            g.pose().scale(0.25F, 0.25F, 1.0F);
            g.blit(DROP, 0, 0, 0, 0, 28, 36, 28, 36);
            g.pose().popPose();
            g.setColor(1, 1, 1, 1);
        }
        RenderSystem.disableBlend();
    }
}
