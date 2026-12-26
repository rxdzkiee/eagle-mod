package com.eagle.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class EagleHudRenderer {
    private final EagleConfig config;
    private String text;
    private long expiresAt;

    public EagleHudRenderer(EagleConfig config) {
        this.config = config;
    }

    public void show(String message) {
        if (Minecraft.getMinecraft().theWorld != null) {
            text = message;
            expiresAt = Minecraft.getSystemTime() + config.hudDurationMs;
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || text == null) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || Minecraft.getSystemTime() >= expiresAt) {
            text = null;
            return;
        }
        FontRenderer font = mc.fontRendererObj;
        int x = (event.resolution.getScaledWidth() - font.getStringWidth(text)) / 2;
        // Above the vanilla action bar and held-item name.
        int y = event.resolution.getScaledHeight() - 84;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        font.drawStringWithShadow(text, x, y, 0xFFFFFF);
        GlStateManager.disableBlend();
    }
}
