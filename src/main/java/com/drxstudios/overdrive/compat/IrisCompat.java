package com.drxstudios.overdrive.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Talks to Iris through its stable public API ({@code net.irisshaders.iris.api.v0.IrisApi}) using
 * method handles, so Overdrive works with or without Iris installed and never touches Iris
 * internals.
 */
public final class IrisCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("Overdrive");
    private static final boolean PRESENT = FabricLoader.getInstance().isModLoaded("iris");

    private static volatile boolean initialized;
    private static MethodHandle shadowPass;
    private static MethodHandle shaderPackInUse;

    private IrisCompat() {
    }

    public static boolean isPresent() {
        return PRESENT;
    }

    private static void init() {
        if (initialized) {
            return;
        }
        synchronized (IrisCompat.class) {
            if (initialized) {
                return;
            }
            if (PRESENT) {
                try {
                    Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    Object api = apiClass.getMethod("getInstance").invoke(null);
                    MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                    MethodType booleanType = MethodType.methodType(boolean.class);
                    shadowPass = lookup.findVirtual(apiClass, "isRenderingShadowPass", booleanType).bindTo(api);
                    shaderPackInUse = lookup.findVirtual(apiClass, "isShaderPackInUse", booleanType).bindTo(api);
                    LOGGER.info("Iris detected: shadow-pass aware culling enabled");
                } catch (Throwable t) {
                    LOGGER.warn("Iris is installed but its API could not be reached; shader features disabled", t);
                    shadowPass = null;
                    shaderPackInUse = null;
                }
            }
            initialized = true;
        }
    }

    /** True while Iris is drawing the shadow map (entities hidden from the camera can still cast shadows). */
    public static boolean isRenderingShadowPass() {
        if (!PRESENT) {
            return false;
        }
        init();
        MethodHandle handle = shadowPass;
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isShaderPackInUse() {
        if (!PRESENT) {
            return false;
        }
        init();
        MethodHandle handle = shaderPackInUse;
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact();
        } catch (Throwable t) {
            return false;
        }
    }
}
