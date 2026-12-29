package com.fourelements.config;

import com.fourelements.FourElementsMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/four_elements.properties. Server values apply on the server, particleDensity on each client. */
public final class ModConfig {
    public boolean crater = true;
    public int craterRadius = 4;
    public int craterDepth = 2;
    public int craterRestoreSeconds = 30;
    public int maxDistance = 40;
    public int knockbackDistance = 8;
    public double particleDensity = 1.0;
    public boolean cinematicCamera = true;

    public static ModConfig load() {
        ModConfig c = new ModConfig();
        Path path = FabricLoader.getInstance().getConfigDir().resolve("four_elements.properties");
        Properties p = new Properties();
        try {
            if (Files.exists(path)) {
                try (Reader reader = Files.newBufferedReader(path)) {
                    p.load(reader);
                }
            }
            c.crater = Boolean.parseBoolean(p.getProperty("crater", "true"));
            c.craterRadius = integer(p, "craterRadius", 4, 2, 6);
            c.craterDepth = integer(p, "craterDepth", 2, 1, 3);
            c.craterRestoreSeconds = integer(p, "craterRestoreSeconds", 30, 5, 600);
            c.maxDistance = integer(p, "maxDistance", 40, 10, 48);
            c.knockbackDistance = integer(p, "knockbackDistance", 8, 2, 16);
            c.particleDensity = Math.max(0.1, Math.min(2.0,
                    Double.parseDouble(p.getProperty("particleDensity", "1.0"))));
            c.cinematicCamera = Boolean.parseBoolean(p.getProperty("cinematicCamera", "true"));
            if (!Files.exists(path)) {
                p.setProperty("crater", "true");
                p.setProperty("craterRadius", "4");
                p.setProperty("craterDepth", "2");
                p.setProperty("craterRestoreSeconds", "30");
                p.setProperty("maxDistance", "40");
                p.setProperty("knockbackDistance", "8");
                p.setProperty("particleDensity", "1.0");
                p.setProperty("cinematicCamera", "true");
                try (Writer writer = Files.newBufferedWriter(path)) {
                    p.store(writer, "Four Elements - Elemental Clash");
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            FourElementsMod.LOGGER.warn("Could not read config, using defaults where needed", e);
        }
        return c;
    }

    private static int integer(Properties p, String key, int fallback, int min, int max) {
        int value = Integer.parseInt(p.getProperty(key, Integer.toString(fallback)).trim());
        return Math.max(min, Math.min(max, value));
    }
}
