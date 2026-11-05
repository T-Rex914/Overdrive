# Overdrive

**All-in-one performance add-on for Sodium and Iris** — Minecraft 26.3, Fabric.

Overdrive runs on top of Sodium's renderer and adds the optimizations Sodium doesn't have: async
occlusion culling, shader shadow-pass culling, leaf culling, sign text and particle culling, entity
tick culling and background FPS limiting. All of it is configured from **Options → Video Settings →
Overdrive**, next to Sodium's own pages, plus a live performance dashboard.

## Why it needs Sodium (and doesn't replace it)

Iris is built directly on Sodium's chunk renderer — Iris refuses to load without Sodium 0.9. A mod
that removed Sodium would break shaders, so Overdrive extends Sodium instead and installs alongside
it. On CurseForge, Sodium is listed as a required dependency, so the launcher installs it
automatically and players get one "all-in-one" install.

## Features

| Feature | What it does | Shaders |
|---|---|---|
| Entity occlusion culling | Skips mobs, items and other entities fully hidden behind solid blocks. Visibility is ray traced on a background thread (3D DDA through an opacity cache), so the render thread only reads a flag. Two-result hysteresis and camera-movement invalidation prevent flicker and pop-in. | Hidden entities still cast shadows |
| Block entity occlusion culling | Same for chests, signs, banners, beds, heads and modded block entities. Beacons, end portals and anything that renders off-screen are never hidden. | Shadow pass untouched |
| Shadow entity / block entity distance | With a shader pack, limits how far entities and block entities are drawn into the shadow map — one of the largest FPS wins with shaders. | Iris only |
| Leaf culling | Off / Vertical / Full: skips faces between touching leaves while chunks are meshed. | Fewer shadow-map triangles too |
| Per-type render distances | Item frames & paintings, armor stands, dropped items & XP, chests & shulkers, banners, heads, other block entities. | — |
| Sign text culling | Beyond a distance the sign board stays, its text (dozens of glyph quads) is skipped. | — |
| Particle culling | Far particles and particles well behind the camera aren't built. They keep ticking and reappear seamlessly. | — |
| Entity tick culling | Mobs nobody has seen for a few frames get a lightweight client tick (exact position, paused animation). Paused automatically while a shader pack is on, unless you enable it. | Optional |
| Background FPS limit | Caps FPS when the window is visible but unfocused, and when minimized/covered. | — |
| Dashboard | Live FPS and 1% low, frame-time graph, culled counts per frame, worker cost, presets, quick toggles, feature health and compatibility notes. | Shows shadow-pass savings |

### Presets

| | Quality | Balanced (default) | Performance | Potato |
|---|---|---|---|---|
| Occlusion culling | On | On | On | On (leaves block vision) |
| Leaf culling | Off | Vertical | Full | Full |
| Item frames / armor stands | Vanilla | 96 | 48 | 32 |
| Sign text | Vanilla | 32 | 16 | 8 |
| Particles | Unlimited | 64 | 32 | 16 |
| Shadow entities | Shader default | 96 | 48 | 32 |
| Background FPS | 60 | 30 | 15 | 10 |

## Compatibility

Overdrive detects mods that already do one of its jobs and steps back from that one feature instead of
doing the work twice:

| Mod | What Overdrive does |
|---|---|
| Iris | Shadow-pass aware culling, Shaders page enabled (talks to Iris only through its public API). |
| EntityCulling | EntityCulling handles occlusion + tick culling; Overdrive keeps distance and shadow culling. |
| MoreCulling | MoreCulling handles leaf and sign text culling. |
| Cull Leaves / Cull Less Leaves | Overdrive's leaf culling hook is not applied. |
| Dynamic FPS | Dynamic FPS handles background frame limits. |
| Distant Horizons, ImmediatelyFast, Sodium Extra, Mod Menu | Fully compatible. |

Robustness: the mixin config is non-required and every hook falls back to vanilla behaviour on error
(logged once). The dashboard's **Feature Health** panel shows which hooks are live, on standby, handled
by another mod, or unavailable.

## Installing

1. Install Fabric Loader for Minecraft 26.3.
2. Put **Sodium 0.9.2+** and **Overdrive** in `mods/`. Add **Iris 1.11.6+** for shaders, **Mod Menu** if you like.
3. Fabric API is *not* required — the two small modules Overdrive uses are embedded.

## Building

Requires **JDK 25**.

```
./gradlew build
```

The jar is written to `build/libs/overdrive-1.0.0+mc26.3.jar`. Pushing the repo to GitHub also builds
it automatically (`.github/workflows/build.yml`) and attaches the jar as a workflow artifact.

To test in a dev client, run `./gradlew runClient` and drop the Sodium (and optionally Iris) jars into
`run/mods/`.

## Config file

`config/overdrive.properties` — plain key/value pairs, safe to edit by hand. Invalid values fall back to
defaults.

## Project layout

```
src/main/java/com/drxstudios/overdrive/
  OverdriveClient.java          entry point, events
  config/                       settings, presets, file IO
  culling/                      CullingManager (render thread), OcclusionCuller (worker), cache, stats
  compat/                       Iris (public API via method handles), Sodium, mod detection, Mod Menu
  gui/                          Sodium Video Settings pages, dashboard screen
  mixin/                        hooks + mixin plugin (conflict detection, health tracking)
  power/                        background FPS limiter
```
