package com.enchanttracker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudPositionScreen extends Screen {
    private static final int HANDLE_SIZE = 8;

    private boolean dragging = false;
    private boolean resizing = false;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;

    public HudPositionScreen() {
        super(Component.literal("Move Enchant Tracker HUD"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0x66000000);

        TrackerConfig cfg = TrackerConfig.INSTANCE;
        float scale = EnchantTrackerHud.getEffectiveScale(cfg, this.width, this.height);
        int scaledW = EnchantTrackerHud.getScaledWidth(cfg, this.width, this.height);
        int scaledH = EnchantTrackerHud.getScaledHeight(cfg, this.width, this.height);
        int hudX = EnchantTrackerHud.getDrawX(cfg, this.width, this.height);
        int hudY = EnchantTrackerHud.getDrawY(cfg, this.width, this.height);

        String hint = "Drag box to move — Drag bottom-right corner to resize — ESC to save";
        int hintWidth = this.font.width(hint);
        graphics.text(this.font, hint, (this.width - hintWidth) / 2, 16, 0xFFFFFFFF, true);

        int scalePct = Math.round(cfg.hudScale * 100);
        String coords = "Position: " + Math.round(cfg.hudXPercent * 100) + "%, "
                + Math.round(cfg.hudYPercent * 100) + "% | Size: " + scalePct + "%";
        int coordsWidth = this.font.width(coords);
        graphics.text(this.font, coords, (this.width - coordsWidth) / 2, 28, 0xFFAAAAAA, true);

        EnchantTrackerHud.drawBox(graphics, this.font, hudX, hudY, scale, cfg, true);

        int borderColor = (this.dragging || this.resizing) ? 0xFF55FF55 : 0xAAFFFFFF;
        int x1 = hudX - 1;
        int y1 = hudY - 1;
        int x2 = hudX + scaledW + 1;
        int y2 = hudY + scaledH + 1;
        graphics.fill(x1, y1, x2, y1 + 1, borderColor);
        graphics.fill(x1, y2 - 1, x2, y2, borderColor);
        graphics.fill(x1, y1, x1 + 1, y2, borderColor);
        graphics.fill(x2 - 1, y1, x2, y2, borderColor);

        // Bottom-right resize handle
        int handleColor = this.resizing ? 0xFF55FF55 : 0xFF55FFFF;
        graphics.fill(x2 - HANDLE_SIZE, y2 - HANDLE_SIZE, x2 + 1, y2 + 1, handleColor);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        TrackerConfig cfg = TrackerConfig.INSTANCE;
        int scaledW = EnchantTrackerHud.getScaledWidth(cfg, this.width, this.height);
        int scaledH = EnchantTrackerHud.getScaledHeight(cfg, this.width, this.height);
        int hudX = EnchantTrackerHud.getDrawX(cfg, this.width, this.height);
        int hudY = EnchantTrackerHud.getDrawY(cfg, this.width, this.height);
        int mx = (int) event.x();
        int my = (int) event.y();

        int cornerX = hudX + scaledW;
        int cornerY = hudY + scaledH;

        // Grab bottom-right resize handle
        if (mx >= cornerX - HANDLE_SIZE - 2 && mx <= cornerX + 4
                && my >= cornerY - HANDLE_SIZE - 2 && my <= cornerY + 4) {
            this.resizing = true;
            this.dragging = false;
            this.setDragging(true);
            return true;
        }

        // Grab inside the box to drag (clicking outside does nothing)
        boolean insideBox = mx >= hudX && mx <= cornerX && my >= hudY && my <= cornerY;
        if (insideBox) {
            this.dragging = true;
            this.resizing = false;
            this.setDragging(true);
            this.dragOffsetX = mx - hudX;
            this.dragOffsetY = my - hudY;
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (handlePointerMove(event.x(), event.y())) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        handlePointerMove(mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    private boolean handlePointerMove(double mouseX, double mouseY) {
        if (this.resizing) {
            TrackerConfig cfg = TrackerConfig.INSTANCE;
            int hudX = EnchantTrackerHud.getDrawX(cfg, this.width, this.height);
            float windowFactor = EnchantTrackerHud.getWindowScaleFactor(this.width, this.height);
            float desiredWidth = Math.max(40, (float) (mouseX - hudX));
            float newScale = desiredWidth / (EnchantTrackerHud.BOX_WIDTH * windowFactor);
            cfg.hudScale = Math.clamp(newScale, 0.5f, 2.5f);
            return true;
        }
        if (this.dragging) {
            updatePosition((int) mouseX, (int) mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.dragging || this.resizing) {
            this.dragging = false;
            this.resizing = false;
            this.setDragging(false);
            TrackerConfig.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    private void updatePosition(int mouseX, int mouseY) {
        TrackerConfig cfg = TrackerConfig.INSTANCE;
        int scaledW = EnchantTrackerHud.getScaledWidth(cfg, this.width, this.height);
        int scaledH = EnchantTrackerHud.getScaledHeight(cfg, this.width, this.height);
        int maxX = Math.max(1, this.width - scaledW);
        int maxY = Math.max(1, this.height - scaledH);

        int newX = Math.clamp(mouseX - this.dragOffsetX, 0, maxX);
        int newY = Math.clamp(mouseY - this.dragOffsetY, 0, maxY);

        cfg.hudXPercent = (float) newX / maxX;
        cfg.hudYPercent = (float) newY / maxY;
    }

    @Override
    public void onClose() {
        TrackerConfig.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}