package com.enchanttracker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class EnchantTrackerHud {
    public static final int BOX_WIDTH = 164;
    private static final int PADDING = 6;
    private static final int ROW_HEIGHT = 28;
    private static final int EMPTY_HEIGHT = 24;

    public static int getBoxHeight(TrackerConfig cfg) {
        if (cfg.entries.isEmpty()) return EMPTY_HEIGHT;
        return PADDING + (cfg.entries.size() * ROW_HEIGHT) + 2;
    }

    public static float getWindowScaleFactor(int screenWidth, int screenHeight) {
        float wFactor = screenWidth / 480.0f;
        float hFactor = screenHeight / 270.0f;
        return Math.clamp(Math.min(1.0f, Math.min(wFactor, hFactor)), 0.45f, 1.0f);
    }

    public static float getEffectiveScale(TrackerConfig cfg, int screenWidth, int screenHeight) {
        float userScale = (cfg.hudScale < 0.5f || cfg.hudScale > 2.5f) ? 1.0f : cfg.hudScale;
        return userScale * getWindowScaleFactor(screenWidth, screenHeight);
    }

    public static int getScaledWidth(TrackerConfig cfg, int screenWidth, int screenHeight) {
        return Math.max(40, Math.round(BOX_WIDTH * getEffectiveScale(cfg, screenWidth, screenHeight)));
    }

    public static int getScaledHeight(TrackerConfig cfg, int screenWidth, int screenHeight) {
        return Math.max(18, Math.round(getBoxHeight(cfg) * getEffectiveScale(cfg, screenWidth, screenHeight)));
    }

    public static int getDrawX(TrackerConfig cfg, int screenWidth, int screenHeight) {
        int scaledW = getScaledWidth(cfg, screenWidth, screenHeight);
        int maxX = Math.max(0, screenWidth - scaledW);
        return Math.round(Math.clamp(cfg.hudXPercent, 0.0f, 1.0f) * maxX);
    }

    public static int getDrawY(TrackerConfig cfg, int screenWidth, int screenHeight) {
        int scaledH = getScaledHeight(cfg, screenWidth, screenHeight);
        int maxY = Math.max(0, screenHeight - scaledH);
        return Math.round(Math.clamp(cfg.hudYPercent, 0.0f, 1.0f) * maxY);
    }

    public static void render(GuiGraphicsExtractor graphics) {
        TrackerConfig cfg = TrackerConfig.INSTANCE;
        if (!cfg.enabled || cfg.entries.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden()) return;

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        float scale = getEffectiveScale(cfg, screenW, screenH);
        int drawX = getDrawX(cfg, screenW, screenH);
        int drawY = getDrawY(cfg, screenW, screenH);

        drawBox(graphics, mc.font, drawX, drawY, scale, cfg, false);
    }

    public static void drawBox(GuiGraphicsExtractor graphics, Font font, int x, int y, float scale,
                               TrackerConfig cfg, boolean editing) {
        int height = getBoxHeight(cfg);
        boolean anyReady = cfg.entries.stream().anyMatch(e -> e.current >= Math.max(1, e.target));

        int bgColor = 0xB8181A24;
        int borderColor = editing ? 0xFF55FFFF : (anyReady ? 0xFF55FF55 : 0xFF3E445B);

        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);

        // Background + border
        graphics.fill(0, 0, BOX_WIDTH, height, bgColor);
        graphics.fill(0, 0, BOX_WIDTH, 1, borderColor);
        graphics.fill(0, height - 1, BOX_WIDTH, height, borderColor);
        graphics.fill(0, 0, 1, height, borderColor);
        graphics.fill(BOX_WIDTH - 1, 0, BOX_WIDTH, height, borderColor);

        if (cfg.entries.isEmpty()) {
            graphics.text(font, "Use /etrack add <name> ...", PADDING, 8, 0xFFB8C0D9, true);
            graphics.pose().popMatrix();
            return;
        }

        int rowY = PADDING;
        int barWidth = BOX_WIDTH - (PADDING * 2);

        for (TrackerConfig.EnchantEntry entry : cfg.entries) {
            int current = entry.current;
            int target = Math.max(1, entry.target);
            int remaining = Math.max(0, target - current);
            boolean ready = current >= target;

            String title = entry.name.toUpperCase();
            String rightText = ready ? "READY!" : remaining + " left (" + current + "/" + target + ")";
            int rightWidth = font.width(rightText);

            graphics.text(font, title, PADDING, rowY, 0xFFFFD166, true);
            graphics.text(font, rightText, BOX_WIDTH - rightWidth - PADDING, rowY,
                    ready ? 0xFF55FF55 : 0xFFFFFFFF, true);

            int barX = PADDING;
            int barY = rowY + 12;
            int barHeight = 5;
            float pct = Math.min(1.0f, (float) current / target);
            int filled = Math.round(barWidth * pct);

            graphics.fill(barX, barY, barX + barWidth, barY + barHeight, 0xFF2B2F40);
            if (filled > 0) {
                graphics.fill(barX, barY, barX + filled, barY + barHeight,
                        ready ? 0xFF55FF55 : 0xFF4CC9F0);
            }

            rowY += ROW_HEIGHT;
        }

        graphics.pose().popMatrix();
    }
}