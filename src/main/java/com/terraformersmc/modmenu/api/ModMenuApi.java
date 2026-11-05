package com.terraformersmc.modmenu.api;

/**
 * Compile-time stand-in for Mod Menu's API interface (same name and method signature).
 * Excluded from the built jar; the real interface is supplied by Mod Menu at runtime.
 */
public interface ModMenuApi {
    default ConfigScreenFactory<?> getModConfigScreenFactory() {
        return screen -> null;
    }
}
