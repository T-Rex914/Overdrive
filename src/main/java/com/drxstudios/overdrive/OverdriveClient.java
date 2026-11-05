package com.drxstudios.overdrive;

import com.drxstudios.overdrive.compat.IrisCompat;
import com.drxstudios.overdrive.compat.ModCompat;
import com.drxstudios.overdrive.config.ConfigIO;
import com.drxstudios.overdrive.config.OverdriveConfig;
import com.drxstudios.overdrive.culling.CullingManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OverdriveClient implements ClientModInitializer {
    public static final String MOD_ID = "overdrive";
    public static final Logger LOGGER = LoggerFactory.getLogger("Overdrive");

    // Created eagerly so mixins can safely call into it even before onInitializeClient runs.
    private static final OverdriveConfig CONFIG = ConfigIO.load();
    private static final CullingManager CULLING = new CullingManager();

    public static OverdriveConfig config() {
        return CONFIG;
    }

    public static CullingManager culling() {
        return CULLING;
    }

    public static void saveConfig() {
        CONFIG.sanitize();
        ConfigIO.save(CONFIG);
    }

    public static String version() {
        return FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(m -> m.getMetadata().getVersion().getFriendlyString())
                .map(v -> v.contains("+") ? v.substring(0, v.indexOf('+')) : v)
                .orElse("dev");
    }

    @Override
    public void onInitializeClient() {
        CULLING.start();

        LevelExtractionEvents.END_EXTRACTION.register(context -> CULLING.onFrameExtracted(context.camera()));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> CULLING.stop());

        LOGGER.info("Overdrive {} ready (Iris: {}, EntityCulling: {}, MoreCulling: {}, Dynamic FPS: {})",
                version(), IrisCompat.isPresent(), ModCompat.ENTITY_CULLING, ModCompat.MORE_CULLING, ModCompat.DYNAMIC_FPS);
    }
}
