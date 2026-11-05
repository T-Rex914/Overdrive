package com.drxstudios.overdrive.compat;

import com.drxstudios.overdrive.gui.DashboardScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Opens the Overdrive dashboard from Mod Menu's "Configure" button. Only loaded when Mod Menu is installed. */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new DashboardScreen(parent, false);
    }
}
