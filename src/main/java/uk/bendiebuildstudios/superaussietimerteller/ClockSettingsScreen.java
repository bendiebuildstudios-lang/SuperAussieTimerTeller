package uk.bendiebuildstudios.superaussietimerteller;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ClockSettingsScreen extends Screen {
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFFD54F, 0xFF80D8FF, 0xFF80FF80, 0xFFFF8080, 0xFFD6A8FF};
    private static final float MIN_SIZE = 0.5f;
    private static final float MAX_SIZE = 2.5f;
    private boolean draggingSize;

    public ClockSettingsScreen() {
        super(Component.literal("SuperAussieTimerTeller Settings"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int center = graphics.guiWidth() / 2;
        int top = graphics.guiHeight() / 2 - 82;
        graphics.fill(center - 125, top - 18, center + 125, top + 174, 0xE8202028);
        graphics.text(Minecraft.getInstance().font, "SuperAussieTimerTeller", center - 83, top - 5, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font, "Clock colour: " + colorName(), center - 105, top + 27, 0xFFFFFFFF, true);
        graphics.fill(center + 78, top + 21, center + 104, top + 43, ClockSettings.color);
        graphics.text(Minecraft.getInstance().font, "Position: " + cornerName(), center - 105, top + 61, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font, "[ Change corner ]", center + 20, top + 61, 0xFF80D8FF, true);
        graphics.text(Minecraft.getInstance().font, "Size: " + String.format("%.2fx", ClockSettings.size), center - 105, top + 95, 0xFFFFFFFF, true);
        int barLeft = center - 105;
        int barRight = center + 105;
        int barY = top + 121;
        graphics.fill(barLeft, barY, barRight, barY + 6, 0xFF555555);
        int knob = barLeft + Math.round((ClockSettings.size - MIN_SIZE) / (MAX_SIZE - MIN_SIZE) * (barRight - barLeft));
        graphics.fill(knob - 3, barY - 4, knob + 3, barY + 10, 0xFFFFFFFF);
        graphics.text(Minecraft.getInstance().font, "[ Done ]", center - 22, top + 148, 0xFF80FF80, true);
        graphics.text(Minecraft.getInstance().font, "Drag size: 0.5x (small) to 2.5x (large).", center - 105, top + 166, 0xFFB0B0B0, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        int center = width / 2;
        int top = height / 2 - 82;
        if (mouseY >= top + 20 && mouseY <= top + 45 && mouseX >= center - 110 && mouseX <= center + 110) {
            int index = 0;
            for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == ClockSettings.color) index = i;
            ClockSettings.color = COLORS[(index + 1) % COLORS.length];
            ClockSettings.save();
            return true;
        }
        if (mouseY >= top + 55 && mouseY <= top + 82 && mouseX >= center - 110 && mouseX <= center + 110) {
            ClockSettings.corner = (ClockSettings.corner + 1) % 4;
            ClockSettings.save();
            return true;
        }
        if (mouseY >= top + 111 && mouseY <= top + 136 && mouseX >= center - 110 && mouseX <= center + 110) {
            draggingSize = true;
            updateSize(mouseX, center);
            return true;
        }
        if (mouseY >= top + 142 && mouseY <= top + 164) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingSize && event.button() == 0) {
            updateSize(event.x(), width / 2);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingSize = false;
        return super.mouseReleased(event);
    }

    private void updateSize(double mouseX, int center) {
        float fraction = (float) Math.max(0, Math.min(1, (mouseX - (center - 105)) / 210.0));
        ClockSettings.size = MIN_SIZE + fraction * (MAX_SIZE - MIN_SIZE);
        ClockSettings.save();
    }

    private String colorName() {
        return switch (ClockSettings.color) {
            case 0xFFFFD54F -> "Gold";
            case 0xFF80D8FF -> "Sky";
            case 0xFF80FF80 -> "Green";
            case 0xFFFF8080 -> "Red";
            case 0xFFD6A8FF -> "Lilac";
            default -> "White";
        };
    }

    private String cornerName() {
        return switch (ClockSettings.corner) {
            case 1 -> "Top-left";
            case 2 -> "Bottom-right";
            case 3 -> "Bottom-left";
            default -> "Top-right";
        };
    }

    @Override
    public void onClose() {
        ClockSettings.save();
        Minecraft.getInstance().gui.setScreen(null);
    }
}
