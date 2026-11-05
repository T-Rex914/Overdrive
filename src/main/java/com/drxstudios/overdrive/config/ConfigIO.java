package com.drxstudios.overdrive.config;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * Stores the config as a plain {@code config/overdrive.properties} file. Every public, non-static
 * field of {@link OverdriveConfig} is a key, so new options are saved without extra code.
 * Unknown or broken values fall back to defaults instead of crashing.
 */
public final class ConfigIO {
    private static final Logger LOGGER = LoggerFactory.getLogger("Overdrive");
    private static final String FILE_NAME = "overdrive.properties";

    private ConfigIO() {
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    public static OverdriveConfig load() {
        OverdriveConfig config = new OverdriveConfig();
        Path file = path();

        if (Files.exists(file)) {
            Properties props = new Properties();
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                props.load(reader);
                apply(props, config);
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Could not read {}, using defaults", file, e);
                config = new OverdriveConfig();
            }
        }

        config.sanitize();
        save(config);
        return config;
    }

    public static void save(OverdriveConfig config) {
        Path file = path();
        Properties props = new Properties();

        for (Field field : OverdriveConfig.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                Object value = field.get(config);
                if (value != null) {
                    props.setProperty(field.getName(), value instanceof Enum<?> e ? e.name() : value.toString());
                }
            } catch (IllegalAccessException e) {
                LOGGER.warn("Could not save option {}", field.getName(), e);
            }
        }

        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(FILE_NAME + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                props.store(writer, "Overdrive settings. Edit in-game: Options > Video Settings > Overdrive");
            }
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", file, e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void apply(Properties props, OverdriveConfig config) {
        for (Field field : OverdriveConfig.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            String raw = props.getProperty(field.getName());
            if (raw == null) {
                continue;
            }
            raw = raw.trim();
            try {
                Class<?> type = field.getType();
                if (type == boolean.class) {
                    field.setBoolean(config, Boolean.parseBoolean(raw));
                } else if (type == int.class) {
                    field.setInt(config, Integer.parseInt(raw));
                } else if (type.isEnum()) {
                    field.set(config, Enum.valueOf((Class<Enum>) type, raw));
                }
            } catch (IllegalArgumentException | IllegalAccessException e) {
                LOGGER.warn("Ignoring invalid value '{}' for option {}", raw, field.getName());
            }
        }
    }
}
