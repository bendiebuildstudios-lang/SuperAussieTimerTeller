package uk.bendiebuildstudios.superaussietimerteller;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Map;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class SuperAussieTimerTeller implements ClientModInitializer {
    public static final String MOD_ID = "superaussietimerteller";
    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Map<String, String> ZONES = Map.ofEntries(
            Map.entry("aussie", "Australia/Sydney"), Map.entry("australia", "Australia/Sydney"),
            Map.entry("sydney", "Australia/Sydney"), Map.entry("nsw", "Australia/Sydney"),
            Map.entry("queensland", "Australia/Brisbane"), Map.entry("brisbane", "Australia/Brisbane"),
            Map.entry("qld", "Australia/Brisbane"), Map.entry("melbourne", "Australia/Melbourne"),
            Map.entry("victoria", "Australia/Melbourne"), Map.entry("vic", "Australia/Melbourne"),
            Map.entry("adelaide", "Australia/Adelaide"), Map.entry("southaustralia", "Australia/Adelaide"),
            Map.entry("sa", "Australia/Adelaide"), Map.entry("darwin", "Australia/Darwin"),
            Map.entry("nt", "Australia/Darwin"), Map.entry("perth", "Australia/Perth"),
            Map.entry("wa", "Australia/Perth"), Map.entry("hobart", "Australia/Hobart"),
            Map.entry("tasmania", "Australia/Hobart"), Map.entry("tas", "Australia/Hobart"),
            Map.entry("canberra", "Australia/Sydney"), Map.entry("act", "Australia/Sydney"),
            Map.entry("server", "America/Los_Angeles"), Map.entry("california", "America/Los_Angeles"),
            Map.entry("pacific", "America/Los_Angeles"), Map.entry("pst", "America/Los_Angeles"),
            Map.entry("pdt", "America/Los_Angeles"), Map.entry("uk", "Europe/London"),
            Map.entry("britain", "Europe/London"), Map.entry("local", ZoneId.systemDefault().getId())
    );
    private static final DateTimeFormatter[] TIME_FORMATS = {
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("h:mm a").toFormatter(Locale.ROOT),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("h a").toFormatter(Locale.ROOT),
            DateTimeFormatter.ofPattern("H:mm", Locale.ROOT),
            DateTimeFormatter.ofPattern("H", Locale.ROOT)
    };
    private static String cachedLabel = "Local 00:00:00";
    private static int cachedLabelWidth;
    private static long nextClockRefreshMillis;

    @Override public void onInitializeClient() {
        ClockSettings.load();
        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "clock"), (graphics, deltaTracker) -> renderClock(graphics));
        registerCommands();
    }

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("settime")
                    .then(argument("region", StringArgumentType.word()).executes(context -> {
                        String requested = StringArgumentType.getString(context, "region");
                        ZoneId zone = zoneFor(requested);
                        if (zone == null) {
                            context.getSource().sendFeedback(Component.literal("Unknown region. Try Sydney, Queensland, Melbourne, Adelaide, Darwin, Perth, Hobart, Canberra, Server, UK or Local."));
                            return 0;
                        }
                        ClockSettings.zone = zone;
                        ClockSettings.regionName = requested.equalsIgnoreCase("local") ? "Local" : canonicalRegion(requested);
                        nextClockRefreshMillis = 0L; ClockSettings.save();
                        context.getSource().sendFeedback(Component.literal("Clock changed to " + ClockSettings.regionName + " (" + zone.getId() + ")."));
                        return 1;
                    })));

            // Greedy input deliberately accepts spaces, AM/PM and times that are not in suggestions.
            registerReminder(dispatcher, "settimereminder");
            registerReminder(dispatcher, "servertimereminder");

            dispatcher.register(literal("settimesettings").executes(context -> {
                Minecraft minecraft = Minecraft.getInstance();
                // Client commands can be dispatched outside the render tick; schedule
                // screen changes on Minecraft's main client thread.
                minecraft.execute(() -> minecraft.gui.setScreen(new ClockSettingsScreen()));
                context.getSource().sendFeedback(Component.literal("Opening SuperAussieTimerTeller settings..."));
                return 1;
            }));
        });
    }

private static void registerReminder(com.mojang.brigadier.CommandDispatcher<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> dispatcher, String name) {
        dispatcher.register(literal(name).then(argument("time_and_optional_region", StringArgumentType.greedyString())
                .executes(context -> {
                    String raw = StringArgumentType.getString(context, "time_and_optional_region").trim();
                    if (raw.isEmpty()) {
                        context.getSource().sendFeedback(Component.literal("Usage: /" + name + " 7:30 PM [region] — e.g. /" + name + " 7:30 PM Server"));
                        return 0;
                    }
                    String[] parts = raw.split("\\s+");
                    ZoneId zone = ClockSettings.zone;
                    String region = ClockSettings.regionName;
                    if (parts.length > 1) {
                        ZoneId possibleZone = zoneFor(parts[parts.length - 1]);
                        if (possibleZone != null) {
                            zone = possibleZone;
                            region = canonicalRegion(parts[parts.length - 1]);
                            raw = raw.substring(0, raw.lastIndexOf(parts[parts.length - 1])).trim();
                        }
                    }
                    LocalTime parsed = parseTime(raw);
                    if (parsed == null) {
                        context.getSource().sendFeedback(Component.literal("Couldn't read that time. Try 7 PM, 7:30 PM, 19:30 or 12. You can add a region at the end."));
                        return 0;
                    }
                    ZonedDateTime target = ZonedDateTime.now(zone).toLocalDate().atTime(parsed).atZone(zone);
                    if (!target.toInstant().isAfter(Instant.now())) target = target.plusDays(1);
                    ClockSettings.reminderTarget = target.toInstant();
                    ClockSettings.reminderRegion = region;
                    ClockSettings.reminderTimeText = parsed.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ROOT));
                    nextClockRefreshMillis = 0L; ClockSettings.save();
                    context.getSource().sendFeedback(Component.literal("Reminder set for " + ClockSettings.reminderTimeText + " " + region + " time (" + zone.getId() + ")."));
                    return 1;
                })));
    }

    private static LocalTime parseTime(String value) {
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

    private static ZoneId zoneFor(String region) {
        String id = ZONES.get(region.toLowerCase(Locale.ROOT).replace(" ", ""));
        if (id == null) return null;
        try { return ZoneId.of(id); } catch (RuntimeException ignored) { return null; }
    }

    private static String canonicalRegion(String region) {
        return switch (region.toLowerCase(Locale.ROOT)) {
            case "queensland", "brisbane", "qld" -> "Queensland";
            case "melbourne", "victoria", "vic" -> "Victoria";
            case "adelaide", "southaustralia", "sa" -> "South Australia";
            case "darwin", "nt" -> "Northern Territory";
            case "perth", "wa" -> "Western Australia";
            case "hobart", "tasmania", "tas" -> "Tasmania";
            case "canberra", "act", "sydney", "nsw", "aussie", "australia" -> "Sydney / NSW";
            case "server", "california", "pacific", "pst", "pdt" -> "Server / California";
            case "local" -> "Local";
            default -> "UK";
        };
    }

    private static void refreshClockLabel(Minecraft minecraft, long nowMillis) {
        String time = ZonedDateTime.now(ClockSettings.zone).format(CLOCK_FORMAT);
        String label = ClockSettings.regionName + " " + time;
        Instant target = ClockSettings.reminderTarget;
        if (target != null) {
            long remaining = target.toEpochMilli() - nowMillis;
            if (remaining >= 0 && remaining <= 5_000) label += "  |  " + ClockSettings.reminderRegion + " in " + ((remaining + 999) / 1_000) + "s";
            else if (remaining < 0) { ClockSettings.reminderTarget = null; ClockSettings.save(); }
        }
        cachedLabel = label; cachedLabelWidth = minecraft.font.width(label); nextClockRefreshMillis = nowMillis + 250L;
    }

    private static void renderClock(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.gui.hud.isHidden()) return;
        long nowMillis = System.currentTimeMillis();
        if (nowMillis >= nextClockRefreshMillis) refreshClockLabel(minecraft, nowMillis);
        float scale = ClockSettings.size;
        int screenWidth = graphics.guiWidth(), screenHeight = graphics.guiHeight();
        int renderedWidth = Math.round(cachedLabelWidth * scale);
        int x = switch (ClockSettings.corner) { case 1, 3 -> 6; default -> screenWidth - renderedWidth - 8; };
        int y = switch (ClockSettings.corner) { case 2, 3 -> screenHeight - Math.round(18 * scale); default -> 8; };
        graphics.pose().pushMatrix(); graphics.pose().translate(x, y); graphics.pose().scale(scale, scale);
        graphics.fill(-4, -3, cachedLabelWidth + 4, 12, 0x88000000);
        graphics.text(minecraft.font, cachedLabel, 0, 0, ClockSettings.color, true); graphics.pose().popMatrix();

        // Give each second of the final five-second reminder its own large,
        // highly visible countdown number in the centre of the screen.
        Instant reminder = ClockSettings.reminderTarget;
        if (reminder != null) {
            long remaining = reminder.toEpochMilli() - nowMillis;
            if (remaining > 0 && remaining <= 5_000) {
                String countdown = Long.toString((remaining + 999) / 1_000);
                float countdownScale = 5.0f;
                int textWidth = minecraft.font.width(countdown);
                int textHeight = minecraft.font.lineHeight;
                int countdownX = Math.round((screenWidth - textWidth * countdownScale) / 2.0f);
                int countdownY = Math.round((screenHeight - textHeight * countdownScale) / 2.0f);
                graphics.pose().pushMatrix();
                graphics.pose().translate(countdownX, countdownY);
                graphics.pose().scale(countdownScale, countdownScale);
                graphics.text(minecraft.font, countdown, 0, 0, 0xFF7CFC00, true);
                graphics.pose().popMatrix();
            }
        }
    }
}
