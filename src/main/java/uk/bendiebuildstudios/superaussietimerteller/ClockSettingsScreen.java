package uk.bendiebuildstudios.superaussietimerteller;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.time.ZoneId;

public final class ClockSettingsScreen extends Screen {
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFFD54F, 0xFF80D8FF, 0xFF80FF80, 0xFFFF8080, 0xFFD6A8FF};
    private static final String[][] REGIONS = {
            {"Sydney / NSW", "Australia/Sydney"}, {"Queensland / Brisbane", "Australia/Brisbane"},
            {"Victoria / Melbourne", "Australia/Melbourne"}, {"South Australia / Adelaide", "Australia/Adelaide"},
            {"Northern Territory / Darwin", "Australia/Darwin"}, {"Western Australia / Perth", "Australia/Perth"},
            {"Tasmania / Hobart", "Australia/Hobart"}, {"ACT / Canberra", "Australia/Sydney"},
            {"UK / London", "Europe/London"}, {"Server / California", "America/Los_Angeles"}
    };
    private static final float MIN_SIZE = 0.5f, MAX_SIZE = 2.5f;
    private boolean draggingSize;

    public ClockSettingsScreen() { super(Component.literal("SuperAussieTimerTeller Settings")); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int c = graphics.guiWidth() / 2, top = graphics.guiHeight() / 2 - 145;
        graphics.fill(c - 150, top, c + 150, top + 294, 0xE8202028);
        graphics.text(Minecraft.getInstance().font, "SuperAussieTimerTeller", c - 91, top + 10, 0xFFFFFFFF, true);
        // Large Australian flag heading, intentionally prominent.
        graphics.text(Minecraft.getInstance().font, "🇦🇺", c - 28, top + 31, 0xFFFFFFFF, false);
        graphics.text(Minecraft.getInstance().font, "TIME & DISPLAY SETTINGS", c - 78, top + 91, 0xFFFFD54F, true);
        graphics.text(Minecraft.getInstance().font, "Region: " + regionName(), c - 130, top + 119, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font, "[ Change region ]", c + 18, top + 119, 0xFF80D8FF, true);
        graphics.text(Minecraft.getInstance().font, "Clock colour: " + colorName(), c - 130, top + 148, 0xFFFFFFFF, true);
        graphics.fill(c + 103, top + 143, c + 129, top + 165, ClockSettings.color);
        graphics.text(Minecraft.getInstance().font, "Position: " + cornerName(), c - 130, top + 177, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font, "[ Change corner ]", c + 18, top + 177, 0xFF80D8FF, true);
        graphics.text(Minecraft.getInstance().font, "Size: " + String.format("%.2fx", ClockSettings.size), c - 130, top + 207, 0xFFFFFFFF, true);
        int left = c - 130, right = c + 130, y = top + 233;
        graphics.fill(left, y, right, y + 6, 0xFF555555);
        int knob = left + Math.round((ClockSettings.size - MIN_SIZE) / (MAX_SIZE - MIN_SIZE) * (right - left));
        graphics.fill(knob - 3, y - 4, knob + 3, y + 10, 0xFFFFFFFF);
        graphics.text(Minecraft.getInstance().font, "[ Done ]", c - 22, top + 265, 0xFF80FF80, true);
        graphics.text(Minecraft.getInstance().font, "Click region / colour / position; drag size.", c - 118, top + 281, 0xFFB0B0B0, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        int c = width / 2, top = height / 2 - 145;
        if (my >= top + 112 && my <= top + 139 && mx >= c - 140 && mx <= c + 140) {
            int index = 0;
            for (int i = 0; i < REGIONS.length; i++) if (REGIONS[i][1].equals(ClockSettings.zone.getId())) index = i;
            String[] next = REGIONS[(index + 1) % REGIONS.length];
            ClockSettings.zone = ZoneId.of(next[1]); ClockSettings.regionName = next[0];
            ClockSettings.save(); return true;
        }
        if (my >= top + 140 && my <= top + 168 && mx >= c - 140 && mx <= c + 140) {
            int index = 0;
            for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == ClockSettings.color) index = i;
            ClockSettings.color = COLORS[(index + 1) % COLORS.length]; ClockSettings.save(); return true;
        }
        if (my >= top + 169 && my <= top + 197 && mx >= c - 140 && mx <= c + 140) {
            ClockSettings.corner = (ClockSettings.corner + 1) % 4; ClockSettings.save(); return true;
        }
        if (my >= top + 222 && my <= top + 247 && mx >= c - 140 && mx <= c + 140) {
            draggingSize = true; updateSize(mx, c); return true;
        }
        if (my >= top + 257 && my <= top + 279) { onClose(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingSize && event.button() == 0) { updateSize(event.x(), width / 2); return true; }
        return super.mouseDragged(event, dragX, dragY);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) { draggingSize = false; return super.mouseReleased(event); }
    private void updateSize(double x, int c) {
        float f = (float)Math.max(0, Math.min(1, (x - (c - 130)) / 260.0));
        ClockSettings.size = MIN_SIZE + f * (MAX_SIZE - MIN_SIZE); ClockSettings.save();
    }
    private String regionName() { return ClockSettings.regionName + " (" + ClockSettings.zone.getId() + ")"; }
    private String colorName() {
        return switch (ClockSettings.color) {
            case 0xFFFFD54F -> "Gold"; case 0xFF80D8FF -> "Sky"; case 0xFF80FF80 -> "Green";
            case 0xFFFF8080 -> "Red"; case 0xFFD6A8FF -> "Lilac"; default -> "White";
        };
    }
    private String cornerName() {
        return switch (ClockSettings.corner) {
            case 1 -> "Top-left"; case 2 -> "Bottom-right"; case 3 -> "Bottom-left"; default -> "Top-right";
        };
    }
    @Override public void onClose() { ClockSettings.save(); Minecraft.getInstance().gui.setScreen(null); }
}
