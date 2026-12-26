package uk.bendiebuildstudios.superaussietimerteller;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.Locale;

public final class ClockSettingsScreen extends Screen {
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFFD54F, 0xFF80D8FF, 0xFF80FF80, 0xFFFF8080, 0xFFD6A8FF};
    private static final String[][] REGIONS = {
            {"Sydney / NSW", "Australia/Sydney"}, {"Queensland / Brisbane", "Australia/Brisbane"},
            {"Victoria / Melbourne", "Australia/Melbourne"}, {"South Australia / Adelaide", "Australia/Adelaide"},
            {"Northern Territory / Darwin", "Australia/Darwin"}, {"Western Australia / Perth", "Australia/Perth"},
            {"Tasmania / Hobart", "Australia/Hobart"}, {"ACT / Canberra", "Australia/Sydney"},
            {"UK / London", "Europe/London"}, {"Server / California", "America/Los_Angeles"},
            {"Local computer time", ZoneId.systemDefault().getId()}
    };
    private static final float MIN_SIZE = 0.5f, MAX_SIZE = 2.5f;
    private static final DateTimeFormatter[] TIME_FORMATS = {
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("h:mm a").toFormatter(Locale.ROOT),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("h a").toFormatter(Locale.ROOT),
            DateTimeFormatter.ofPattern("H:mm", Locale.ROOT),
            DateTimeFormatter.ofPattern("H", Locale.ROOT)
    };
    private boolean draggingSize;
    private boolean timeFieldFocused;
    private String reminderInput = "";
    private String statusMessage = "";
    private int reminderRegionIndex;

    public ClockSettingsScreen() {
        super(Component.literal("SuperAussieTimerTeller Settings"));
        reminderRegionIndex = regionIndexFor(ClockSettings.zone);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int c = graphics.guiWidth() / 2, top = Math.max(12, graphics.guiHeight() / 2 - 205);
        graphics.fill(c - 170, top, c + 170, top + 410, 0xF0202028);
        graphics.fill(c - 170, top, c + 170, top + 2, 0xFFFFD54F);
        graphics.text(Minecraft.getInstance().font, "SuperAussieTimerTeller", c - 91, top + 10, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font, "🇦🇺", c - 28, top + 31, 0xFFFFFFFF, false);

        graphics.text(Minecraft.getInstance().font, "CLOCK & DISPLAY", c - 130, top + 76, 0xFFFFD54F, true);
        graphics.text(Minecraft.getInstance().font, "Time zone: " + regionName(), c - 145, top + 101, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font, "[ Change ]", c + 72, top + 101, 0xFF80D8FF, true);
        graphics.text(Minecraft.getInstance().font, "Clock colour: " + colorName(), c - 145, top + 129, 0xFFFFFFFF, true);
        graphics.fill(c + 112, top + 125, c + 138, top + 146, ClockSettings.color);
        graphics.text(Minecraft.getInstance().font, "Position: " + cornerName(), c - 145, top + 157, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font, "[ Change ]", c + 72, top + 157, 0xFF80D8FF, true);
        graphics.text(Minecraft.getInstance().font, "Size: " + String.format(Locale.ROOT, "%.2fx", ClockSettings.size), c - 145, top + 187, 0xFFFFFFFF, true);
        int left = c - 145, right = c + 145, sliderY = top + 214;
        graphics.fill(left, sliderY, right, sliderY + 6, 0xFF555555);
        int knob = left + Math.round((ClockSettings.size - MIN_SIZE) / (MAX_SIZE - MIN_SIZE) * (right - left));
        graphics.fill(knob - 3, sliderY - 4, knob + 3, sliderY + 10, 0xFFFFFFFF);

        graphics.fill(c - 150, top + 239, c + 150, top + 240, 0xFF666666);
        graphics.text(Minecraft.getInstance().font, "REMINDERS", c - 130, top + 250, 0xFFFFD54F, true);
        graphics.text(Minecraft.getInstance().font, "Time (e.g. 7 PM, 7:30 PM or 19:30):", c - 145, top + 273, 0xFFFFFFFF, false);
        graphics.fill(c - 145, top + 289, c + 145, top + 313, timeFieldFocused ? 0xFF40566B : 0xFF303038);
        graphics.fill(c - 145, top + 289, c + 145, top + 290, timeFieldFocused ? 0xFF80D8FF : 0xFF777777);
        String shownInput = reminderInput.isEmpty() ? "Click here and type a time..." : reminderInput;
        graphics.text(Minecraft.getInstance().font, shownInput + (timeFieldFocused ? "_" : ""), c - 138, top + 297, reminderInput.isEmpty() ? 0xFFAAAAAA : 0xFFFFFFFF, false);
        graphics.text(Minecraft.getInstance().font, "Reminder zone: " + REGIONS[reminderRegionIndex][0], c - 145, top + 326, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font, "[ Change ]", c + 82, top + 326, 0xFF80D8FF, true);
        graphics.fill(c - 145, top + 348, c - 28, top + 372, 0xFF285B38);
        graphics.text(Minecraft.getInstance().font, "Add reminder", c - 135, top + 355, 0xFFB8FFCB, true);
        graphics.fill(c + 12, top + 348, c + 145, top + 372, 0xFF642F32);
        graphics.text(Minecraft.getInstance().font, "Cancel reminder", c + 18, top + 355, 0xFFFFC0C0, true);

        String currentReminder = ClockSettings.reminderTarget == null ? "No reminder scheduled" :
                "Scheduled: " + ClockSettings.reminderTimeText + " (" + ClockSettings.reminderRegion + ")";
        graphics.text(Minecraft.getInstance().font, currentReminder, c - 145, top + 380, 0xFFE0E0E0, false);
        if (!statusMessage.isEmpty()) graphics.text(Minecraft.getInstance().font, statusMessage, c - 145, top + 394, 0xFFFFD54F, false);
        graphics.text(Minecraft.getInstance().font, "[ Done ]", c + 116, top + 394, 0xFF80FF80, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        int c = width / 2, top = Math.max(12, height / 2 - 205);
        if (my >= top + 92 && my <= top + 117 && mx >= c - 155 && mx <= c + 150) {
            cycleClockRegion(); return true;
        }
        if (my >= top + 120 && my <= top + 150 && mx >= c - 155 && mx <= c + 150) {
            cycleColor(); return true;
        }
        if (my >= top + 148 && my <= top + 177 && mx >= c - 155 && mx <= c + 150) {
            ClockSettings.corner = (ClockSettings.corner + 1) % 4; ClockSettings.save(); return true;
        }
        if (my >= top + 202 && my <= top + 229 && mx >= c - 155 && mx <= c + 155) {
            draggingSize = true; updateSize(mx, c); return true;
        }
        if (my >= top + 286 && my <= top + 316 && mx >= c - 150 && mx <= c + 150) {
            timeFieldFocused = true; return true;
        }
        timeFieldFocused = false;
        if (my >= top + 315 && my <= top + 341 && mx >= c - 155 && mx <= c + 155) {
            reminderRegionIndex = (reminderRegionIndex + 1) % REGIONS.length; return true;
        }
        if (my >= top + 344 && my <= top + 376) {
            if (mx >= c - 150 && mx <= c - 20) addReminder();
            else if (mx >= c + 5 && mx <= c + 150) {
                ClockSettings.reminderTarget = null;
                ClockSettings.reminderRegion = "";
                ClockSettings.reminderTimeText = "";
                ClockSettings.save();
                statusMessage = "Reminder cancelled.";
            }
            return true;
        }
        if (my >= top + 385 && my <= top + 410 && mx >= c + 95) { onClose(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (timeFieldFocused) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { addReminder(); return true; }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!reminderInput.isEmpty()) reminderInput = reminderInput.substring(0, reminderInput.length() - 1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) { timeFieldFocused = false; return true; }
            if (event.hasControlDown() && key == GLFW.GLFW_KEY_A) return true;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (timeFieldFocused && event.isAllowedChatCharacter() && reminderInput.length() < 24) {
            reminderInput += event.codepointAsString();
            return true;
        }
        return super.charTyped(event);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingSize && event.button() == 0) { updateSize(event.x(), width / 2); return true; }
        return super.mouseDragged(event, dragX, dragY);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) { draggingSize = false; return super.mouseReleased(event); }

    private void addReminder() {
        LocalTime parsed = parseTime(reminderInput);
        if (parsed == null) {
            statusMessage = "Invalid time. Try 7 PM, 7:30 PM or 19:30.";
            return;
        }
        ZoneId zone = ZoneId.of(REGIONS[reminderRegionIndex][1]);
        ZonedDateTime target = ZonedDateTime.now(zone).toLocalDate().atTime(parsed).atZone(zone);
        if (!target.toInstant().isAfter(Instant.now())) target = target.plusDays(1);
        ClockSettings.reminderTarget = target.toInstant();
        ClockSettings.reminderRegion = REGIONS[reminderRegionIndex][0];
        ClockSettings.reminderTimeText = parsed.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ROOT));
        ClockSettings.save();
        reminderInput = "";
        timeFieldFocused = false;
        statusMessage = "Reminder added!";
    }

    private LocalTime parseTime(String value) {
        String v = value.trim().toUpperCase(Locale.ROOT);
        if (v.matches("\\d{1,2}")) {
            int hour = Integer.parseInt(v);
            return hour >= 0 && hour <= 23 ? LocalTime.of(hour, 0) : null;
        }
        for (DateTimeFormatter formatter : TIME_FORMATS) {
            try { return LocalTime.parse(v, formatter); } catch (RuntimeException ignored) { }
        }
        return null;
    }

    private void cycleClockRegion() {
        int index = regionIndexFor(ClockSettings.zone);
        String[] next = REGIONS[(index + 1) % REGIONS.length];
        ClockSettings.zone = ZoneId.of(next[1]);
        ClockSettings.regionName = next[0];
        ClockSettings.save();
    }
    private int regionIndexFor(ZoneId zone) {
        for (int i = 0; i < REGIONS.length; i++) if (REGIONS[i][1].equals(zone.getId())) return i;
        return 0;
    }
    private void cycleColor() {
        int index = 0;
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == ClockSettings.color) index = i;
        ClockSettings.color = COLORS[(index + 1) % COLORS.length];
        ClockSettings.save();
    }
    private void updateSize(double x, int c) {
        float f = (float)Math.max(0, Math.min(1, (x - (c - 145)) / 290.0));
        ClockSettings.size = MIN_SIZE + f * (MAX_SIZE - MIN_SIZE);
        ClockSettings.save();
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
