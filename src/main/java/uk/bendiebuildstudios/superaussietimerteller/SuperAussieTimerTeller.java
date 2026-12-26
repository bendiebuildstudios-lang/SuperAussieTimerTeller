package uk.bendiebuildstudios.superaussietimerteller;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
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
import java.util.Locale;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class SuperAussieTimerTeller implements ClientModInitializer {
    public static final String MOD_ID = "superaussietimerteller";
    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final String[] REGIONS = {"Aussie", "Server", "UK"};
    private static final SuggestionProvider<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> REGION_SUGGESTIONS =
            (context, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(REGIONS, builder);
    private static final String[] TIMES = {"00:00", "06:00", "08:00", "09:00", "12:00", "15:00", "18:00", "20:00", "21:00", "23:59"};

    // Reuse the rendered label between frames instead of allocating date/time objects and strings every frame.
    private static String cachedLabel = "UK 00:00:00";
    private static int cachedLabelWidth;
    private static long nextClockRefreshMillis;

    @Override
    public void onInitializeClient() {
        ClockSettings.load();
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "clock"),
                (graphics, deltaTracker) -> renderClock(graphics)
        );
        registerCommands();
    }

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("settime")
                    .then(argument("region", StringArgumentType.word())
                            .suggests(REGION_SUGGESTIONS)
                            .executes(context -> {
                                String requested = StringArgumentType.getString(context, "region");
                                ZoneId zone = zoneFor(requested);
                                if (zone == null) {
                                    context.getSource().sendFeedback(Component.literal("Unknown region. Choose Aussie, Server or UK."));
                                    return 0;
                                }
                                ClockSettings.zone = zone;
                                ClockSettings.regionName = canonicalRegion(requested);
                                nextClockRefreshMillis = 0L;
                                ClockSettings.save();
                                context.getSource().sendFeedback(Component.literal("Clock changed to " + ClockSettings.regionName + " time (" + zone.getId() + ")."));
                                return 1;
                            })));

            dispatcher.register(literal("settimereminder")
                    .then(argument("time", StringArgumentType.word())
                            .suggests((context, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(TIMES, builder))
                            .then(argument("region", StringArgumentType.word())
                                    .suggests(REGION_SUGGESTIONS)
                                    .executes(context -> {
                                        String timeText = StringArgumentType.getString(context, "time");
                                        String region = StringArgumentType.getString(context, "region");
                                        ZoneId zone = zoneFor(region);
                                        if (zone == null) {
                                            context.getSource().sendFeedback(Component.literal("Unknown region. Choose Aussie, Server or UK."));
                                            return 0;
                                        }
                                        try {
                                            LocalTime localTime = LocalTime.parse(timeText);
                                            ZonedDateTime now = ZonedDateTime.now(zone);
                                            ZonedDateTime target = now.toLocalDate().atTime(localTime).atZone(zone);
                                            if (!target.toInstant().isAfter(Instant.now())) target = target.plusDays(1);
                                            ClockSettings.reminderTarget = target.toInstant();
                                            ClockSettings.reminderRegion = canonicalRegion(region);
                                            ClockSettings.reminderTimeText = localTime.format(DateTimeFormatter.ofPattern("HH:mm"));
                                            nextClockRefreshMillis = 0L;
                                            ClockSettings.save();
                                            context.getSource().sendFeedback(Component.literal("Reminder set for " + ClockSettings.reminderTimeText + " " + ClockSettings.reminderRegion + " time."));
                                            return 1;
                                        } catch (RuntimeException exception) {
                                            context.getSource().sendFeedback(Component.literal("Use 24-hour time in HH:mm format, for example 18:30."));
                                            return 0;
                                        }
                                    }))));

            dispatcher.register(literal("settimesettings").executes(context -> {
                Minecraft.getInstance().gui.setScreen(new ClockSettingsScreen());
                return 1;
            }));
        });
    }

    private static ZoneId zoneFor(String region) {
        return switch (region.toLowerCase(Locale.ROOT)) {
            case "aussie", "australia", "sydney" -> ZoneId.of("Australia/Sydney");
            // Server is California time; this zone automatically switches between PST and PDT.
            case "server", "california", "pacific", "pst", "pdt" -> ZoneId.of("America/Los_Angeles");
            case "uk", "britain", "unitedkingdom" -> ZoneId.of("Europe/London");
            default -> null;
        };
    }

    private static String canonicalRegion(String region) {
        return switch (region.toLowerCase(Locale.ROOT)) {
            case "aussie", "australia", "sydney" -> "Aussie";
            case "server", "california", "pacific", "pst", "pdt" -> "Server";
            default -> "UK";
        };
    }

    private static void refreshClockLabel(Minecraft minecraft, long nowMillis) {
        String time = ZonedDateTime.now(ClockSettings.zone).format(CLOCK_FORMAT);
        String label = ClockSettings.regionName + " " + time;
        Instant target = ClockSettings.reminderTarget;
        if (target != null) {
            long remaining = target.toEpochMilli() - nowMillis;
            if (remaining >= 0 && remaining <= 5_000) {
                label += "  |  " + ClockSettings.reminderRegion + " in " + ((remaining + 999) / 1_000) + "s";
            } else if (remaining < 0) {
                ClockSettings.reminderTarget = null;
                ClockSettings.save();
            }
        }
        cachedLabel = label;
        cachedLabelWidth = minecraft.font.width(label);
        nextClockRefreshMillis = nowMillis + 250L;
    }

    private static void renderClock(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.gui.hud.isHidden()) return;

        long nowMillis = System.currentTimeMillis();
        if (nowMillis >= nextClockRefreshMillis) refreshClockLabel(minecraft, nowMillis);

        float scale = ClockSettings.size;
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int renderedWidth = Math.round(cachedLabelWidth * scale);
        int x = switch (ClockSettings.corner) {
            case 1, 3 -> 6;
            default -> screenWidth - renderedWidth - 8;
        };
        int y = switch (ClockSettings.corner) {
            case 2, 3 -> screenHeight - Math.round(18 * scale);
            default -> 8;
        };
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.fill(-4, -3, cachedLabelWidth + 4, 12, 0x88000000);
        graphics.text(minecraft.font, cachedLabel, 0, 0, ClockSettings.color, true);
        graphics.pose().popMatrix();
    }
}
