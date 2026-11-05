package com.drxstudios.overdrive.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Small conveniences around Sodium that are not part of its public API. Every call is optional and
 * fails quietly if Sodium changes its internals.
 */
public final class SodiumCompat {
    private SodiumCompat() {
    }

    public static String version() {
        return FabricLoader.getInstance().getModContainer("sodium")
                .map(ModContainer::getMetadata)
                .map(meta -> meta.getVersion().getFriendlyString())
                .map(v -> v.contains("+") ? v.substring(0, v.indexOf('+')) : v)
                .orElse("?");
    }

    /** Builds Sodium's Video Settings screen, or returns null if it cannot be reached. */
    public static @Nullable Screen createVideoSettings(Screen parent) {
        try {
            Class<?> screenClass = Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen");
            Method create = screenClass.getMethod("createScreen", Screen.class);
            Object screen = create.invoke(null, parent);
            return screen instanceof Screen s ? s : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * After the dashboard applies a preset, Sodium's open settings screen still shows the old values.
     * This asks Sodium to re-read every option from its binding so the screen is up to date.
     */
    public static void reloadOptionValues() {
        try {
            Class<?> managerClass = Class.forName("net.caffeinemc.mods.sodium.client.config.ConfigManager");
            Field configField = managerClass.getField("CONFIG");
            Object config = configField.get(null);
            if (config == null) {
                return;
            }
            Method reset = config.getClass().getMethod("resetAllOptionsFromBindings");
            reset.invoke(config);
        } catch (Throwable ignored) {
            // Older or newer Sodium: values refresh the next time the screen is opened.
        }
    }
}
