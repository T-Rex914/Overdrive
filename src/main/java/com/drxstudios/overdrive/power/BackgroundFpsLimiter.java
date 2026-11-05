package com.drxstudios.overdrive.power;

import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.compat.ModCompat;
import com.drxstudios.overdrive.config.OverdriveConfig;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLVideo;

/**
 * Lowers the frame rate cap while the game window is in the background, saving power and GPU time
 * for whatever you are actually looking at. Vanilla only reduces FPS when minimized or AFK; this also
 * covers "visible but not focused" (e.g. game on a second monitor).
 */
public final class BackgroundFpsLimiter {
    public enum WindowState { FOCUSED, UNFOCUSED, HIDDEN }

    private static final long POLL_NANOS = 100_000_000L;

    private static WindowState state = WindowState.FOCUSED;
    private static long lastPoll;
    private static boolean pollingFailed;

    private BackgroundFpsLimiter() {
    }

    public static WindowState state() {
        return state;
    }

    private static void poll() {
        long now = System.nanoTime();
        if (now - lastPoll < POLL_NANOS || pollingFailed) {
            return;
        }
        lastPoll = now;
        try {
            long handle = Minecraft.getInstance().getWindow().handle();
            if (handle == 0L) {
                state = WindowState.FOCUSED;
                return;
            }
            long flags = SDLVideo.SDL_GetWindowFlags(handle);
            if ((flags & (SDLVideo.SDL_WINDOW_MINIMIZED | SDLVideo.SDL_WINDOW_OCCLUDED | SDLVideo.SDL_WINDOW_HIDDEN)) != 0) {
                state = WindowState.HIDDEN;
            } else if ((flags & SDLVideo.SDL_WINDOW_INPUT_FOCUS) == 0) {
                state = WindowState.UNFOCUSED;
            } else {
                state = WindowState.FOCUSED;
            }
        } catch (Throwable t) {
            // Unknown windowing backend: stay out of the way for the rest of the session.
            pollingFailed = true;
            state = WindowState.FOCUSED;
        }
    }

    /** Applies the background cap to the frame rate limit vanilla computed. */
    public static int adjust(int vanillaLimit) {
        if (ModCompat.backgroundFpsHandledElsewhere()) {
            return vanillaLimit;
        }
        poll();
        OverdriveConfig c = OverdriveClient.config();
        int cap = switch (state) {
            case FOCUSED -> 0;
            case UNFOCUSED -> c.unfocusedFpsLimit;
            case HIDDEN -> c.minimizedFpsLimit > 0 ? c.minimizedFpsLimit : c.unfocusedFpsLimit;
        };
        if (cap <= 0) {
            return vanillaLimit;
        }
        return vanillaLimit <= 0 ? cap : Math.min(vanillaLimit, cap);
    }
}
