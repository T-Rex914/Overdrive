package com.drxstudios.overdrive.util;

import com.drxstudios.overdrive.OverdriveClient;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every hook falls back to vanilla behaviour if something unexpected goes wrong. This logs each
 * kind of failure once instead of crashing the game or flooding the log every frame.
 */
public final class SafeHook {
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

    private SafeHook() {
    }

    public static void report(String feature, Throwable error) {
        if (REPORTED.add(feature)) {
            OverdriveClient.LOGGER.error("Overdrive {} hit an unexpected error and fell back to vanilla behaviour. "
                    + "Please report this with your mod list.", feature, error);
        }
    }

    public static boolean hasErrors() {
        return !REPORTED.isEmpty();
    }
}
