# CurseForge release kit

## Upload settings

| Field | Value |
|---|---|
| Project type | Mods |
| File | `build/libs/overdrive-1.0.0+mc26.3.jar` (not the `-sources` jar) |
| Release type | Beta for the first upload, Release once players confirm it runs |
| Game version | 26.3 |
| Mod loader | Fabric |
| Java | Java 25 |
| Environment | Client |
| Project logo | `branding/logo-400.png` |
| Relations | **Sodium** — Required Dependency · **Iris Shaders** — Optional Dependency · **Mod Menu** — Optional Dependency |

Fabric API does not need to be listed; the modules Overdrive uses are embedded in the jar.

---

## Project description (paste into the CurseForge editor)

# ⚡ Overdrive

**The all-in-one performance add-on for Sodium and Iris.**

Overdrive plugs into Sodium's renderer and adds everything it doesn't do on its own — with first-class
shader support. Install it next to Sodium and Iris, pick a preset, and play.

### What you get

- **Async occlusion culling** for entities *and* block entities. Mobs, chests, signs and banners hidden
  behind walls aren't drawn. The ray tracing runs on a background thread, so the render thread pays
  almost nothing.
- **Built for shaders.** Hidden entities still cast their shadows, and dedicated **Shadow Entity
  Distance** and **Shadow Block Entity Distance** sliders cut the most expensive part of shader packs.
- **Leaf culling** (Vertical or Full) — big gains in forests, in the normal view and the shadow map.
- **Per-type render distances** for item frames, armor stands, dropped items, chests, banners and heads.
- **Sign text culling** — distant sign boards stay, their text doesn't cost a frame.
- **Particle culling** that never loses a particle: they keep moving and reappear seamlessly.
- **Entity tick culling** — unseen mobs get a lightweight client tick.
- **Background FPS limit** — saves power when the game is on another monitor or minimized.
- **Live dashboard** — FPS, 1% lows, frame-time graph, how many entities were skipped this frame,
  one-click presets and a feature health panel.

Everything lives in **Options → Video Settings → Overdrive**, right next to Sodium's pages.

### Presets

**Quality** (invisible changes only) · **Balanced** (default) · **Performance** · **Potato**

### Plays nicely with others

Overdrive detects EntityCulling, MoreCulling, Cull Leaves and Dynamic FPS and steps back from the
feature they already provide. Works with Iris, Distant Horizons, ImmediatelyFast, Sodium Extra and Mod Menu.

### Requirements

Minecraft 26.3 · Fabric Loader · **Sodium 0.9.2+** · Iris 1.11.6+ for shaders (optional)

*Why does it need Sodium?* Iris runs on Sodium's renderer, so Overdrive extends Sodium rather than
replacing it — that's what keeps shaders working.
