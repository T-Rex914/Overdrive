package com.terraformersmc.modmenu.api;

import net.minecraft.client.gui.screens.Screen;

/**
 * Compile-time stand-in for Mod Menu's screen factory interface (same name and method signature).
 * Excluded from the built jar; the real interface is supplied by Mod Menu at runtime.
 */
@FunctionalInterface
public interface ConfigScreenFactory<S extends Screen> {
    S create(Screen parent);
}
