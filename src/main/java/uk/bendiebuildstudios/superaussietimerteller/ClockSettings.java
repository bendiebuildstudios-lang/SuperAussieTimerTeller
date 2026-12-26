package uk.bendiebuildstudios.superaussietimerteller;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Properties;

public final class ClockSettings {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("superaussietimerteller.properties");
    public static ZoneId zone = ZoneId.of("Europe/London");
    public static String regionName = "UK";
    public static int color = 0xFFFFFFFF;
    public static int corner = 0;
    public static float size = 1.0f;
    public static Instant reminderTarget;
    public static String reminderRegion = "";
    public static String reminderTimeText = "";

    private ClockSettings() {}

    public static void load() {
        Properties properties = new Properties();
        if (Files.exists(FILE)) {
            try (InputStream input = Files.newInputStream(FILE)) {
                properties.load(input);
                zone = ZoneId.of(properties.getProperty("zone", "Europe/London"));
                regionName = properties.getProperty("region", "UK");
                color = Integer.parseUnsignedInt(properties.getProperty("color", "FFFFFFFF"), 16);
                corner = Math.max(0, Math.min(3, Integer.parseInt(properties.getProperty("corner", "0"))));
                size = Math.max(0.5f, Math.min(2.5f, Float.parseFloat(properties.getProperty("size", "1.0"))));
                String target = properties.getProperty("reminderTarget", "");
                reminderTarget = target.isBlank() ? null : Instant.parse(target);
                reminderRegion = properties.getProperty("reminderRegion", "");
                reminderTimeText = properties.getProperty("reminderTimeText", "");
            } catch (Exception ignored) {
                zone = ZoneId.of("Europe/London");
                regionName = "UK";
                reminderTarget = null;
                size = 1.0f;
            }
        }
    }

    public static void save() {
        Properties properties = new Properties();
        properties.setProperty("zone", zone.getId());
        properties.setProperty("region", regionName);
        properties.setProperty("color", String.format("%08X", color));
        properties.setProperty("corner", Integer.toString(corner));
        properties.setProperty("size", Float.toString(size));
        properties.setProperty("reminderTarget", reminderTarget == null ? "" : reminderTarget.toString());
        properties.setProperty("reminderRegion", reminderRegion);
        properties.setProperty("reminderTimeText", reminderTimeText);
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream output = Files.newOutputStream(FILE)) {
                properties.store(output, "SuperAussieTimerTeller settings");
            }
        } catch (IOException exception) {
            System.err.println("[SuperAussieTimerTeller] Could not save settings: " + exception.getMessage());
        }
    }
}
