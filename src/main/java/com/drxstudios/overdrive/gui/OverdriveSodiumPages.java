package com.drxstudios.overdrive.gui;

import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.compat.IrisCompat;
import com.drxstudios.overdrive.compat.ModCompat;
import com.drxstudios.overdrive.config.CullRate;
import com.drxstudios.overdrive.config.LeafCulling;
import com.drxstudios.overdrive.config.OverdriveConfig;
import com.drxstudios.overdrive.config.Preset;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.ControlValueFormatter;
import net.caffeinemc.mods.sodium.api.config.option.OptionFlag;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.BooleanOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.EnumOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.IntegerOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Registers Overdrive's pages inside Sodium's Video Settings screen through Sodium's public config
 * API. Everything lives under its own "Overdrive" header with a themed icon.
 */
public final class OverdriveSodiumPages implements ConfigEntryPoint {
    private static final Identifier ICON = Identifier.fromNamespaceAndPath(OverdriveClient.MOD_ID, "textures/gui/config-icon.png");
    private static final int THEME_RGB = 0xF2763A;

    private final StorageEventHandler storage = OverdriveClient::saveConfig;

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        builder.registerOwnModOptions()
                .setName("Overdrive")
                .setIcon(ICON)
                .setColorTheme(builder.createColorTheme().setBaseThemeRGB(THEME_RGB))
                .formatVersion(v -> v.contains("+") ? v.substring(0, v.indexOf('+')) : v)
                .addPage(builder.createExternalPage()
                        .setName(Component.translatable("overdrive.page.dashboard"))
                        .setScreenConsumer(parent -> Minecraft.getInstance().gui.setScreen(new DashboardScreen(parent, true))))
                .addPage(this.cullingPage(builder))
                .addPage(this.distancePage(builder))
                .addPage(this.shaderPage(builder))
                .addPage(this.powerPage(builder));
    }

    // ------------------------------------------------------------------ pages

    private OptionPageBuilder cullingPage(ConfigBuilder b) {
        OverdriveConfig c = OverdriveClient.config();
        boolean occlusionAvailable = !ModCompat.occlusionHandledElsewhere();

        OptionGroupBuilder occlusion = b.createOptionGroup()
                .setName(Component.translatable("overdrive.group.occlusion"))
                .addOption(this.bool(b, "entity_occlusion", () -> c.entityOcclusionCulling, v -> c.entityOcclusionCulling = v, true)
                        .setImpact(OptionImpact.HIGH)
                        .setEnabled(occlusionAvailable))
                .addOption(this.bool(b, "block_entity_occlusion", () -> c.blockEntityOcclusionCulling, v -> c.blockEntityOcclusionCulling = v, true)
                        .setImpact(OptionImpact.HIGH)
                        .setEnabled(occlusionAvailable))
                .addOption(this.bool(b, "cull_players", () -> c.cullPlayers, v -> c.cullPlayers = v, false)
                        .setImpact(OptionImpact.LOW)
                        .setEnabled(occlusionAvailable))
                .addOption(this.bool(b, "leaves_block_vision", () -> c.leavesBlockVision, v -> c.leavesBlockVision = v, false)
                        .setImpact(OptionImpact.MEDIUM)
                        .setEnabled(occlusionAvailable))
                .addOption(this.integer(b, "trace_distance", () -> c.traceDistance, v -> c.traceDistance = v, 128,
                                OverdriveConfig.TRACE_DISTANCE_MIN, OverdriveConfig.TRACE_DISTANCE_MAX, OverdriveConfig.TRACE_DISTANCE_STEP,
                                v -> Component.translatable("overdrive.value.blocks", v))
                        .setImpact(OptionImpact.LOW)
                        .setEnabled(occlusionAvailable))
                .addOption(this.enumeration(b, "cull_rate", CullRate.class, () -> c.cullRate, v -> c.cullRate = v, CullRate.BALANCED)
                        .setElementNameProvider(rate -> Component.translatable(rate.translationKey()))
                        .setImpact(OptionImpact.LOW)
                        .setEnabled(occlusionAvailable));

        OptionGroupBuilder geometry = b.createOptionGroup()
                .setName(Component.translatable("overdrive.group.geometry"))
                .addOption(this.enumeration(b, "leaf_culling", LeafCulling.class, () -> c.leafCulling, v -> c.leafCulling = v, LeafCulling.VERTICAL)
                        .setElementNameProvider(mode -> Component.translatable(mode.translationKey()))
                        .setTooltip(mode -> Component.translatable("overdrive.option.leaf_culling.tooltip." + mode.name().toLowerCase(java.util.Locale.ROOT)))
                        .setImpact(OptionImpact.MEDIUM)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .setEnabled(!ModCompat.leafCullingHandledElsewhere()));

        return b.createOptionPage()
                .setName(Component.translatable("overdrive.page.culling"))
                .addOptionGroup(occlusion)
                .addOptionGroup(geometry);
    }

    private OptionPageBuilder distancePage(ConfigBuilder b) {
        OverdriveConfig c = OverdriveClient.config();

        ControlValueFormatter entityFormat = v -> v >= OverdriveConfig.ENTITY_DISTANCE_MAX
                ? Component.translatable("overdrive.value.vanilla")
                : Component.translatable("overdrive.value.blocks", v);
        ControlValueFormatter blockEntityFormat = v -> v >= OverdriveConfig.BLOCK_ENTITY_DISTANCE_MAX
                ? Component.translatable("overdrive.value.vanilla")
                : Component.translatable("overdrive.value.blocks", v);

        OptionGroupBuilder entities = b.createOptionGroup()
                .setName(Component.translatable("overdrive.group.entities"))
                .addOption(this.entityDistance(b, "item_frame_distance", () -> c.itemFrameDistance, v -> c.itemFrameDistance = v, 96, entityFormat))
                .addOption(this.entityDistance(b, "armor_stand_distance", () -> c.armorStandDistance, v -> c.armorStandDistance = v, 96, entityFormat))
                .addOption(this.entityDistance(b, "dropped_item_distance", () -> c.droppedItemDistance, v -> c.droppedItemDistance = v, 64, entityFormat));

        OptionGroupBuilder blockEntities = b.createOptionGroup()
                .setName(Component.translatable("overdrive.group.block_entities"))
                .addOption(this.blockEntityDistance(b, "container_distance", () -> c.containerDistance, v -> c.containerDistance = v, 64, blockEntityFormat))
                .addOption(this.blockEntityDistance(b, "banner_distance", () -> c.bannerDistance, v -> c.bannerDistance = v, 64, blockEntityFormat))
                .addOption(this.blockEntityDistance(b, "head_distance", () -> c.headDistance, v -> c.headDistance = v, 48, blockEntityFormat))
                .addOption(this.blockEntityDistance(b, "other_block_entity_distance", () -> c.otherBlockEntityDistance, v -> c.otherBlockEntityDistance = v, 64, blockEntityFormat));

        OptionGroupBuilder details = b.createOptionGroup()
                .setName(Component.translatable("overdrive.group.details"))
                .addOption(this.integer(b, "sign_text_distance", () -> c.signTextDistance, v -> c.signTextDistance = v, 32,
                                OverdriveConfig.SIGN_TEXT_DISTANCE_MIN, OverdriveConfig.SIGN_TEXT_DISTANCE_MAX, OverdriveConfig.SIGN_TEXT_DISTANCE_STEP,
                                v -> v >= OverdriveConfig.SIGN_TEXT_DISTANCE_MAX
                                        ? Component.translatable("overdrive.value.vanilla")
                                        : Component.translatable("overdrive.value.blocks", v))
                        .setImpact(OptionImpact.MEDIUM)
                        .setEnabled(!ModCompat.signTextHandledElsewhere()))
                .addOption(this.integer(b, "particle_distance", () -> c.particleDistance, v -> c.particleDistance = v, 64,
                                OverdriveConfig.PARTICLE_DISTANCE_MIN, OverdriveConfig.PARTICLE_DISTANCE_MAX, OverdriveConfig.PARTICLE_DISTANCE_STEP,
                                v -> v >= OverdriveConfig.PARTICLE_DISTANCE_MAX
                                        ? Component.translatable("overdrive.value.unlimited")
                                        : Component.translatable("overdrive.value.blocks", v))
                        .setImpact(OptionImpact.MEDIUM))
                .addOption(this.bool(b, "particle_behind_camera", () -> c.particleBehindCameraCulling, v -> c.particleBehindCameraCulling = v, true)
                        .setImpact(OptionImpact.LOW));

        return b.createOptionPage()
                .setName(Component.translatable("overdrive.page.distances"))
                .addOptionGroup(entities)
                .addOptionGroup(blockEntities)
                .addOptionGroup(details);
    }

    private OptionPageBuilder shaderPage(ConfigBuilder b) {
        OverdriveConfig c = OverdriveClient.config();
        boolean iris = IrisCompat.isPresent();

        ControlValueFormatter shadowFormat = v -> v >= OverdriveConfig.SHADOW_DISTANCE_MAX
                ? Component.translatable("overdrive.value.shader_default")
                : Component.translatable("overdrive.value.blocks", v);

        OptionGroupBuilder shadows = b.createOptionGroup()
                .setName(Component.translatable(iris ? "overdrive.group.shadows" : "overdrive.group.shadows_no_iris"))
                .addOption(this.integer(b, "shadow_entity_distance", () -> c.shadowEntityDistance, v -> c.shadowEntityDistance = v, 96,
                                OverdriveConfig.SHADOW_DISTANCE_MIN, OverdriveConfig.SHADOW_DISTANCE_MAX, OverdriveConfig.SHADOW_DISTANCE_STEP, shadowFormat)
                        .setImpact(OptionImpact.HIGH)
                        .setEnabled(iris))
                .addOption(this.integer(b, "shadow_block_entity_distance", () -> c.shadowBlockEntityDistance, v -> c.shadowBlockEntityDistance = v, 64,
                                OverdriveConfig.SHADOW_DISTANCE_MIN, OverdriveConfig.SHADOW_DISTANCE_MAX, OverdriveConfig.SHADOW_DISTANCE_STEP, shadowFormat)
                        .setImpact(OptionImpact.MEDIUM)
                        .setEnabled(iris))
                .addOption(this.bool(b, "tick_culling_with_shaders", () -> c.tickCullingWithShaders, v -> c.tickCullingWithShaders = v, false)
                        .setImpact(OptionImpact.LOW)
                        .setEnabled(iris && !ModCompat.occlusionHandledElsewhere()));

        return b.createOptionPage()
                .setName(Component.translatable("overdrive.page.shaders"))
                .addOptionGroup(shadows);
    }

    private OptionPageBuilder powerPage(ConfigBuilder b) {
        OverdriveConfig c = OverdriveClient.config();
        boolean fpsAvailable = !ModCompat.backgroundFpsHandledElsewhere();

        OptionGroupBuilder cpu = b.createOptionGroup()
                .setName(Component.translatable("overdrive.group.cpu"))
                .addOption(this.bool(b, "entity_tick_culling", () -> c.entityTickCulling, v -> c.entityTickCulling = v, true)
                        .setImpact(OptionImpact.MEDIUM)
                        .setEnabled(!ModCompat.occlusionHandledElsewhere()));

        OptionGroupBuilder background = b.createOptionGroup()
                .setName(Component.translatable("overdrive.group.background"))
                .addOption(this.integer(b, "unfocused_fps", () -> c.unfocusedFpsLimit, v -> c.unfocusedFpsLimit = v, 30,
                                0, OverdriveConfig.UNFOCUSED_FPS_MAX, OverdriveConfig.UNFOCUSED_FPS_STEP, OverdriveSodiumPages::fpsLabel)
                        .setImpact(OptionImpact.VARIES)
                        .setEnabled(fpsAvailable))
                .addOption(this.integer(b, "minimized_fps", () -> c.minimizedFpsLimit, v -> c.minimizedFpsLimit = v, 5,
                                0, OverdriveConfig.MINIMIZED_FPS_MAX, 1, OverdriveSodiumPages::fpsLabel)
                        .setImpact(OptionImpact.VARIES)
                        .setEnabled(fpsAvailable));

        return b.createOptionPage()
                .setName(Component.translatable("overdrive.page.power"))
                .addOptionGroup(cpu)
                .addOptionGroup(background);
    }

    // ------------------------------------------------------------------ builders

    private static Component fpsLabel(int value) {
        return value <= 0 ? Component.translatable("overdrive.value.off") : Component.translatable("overdrive.value.fps", value);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(OverdriveClient.MOD_ID, path);
    }

    /** Wraps a setter so changing a value from this screen marks the active preset as "Custom". */
    private static <T> Consumer<T> tracked(Supplier<T> getter, Consumer<T> setter) {
        return value -> {
            if (!Objects.equals(getter.get(), value)) {
                setter.accept(value);
                OverdriveClient.config().lastPreset = Preset.CUSTOM;
            }
        };
    }

    private BooleanOptionBuilder bool(ConfigBuilder b, String key, Supplier<Boolean> getter, Consumer<Boolean> setter, boolean defaultValue) {
        return b.createBooleanOption(id(key))
                .setName(Component.translatable("overdrive.option." + key))
                .setTooltip(Component.translatable("overdrive.option." + key + ".tooltip"))
                .setStorageHandler(this.storage)
                .setDefaultValue(defaultValue)
                .setBinding(tracked(getter, setter), getter);
    }

    private IntegerOptionBuilder integer(ConfigBuilder b, String key, Supplier<Integer> getter, Consumer<Integer> setter,
                                         int defaultValue, int min, int max, int step, ControlValueFormatter formatter) {
        return b.createIntegerOption(id(key))
                .setName(Component.translatable("overdrive.option." + key))
                .setTooltip(Component.translatable("overdrive.option." + key + ".tooltip"))
                .setStorageHandler(this.storage)
                .setRange(min, max, step)
                .setValueFormatter(formatter)
                .setDefaultValue(defaultValue)
                .setBinding(tracked(getter, setter), getter);
    }

    private IntegerOptionBuilder entityDistance(ConfigBuilder b, String key, Supplier<Integer> getter, Consumer<Integer> setter,
                                                int defaultValue, ControlValueFormatter formatter) {
        return this.integer(b, key, getter, setter, defaultValue,
                        OverdriveConfig.ENTITY_DISTANCE_MIN, OverdriveConfig.ENTITY_DISTANCE_MAX, OverdriveConfig.ENTITY_DISTANCE_STEP, formatter)
                .setImpact(OptionImpact.MEDIUM);
    }

    private IntegerOptionBuilder blockEntityDistance(ConfigBuilder b, String key, Supplier<Integer> getter, Consumer<Integer> setter,
                                                     int defaultValue, ControlValueFormatter formatter) {
        return this.integer(b, key, getter, setter, defaultValue,
                        OverdriveConfig.BLOCK_ENTITY_DISTANCE_MIN, OverdriveConfig.BLOCK_ENTITY_DISTANCE_MAX, OverdriveConfig.BLOCK_ENTITY_DISTANCE_STEP, formatter)
                .setImpact(OptionImpact.MEDIUM);
    }

    private <E extends Enum<E>> EnumOptionBuilder<E> enumeration(ConfigBuilder b, String key, Class<E> type, Supplier<E> getter,
                                                                 Consumer<E> setter, E defaultValue) {
        return b.createEnumOption(id(key), type)
                .setName(Component.translatable("overdrive.option." + key))
                .setTooltip(Component.translatable("overdrive.option." + key + ".tooltip"))
                .setStorageHandler(this.storage)
                .setDefaultValue(defaultValue)
                .setBinding(tracked(getter, setter), getter);
    }
}
