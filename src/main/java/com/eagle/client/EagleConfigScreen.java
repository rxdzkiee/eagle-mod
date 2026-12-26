package com.eagle.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class EagleConfigScreen extends GuiScreen {
    private static final int ENABLED = 0, GROUND = 1, BLOCK = 2, BACKWARD = 3, RIGHT_CLICK = 4;
    private static final int OFFSET_MIN = 10, OFFSET_MAX = 11, PITCH = 12;
    private static final int DELAY_MIN = 20, DELAY_MAX = 21, HOLD = 22;
    private static final int KEY = 30, DONE = 40, CANCEL = 41, RESET = 42;

    private static final int COLUMN = 150, GAP = 10, ROW = 22, TOP = 24, FOOTER = 32;
    private static final int CONTENT_HEIGHT = 204;

    private final EagleConfig active;
    private final EagleConfig draft;
    private final EagleController controller;

    private final List<Entry> entries = new ArrayList<Entry>();
    private Slider dragging;
    private boolean capturingKey;
    private String message = "";
    private int scroll;

    public EagleConfigScreen(EagleConfig active, EagleController controller) {
        this.active = active;
        this.draft = active.copy();
        this.controller = controller;
    }

    /** A button or heading at a fixed position inside the scrolling area. */
    private static final class Entry {
        final GuiButton button;
        final String heading;
        final int x, y;

        Entry(GuiButton button, String heading, int x, int y) {
            this.button = button;
            this.heading = heading;
            this.x = x;
            this.y = y;
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        entries.clear();
        dragging = null;

        int left = width / 2 - COLUMN - GAP / 2;
        int right = width / 2 + GAP / 2;

        heading("General", left, 0);
        int y = 12;
        for (int id = ENABLED; id <= RIGHT_CLICK; id++, y += ROW) {
            scrolling(new GuiButton(id, left, 0, COLUMN, 20, ""), left, y);
        }
        heading("Sneak Timing", left, y + 4);
        y += 16;
        slider(DELAY_MIN, left, y, EagleConfig.DELAY_LOW, EagleConfig.DELAY_HIGH, 1);
        slider(DELAY_MAX, left, y + ROW, EagleConfig.DELAY_LOW, EagleConfig.DELAY_HIGH, 1);
        slider(HOLD, left, y + ROW * 2, EagleConfig.HOLD_LOW, EagleConfig.HOLD_HIGH, 1);

        heading("Edge Detection", right, 0);
        slider(OFFSET_MIN, right, 12, EagleConfig.OFFSET_LOW, EagleConfig.OFFSET_HIGH, 0.01D);
        slider(OFFSET_MAX, right, 12 + ROW, EagleConfig.OFFSET_LOW, EagleConfig.OFFSET_HIGH, 0.01D);
        slider(PITCH, right, 12 + ROW * 2, EagleConfig.PITCH_LOW, EagleConfig.PITCH_HIGH, 1);
        heading("Keybinding", right, 82);
        scrolling(new GuiButton(KEY, right, 0, COLUMN, 20, ""), right, 94);

        int third = (COLUMN * 2 + GAP - 8) / 3;
        buttonList.add(new GuiButton(DONE, left, height - 26, third, 20, "Done"));
        buttonList.add(new GuiButton(CANCEL, left + third + 4, height - 26, third, 20, "Cancel"));
        buttonList.add(new GuiButton(RESET, left + (third + 4) * 2, height - 26, third, 20, "Reset Defaults"));

        refreshLabels();
        applyScroll();
    }

    private void heading(String text, int x, int y) {
        entries.add(new Entry(null, text, x, y));
    }

    private void scrolling(GuiButton button, int x, int y) {
        buttonList.add(button);
        entries.add(new Entry(button, null, x, y));
    }

    private void slider(int id, int x, int y, double low, double high, double step) {
        scrolling(new Slider(id, x, low, high, step), x, y);
    }

    private int maxScroll() {
        return Math.max(0, CONTENT_HEIGHT - (height - TOP - FOOTER));
    }

    private void applyScroll() {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        for (Entry entry : entries) {
            if (entry.button != null) {
                int y = TOP + entry.y - scroll;
                entry.button.yPosition = y;
                entry.button.visible = y >= TOP && y + entry.button.height <= height - FOOTER;
            }
        }
    }

    private double valueOf(int id) {
        switch (id) {
            case OFFSET_MIN: return draft.edgeOffsetMin;
            case OFFSET_MAX: return draft.edgeOffsetMax;
            case PITCH: return draft.minPitch;
            case DELAY_MIN: return draft.releaseDelayMinTicks;
            case DELAY_MAX: return draft.releaseDelayMaxTicks;
            case HOLD: return draft.minHoldTicks;
            default: throw new IllegalArgumentException("Unknown slider " + id);
        }
    }

    /** Dragging one end of a min/max pair past the other pushes the other along. */
    private void setValue(int id, double value) {
        int whole = (int) Math.round(value);
        switch (id) {
            case OFFSET_MIN:
                draft.edgeOffsetMin = value;
                draft.edgeOffsetMax = Math.max(draft.edgeOffsetMax, value);
                break;
            case OFFSET_MAX:
                draft.edgeOffsetMax = value;
                draft.edgeOffsetMin = Math.min(draft.edgeOffsetMin, value);
                break;
            case PITCH:
                draft.minPitch = whole;
                break;
            case DELAY_MIN:
                draft.releaseDelayMinTicks = whole;
                draft.releaseDelayMaxTicks = Math.max(draft.releaseDelayMaxTicks, whole);
                break;
            case DELAY_MAX:
                draft.releaseDelayMaxTicks = whole;
                draft.releaseDelayMinTicks = Math.min(draft.releaseDelayMinTicks, whole);
                break;
            case HOLD:
                draft.minHoldTicks = whole;
                break;
            default:
                throw new IllegalArgumentException("Unknown slider " + id);
        }
        refreshLabels();
    }

    private void refreshLabels() {
        for (GuiButton button : buttonList) {
            switch (button.id) {
                case ENABLED: button.displayString = "Eagle Enabled: " + onOff(draft.enabled); break;
                case GROUND: button.displayString = "Only On Ground: " + onOff(draft.onlyOnGround); break;
                case BLOCK: button.displayString = "Only Holding Block: " + onOff(draft.onlyHoldingBlock); break;
                case BACKWARD: button.displayString = "Only Moving Backward: " + onOff(draft.onlyMovingBackward); break;
                case RIGHT_CLICK: button.displayString = "Require Right-Click: " + onOff(draft.requireRightClickHeld); break;
                case OFFSET_MIN: button.displayString = String.format(Locale.ROOT, "Edge Offset Min: %.2f blocks", draft.edgeOffsetMin); break;
                case OFFSET_MAX: button.displayString = String.format(Locale.ROOT, "Edge Offset Max: %.2f blocks", draft.edgeOffsetMax); break;
                case PITCH: button.displayString = "Min Pitch: " + Math.round(draft.minPitch) + " deg"; break;
                case DELAY_MIN: button.displayString = "Release Delay Min: " + draft.releaseDelayMinTicks + " ticks"; break;
                case DELAY_MAX: button.displayString = "Release Delay Max: " + draft.releaseDelayMaxTicks + " ticks"; break;
                case HOLD: button.displayString = "Minimum Hold: " + draft.minHoldTicks + " ticks"; break;
                case KEY:
                    button.displayString = capturingKey ? "Press any key..."
                            : "Eagle Toggle Key: " + EagleConfig.keyName(draft.toggleKeyCode);
                    break;
                default: break;
            }
        }
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id != KEY) {
            capturingKey = false;
        }
        switch (button.id) {
            case ENABLED: draft.enabled = !draft.enabled; break;
            case GROUND: draft.onlyOnGround = !draft.onlyOnGround; break;
            case BLOCK: draft.onlyHoldingBlock = !draft.onlyHoldingBlock; break;
            case BACKWARD: draft.onlyMovingBackward = !draft.onlyMovingBackward; break;
            case RIGHT_CLICK: draft.requireRightClickHeld = !draft.requireRightClickHeld; break;
            case KEY: capturingKey = true; message = "ESC unbinds"; break;
            case DONE: applyAndClose(); return;
            case CANCEL: mc.displayGuiScreen(null); return;
            case RESET: draft.resetDefaults(); message = ""; break;
            default: break;
        }
        refreshLabels();
    }

    private void applyAndClose() {
        draft.validate();
        boolean wasEnabled = active.enabled;
        active.copyFrom(draft);
        controller.setToggleKey(active.toggleKeyCode);
        active.save();
        controller.onSettingsChanged(wasEnabled);
        mc.displayGuiScreen(null);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (!capturingKey) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                mc.displayGuiScreen(null); // same as Cancel
            }
            return;
        }
        int code = keyCode == Keyboard.KEY_ESCAPE ? Keyboard.KEY_NONE : keyCode;
        // Code 0 from a non-ESC event is an unmapped key: keep waiting.
        if (keyCode == Keyboard.KEY_NONE || !EagleConfig.isValidKeyCode(code)) {
            message = "That key cannot be bound";
            return;
        }
        if (controller.isSneakKey(code)) {
            message = "That is your sneak key; pick another";
            return;
        }
        draft.toggleKeyCode = code;
        capturingKey = false;
        String conflict = controller.findConflict(code);
        message = conflict == null ? "" : "Warning: also used by " + conflict;
        refreshLabels();
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceClick) {
        if (dragging != null) {
            dragging.drag(mouseX);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        dragging = null;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && dragging == null) {
            scroll += wheel > 0 ? -ROW : ROW;
            applyScroll();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int half = COLUMN + GAP / 2 + 4;
        Gui.drawRect(width / 2 - half, 2, width / 2 + half, height - 2, 0xB0101010);
        drawCenteredString(fontRendererObj, "Eagle Settings", width / 2, 9, 0xFFFFFF);

        for (Entry entry : entries) {
            int y = TOP + entry.y - scroll;
            if (entry.heading != null && y >= TOP && y + 9 <= height - FOOTER) {
                drawString(fontRendererObj, entry.heading, entry.x, y, 0xFFD966);
            }
        }
        int messageY = TOP + 118 - scroll;
        if (!message.isEmpty() && messageY >= TOP && messageY + 9 <= height - FOOTER) {
            int x = width / 2 + GAP / 2;
            fontRendererObj.drawSplitString(message, x, messageY, COLUMN, 0xAAAAAA);
        }
        if (maxScroll() > 0) {
            int track = height - TOP - FOOTER;
            int thumb = Math.max(10, track * track / CONTENT_HEIGHT);
            int y = TOP + (track - thumb) * scroll / maxScroll();
            Gui.drawRect(width / 2 + half - 3, y, width / 2 + half - 1, y + thumb, 0xFF888888);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void onGuiClosed() {
        capturingKey = false;
        dragging = null;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private final class Slider extends GuiButton {
        private final double low, high, step;

        Slider(int id, int x, double low, double high, double step) {
            super(id, x, 0, COLUMN, 20, "");
            this.low = low;
            this.high = high;
            this.step = step;
        }

        @Override
        protected int getHoverState(boolean mouseOver) {
            return 0; // draw the dark track texture
        }

        @Override
        public boolean mousePressed(Minecraft minecraft, int mouseX, int mouseY) {
            if (!super.mousePressed(minecraft, mouseX, mouseY)) {
                return false;
            }
            dragging = this;
            drag(mouseX);
            return true;
        }

        void drag(int mouseX) {
            double fraction = (mouseX - xPosition - 4) / (double) (width - 8);
            fraction = Math.max(0.0D, Math.min(1.0D, fraction));
            double value = low + Math.round(fraction * (high - low) / step) * step;
            setValue(id, Math.round(value * 100.0D) / 100.0D);
        }

        @Override
        public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
            if (!visible) {
                return;
            }
            super.drawButton(minecraft, mouseX, mouseY);
            double fraction = (valueOf(id) - low) / (high - low);
            int knob = xPosition + (int) (fraction * (width - 8));
            Gui.drawRect(knob, yPosition, knob + 8, yPosition + height, 0xA0FFFFFF);
            // Redraw the label so the knob does not cover it.
            drawCenteredString(minecraft.fontRendererObj, displayString,
                    xPosition + width / 2, yPosition + 6, 0xFFFFFF);
        }
    }
}
