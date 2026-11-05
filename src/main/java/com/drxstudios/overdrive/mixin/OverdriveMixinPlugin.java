package com.drxstudios.overdrive.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Skips hooks whose job another installed mod already does, and records which hooks were applied
 * so the dashboard can show the real state of every feature.
 */
public final class OverdriveMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("Overdrive");
    private static final String PACKAGE = "com.drxstudios.overdrive.mixin.";
    private static final Set<String> APPLIED = ConcurrentHashMap.newKeySet();

    /** Simple class names of the mixins that were successfully applied. */
    public static Set<String> applied() {
        return Collections.unmodifiableSet(APPLIED);
    }

    public static boolean isApplied(String simpleName) {
        return APPLIED.contains(simpleName);
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String name = mixinClassName.startsWith(PACKAGE) ? mixinClassName.substring(PACKAGE.length()) : mixinClassName;
        FabricLoader loader = FabricLoader.getInstance();

        boolean apply = switch (name) {
            case "LeavesBlockMixin" -> !loader.isModLoaded("moreculling")
                    && !loader.isModLoaded("cullleaves")
                    && !loader.isModLoaded("cull-less-leaves");
            case "AbstractSignRendererMixin" -> !loader.isModLoaded("moreculling");
            case "FramerateLimitTrackerMixin" -> !loader.isModLoaded("dynamic_fps");
            default -> true;
        };

        if (!apply) {
            LOGGER.info("Skipping {}: another installed mod already provides this feature", name);
        }
        return apply;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        String name = mixinClassName.startsWith(PACKAGE) ? mixinClassName.substring(PACKAGE.length()) : mixinClassName;
        APPLIED.add(name);
    }
}
