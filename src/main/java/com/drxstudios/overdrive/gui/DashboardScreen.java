package com.drxstudios.overdrive.gui;

import com.drxstudios.overdrive.Hooks;
import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.compat.IrisCompat;
import com.drxstudios.overdrive.compat.ModCompat;
import com.drxstudios.overdrive.compat.SodiumCompat;
import com.drxstudios.overdrive.config.CullRate;
import com.drxstudios.overdrive.config.LeafCulling;
import com.drxstudios.overdrive.config.OverdriveConfig;
import com.drxstudios.overdrive.config.Preset;
import com.drxstudios.overdrive.culling.FrameStats;
import com.drxstudios.overdrive.culling.OcclusionCuller;
import com.drxstudios.overdrive.util.SafeHook;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Overdrive's control center: live culling statistics, a frame-time graph, one-click presets, quick
 * toggles, feature health and compatibility notes. Opened from Video Settings or Mod Menu.
 */
public final class DashboardScreen extends Screen {
    private static final Identifier ICON = Identifier.fromNamespaceAndPath(OverdriveClient.MOD_ID, "textures/gui/config-icon.png");
    private static final int ICON_TEXTURE_SIZE = 64;
    private static final int HEADER_H = 40;
    private static final int FOOTER_H = 28;
    private static final int GAP = 6;
    private static final Preset[] PRESETS = {Preset.QUALITY, Preset.BALANCED, Preset.PERFORMANCE, Preset.POTATO};
    private static final int[] FPS_CHOICES = {0, 15, 30, 60};

    private record Hit(int x1, int y1, int x2, int y2, boolean clipped, Runnable action) {
        boolean contains(double x, double y) {
            return x >= this.x1 && x < this.x2 && y >= this.y1 && y < this.y2;
        }
    }

    private record Toggle(String key, Supplier<String> value, BooleanSupplier on, BooleanSupplier available, Runnable action) {
    }

    private final Screen parent;
    private final boolean fromSodium;
    private final long openedAt = System.currentTimeMillis();
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> hoverAnim = new HashMap<>();
    private final List<Toggle> toggles = new ArrayList<>();

    private boolean changed;
    private double scroll;
    private int maxScroll;
    private int contentTop, contentBottom;
    private long lastFrameMillis = System.currentTimeMillis();
    private float frameDelta;
    private boolean anyHovered;

    public DashboardScreen(Screen parent, boolean fromSodium) {
        super(Component.translatable("overdrive.dashboard.title"));
        this.parent = parent;
        this.fromSodium = fromSodium;
        this.buildToggles();
    }

    private void buildToggles() {
        OverdriveConfig c = OverdriveClient.config();
        BooleanSupplier occlusion = () -> !ModCompat.occlusionHandledElsewhere();

        this.toggles.add(new Toggle("entity_occlusion", () -> onOff(c.entityOcclusionCulling), () -> c.entityOcclusionCulling,
                occlusion, () -> c.entityOcclusionCulling = !c.entityOcclusionCulling));
        this.toggles.add(new Toggle("block_entity_occlusion", () -> onOff(c.blockEntityOcclusionCulling), () -> c.blockEntityOcclusionCulling,
                occlusion, () -> c.blockEntityOcclusionCulling = !c.blockEntityOcclusionCulling));
        this.toggles.add(new Toggle("entity_tick_culling", () -> onOff(c.entityTickCulling), () -> c.entityTickCulling,
                occlusion, () -> c.entityTickCulling = !c.entityTickCulling));
        this.toggles.add(new Toggle("leaf_culling", () -> Component.translatable(c.leafCulling.translationKey()).getString(),
                () -> c.leafCulling != LeafCulling.OFF, () -> !ModCompat.leafCullingHandledElsewhere(), () -> {
            LeafCulling[] values = LeafCulling.values();
            c.leafCulling = values[(c.leafCulling.ordinal() + 1) % values.length];
            reloadChunks();
        }));
        this.toggles.add(new Toggle("particle_behind_camera", () -> onOff(c.particleBehindCameraCulling), () -> c.particleBehindCameraCulling,
                () -> true, () -> c.particleBehindCameraCulling = !c.particleBehindCameraCulling));
        this.toggles.add(new Toggle("cull_rate", () -> Component.translatable(c.cullRate.translationKey()).getString(),
                () -> true, occlusion, () -> {
            CullRate[] values = CullRate.values();
            c.cullRate = values[(c.cullRate.ordinal() + 1) % values.length];
        }));
        this.toggles.add(new Toggle("unfocused_fps", () -> c.unfocusedFpsLimit <= 0
                ? Component.translatable("overdrive.value.off").getString()
                : Component.translatable("overdrive.value.fps", c.unfocusedFpsLimit).getString(),
                () -> c.unfocusedFpsLimit > 0, () -> !ModCompat.backgroundFpsHandledElsewhere(), () -> {
            int next = FPS_CHOICES[0];
            for (int i = 0; i < FPS_CHOICES.length; i++) {
                if (FPS_CHOICES[i] == c.unfocusedFpsLimit) {
                    next = FPS_CHOICES[(i + 1) % FPS_CHOICES.length];
                    break;
                }
            }
            c.unfocusedFpsLimit = next;
        }));
        this.toggles.add(new Toggle("leaves_block_vision", () -> onOff(c.leavesBlockVision), () -> c.leavesBlockVision,
                occlusion, () -> c.leavesBlockVision = !c.leavesBlockVision));
    }

    private static String onOff(boolean value) {
        return Component.translatable(value ? "overdrive.value.on" : "overdrive.value.off").getString();
    }

    private static void reloadChunks() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                mc.levelExtractor.allChanged();
            }
        } catch (RuntimeException e) {
            SafeHook.report("chunk reload", e);
        }
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);

        long now = System.currentTimeMillis();
        this.frameDelta = Math.min(0.1f, (now - this.lastFrameMillis) / 1000f);
        this.lastFrameMillis = now;
        this.hits.clear();
        this.anyHovered = false;

        float appear = Math.min(1f, (now - this.openedAt) / 180f);
        int margin = 10;
        int pw = Math.min(this.width - margin * 2, 580);
        int px = (this.width - pw) / 2;
        int py = margin + Math.round((1f - appear) * 8f);
        int ph = this.height - margin * 2;

        Ui.card(g, px, py, pw, ph, Ui.alpha(Ui.PANEL, appear));
        Ui.cardBorder(g, px, py, pw, ph, Ui.alpha(Ui.BORDER, appear));

        this.drawHeader(g, px, py, pw);

        this.contentTop = py + HEADER_H + 4;
        this.contentBottom = py + ph - FOOTER_H - 2;

        g.enableScissor(px + 1, this.contentTop, px + pw - 1, this.contentBottom);
        int cx = px + 10;
        int cw = pw - 20;
        int y = this.contentTop + 6 - (int) Math.round(this.scroll);
        y = this.drawLive(g, cx, y, cw, mouseX, mouseY);
        y = this.drawGraph(g, cx, y, cw);
        y = this.drawPresets(g, cx, y, cw, mouseX, mouseY);
        y = this.drawToggles(g, cx, y, cw, mouseX, mouseY);
        y = this.drawFeatures(g, cx, y, cw);
        y = this.drawCompat(g, cx, y, cw);
        g.disableScissor();

        int contentHeight = y + (int) Math.round(this.scroll) - this.contentTop;
        int viewport = this.contentBottom - this.contentTop;
        this.maxScroll = Math.max(0, contentHeight - viewport);
        this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll));
        if (this.maxScroll > 0) {
            int trackX = px + pw - 5;
            g.fill(trackX, this.contentTop + 2, trackX + 2, this.contentBottom - 2, 0x30FFFFFF);
            int thumbH = Math.max(16, viewport * viewport / Math.max(1, contentHeight));
            int thumbY = this.contentTop + 2 + (int) ((viewport - 4 - thumbH) * (this.scroll / this.maxScroll));
            g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, Ui.THEME);
            // Soft fade at the edges so content does not cut off abruptly.
            g.fillGradient(px + 1, this.contentTop, px + pw - 6, this.contentTop + 6, 0xC00D1117, 0x000D1117);
            g.fillGradient(px + 1, this.contentBottom - 6, px + pw - 6, this.contentBottom, 0x000D1117, 0xC00D1117);
        }

        this.drawFooter(g, px, py + ph - FOOTER_H, pw, mouseX, mouseY);

        if (this.anyHovered) {
            g.requestCursor(CursorTypes.POINTING_HAND);
        }
    }

    private void drawHeader(GuiGraphicsExtractor g, int x, int y, int w) {
        Ui.horizontalGradient(g, x + 1, y + 1, w - 2, HEADER_H - 1, Ui.THEME, Ui.THEME_END);
        g.fillGradient(x + 1, y + HEADER_H - 14, x + w - 1, y + HEADER_H, 0x00000000, 0x55000000);

        g.blit(RenderPipelines.GUI_TEXTURED, ICON, x + 12, y + 12, 0, 0, 16, 16,
                ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, 0xFFFFFFFF);

        g.text(this.font, Component.literal("OVERDRIVE").withStyle(ChatFormatting.BOLD), x + 34, y + 9, 0xFFFFFFFF);

        String shaderState;
        if (!IrisCompat.isPresent()) {
            shaderState = Component.translatable("overdrive.dashboard.iris_missing").getString();
        } else if (IrisCompat.isShaderPackInUse()) {
            shaderState = Component.translatable("overdrive.dashboard.iris_on").getString();
        } else {
            shaderState = Component.translatable("overdrive.dashboard.iris_off").getString();
        }
        String subtitle = "v" + OverdriveClient.version() + "  •  Sodium " + SodiumCompat.version() + "  •  " + shaderState;
        g.text(this.font, Ui.truncate(this.font, subtitle, w - 140), x + 34, y + 22, 0xE6FFFFFF);

        Preset active = OverdriveClient.config().lastPreset;
        String chip = Component.translatable(active.translationKey()).getString().toUpperCase(Locale.ROOT);
        int chipW = this.font.width(chip) + 16;
        int chipX = x + w - chipW - 10;
        Ui.card(g, chipX, y + 13, chipW, 14, 0x66000000);
        g.fill(chipX + 5, y + 18, chipX + 9, y + 22, active.accent());
        g.text(this.font, chip, chipX + 12, y + 16, 0xFFFFFFFF);
    }

    private int sectionTitle(GuiGraphicsExtractor g, String key, int x, int y) {
        g.text(this.font, Component.translatable(key).getString().toUpperCase(Locale.ROOT), x, y, Ui.TEXT_DIM);
        return y + 12;
    }

    private int drawLive(GuiGraphicsExtractor g, int x, int y, int w, int mouseX, int mouseY) {
        y = this.sectionTitle(g, "overdrive.dashboard.section.live", x, y);
        FrameStats s = OverdriveClient.culling().stats();

        int cols = w >= 420 ? 4 : 2;
        int tileW = (w - GAP * (cols - 1)) / cols;
        int tileH = 42;

        int fpsColor = s.fps >= 60 ? Ui.GOOD : (s.fps >= 30 ? Ui.WARN : Ui.BAD);
        int entitiesHidden = s.lastEntitiesOcclusion + s.lastEntitiesDistance;
        int blockEntitiesHidden = s.lastBlockEntitiesOcclusion + s.lastBlockEntitiesDistance;

        String[][] tiles = {
                {tr("overdrive.dashboard.tile.fps"), s.fps + " FPS", tr("overdrive.dashboard.tile.fps_low", s.onePercentLowFps())},
                {tr("overdrive.dashboard.tile.entities"), entitiesHidden + " / " + (s.lastEntities),
                        tr("overdrive.dashboard.tile.split", s.lastEntitiesOcclusion, s.lastEntitiesDistance)},
                {tr("overdrive.dashboard.tile.block_entities"), blockEntitiesHidden + " / " + (s.lastBlockEntities),
                        tr("overdrive.dashboard.tile.split", s.lastBlockEntitiesOcclusion, s.lastBlockEntitiesDistance)},
                {tr("overdrive.dashboard.tile.ticks"), Ui.compact(s.ticksSkippedPerSecond) + "/s",
                        tr("overdrive.dashboard.tile.ticks_of", Ui.compact(s.ticksSkippedPerSecond + s.ticksRunPerSecond))}
        };
        int[] accents = {fpsColor, Ui.THEME, Ui.INFO, 0xFFB392F0};

        for (int i = 0; i < tiles.length; i++) {
            int col = i % cols;
            int row = i / cols;
            int tx = x + col * (tileW + GAP);
            int ty = y + row * (tileH + GAP);
            Ui.card(g, tx, ty, tileW, tileH, Ui.CARD);
            g.fill(tx + 1, ty, tx + tileW - 1, ty + 2, accents[i]);
            g.text(this.font, Ui.truncate(this.font, tiles[i][0], tileW - 12), tx + 7, ty + 7, Ui.TEXT_MUTED);
            g.text(this.font, Component.literal(Ui.truncate(this.font, tiles[i][1], tileW - 12)).withStyle(ChatFormatting.BOLD),
                    tx + 7, ty + 18, i == 0 ? fpsColor : Ui.TEXT);
            g.text(this.font, Ui.truncate(this.font, tiles[i][2], tileW - 12), tx + 7, ty + 30, Ui.TEXT_DIM);
        }
        int rows = (tiles.length + cols - 1) / cols;
        y += rows * (tileH + GAP);

        // Detail strip: shader shadow pass, particles and sign text.
        StringBuilder detail = new StringBuilder();
        if (IrisCompat.isShaderPackInUse()) {
            detail.append(tr("overdrive.dashboard.detail.shadow", s.lastShadowEntities, s.lastShadowBlockEntities)).append("   ");
        }
        detail.append(tr("overdrive.dashboard.detail.particles", s.lastParticles)).append("   ");
        detail.append(tr("overdrive.dashboard.detail.signs", s.lastSignTexts));
        Ui.card(g, x, y, w, 16, Ui.CARD_INSET);
        g.text(this.font, Ui.truncate(this.font, detail.toString(), w - 12), x + 6, y + 4, Ui.TEXT_MUTED);
        return y + 16 + GAP + 4;
    }

    private int drawGraph(GuiGraphicsExtractor g, int x, int y, int w) {
        y = this.sectionTitle(g, "overdrive.dashboard.section.frametime", x, y);
        int h = 50;
        Ui.card(g, x, y, w, h, Ui.CARD);

        FrameStats s = OverdriveClient.culling().stats();
        OcclusionCuller culler = OverdriveClient.culling().culler();
        String workerInfo = tr("overdrive.dashboard.worker",
                String.format(Locale.ROOT, "%.2f", culler.lastBatchMicros() / 1000f), Ui.compact((int) culler.testsPerSecond()));
        int infoW = this.font.width(workerInfo);
        g.text(this.font, workerInfo, x + w - infoW - 6, y + 5, Ui.TEXT_DIM);
        g.text(this.font, tr("overdrive.dashboard.frametime_now", String.format(Locale.ROOT, "%.1f", s.frameMillis(0))), x + 6, y + 5, Ui.TEXT_MUTED);

        int graphTop = y + 16;
        int graphBottom = y + h - 4;
        int graphH = graphBottom - graphTop;
        float maxMs = 50f;

        int line60 = graphBottom - Math.round(graphH * (16.7f / maxMs));
        int line30 = graphBottom - Math.round(graphH * (33.3f / maxMs));
        g.fill(x + 4, line60, x + w - 4, line60 + 1, 0x223FB950);
        g.fill(x + 4, line30, x + w - 4, line30 + 1, 0x22D29922);

        int barW = 2;
        int bars = Math.min(FrameStats.HISTORY, (w - 8) / barW);
        for (int i = 0; i < bars; i++) {
            float ms = s.frameMillis(i);
            if (ms <= 0) {
                continue;
            }
            int bh = Math.max(1, Math.round(graphH * Math.min(1f, ms / maxMs)));
            int bx = x + w - 4 - (i + 1) * barW;
            g.fill(bx, graphBottom - bh, bx + barW - 1, graphBottom, Ui.frameColor(ms));
        }
        return y + h + GAP + 4;
    }

    private int drawPresets(GuiGraphicsExtractor g, int x, int y, int w, int mouseX, int mouseY) {
        y = this.sectionTitle(g, "overdrive.dashboard.section.presets", x, y);
        int cols = w >= 420 ? 4 : 2;
        int cardW = (w - GAP * (cols - 1)) / cols;
        int cardH = 40;
        Preset active = OverdriveClient.config().lastPreset;

        for (int i = 0; i < PRESETS.length; i++) {
            Preset preset = PRESETS[i];
            int col = i % cols;
            int row = i / cols;
            int bx = x + col * (cardW + GAP);
            int by = y + row * (cardH + GAP);
            boolean hovered = this.hover(bx, by, bx + cardW, by + cardH, mouseX, mouseY);
            float t = this.anim("preset" + i, hovered);
            boolean isActive = preset == active;

            Ui.card(g, bx, by, cardW, cardH, Ui.lerpColor(Ui.CARD, Ui.CARD_HOVER, t));
            if (isActive) {
                Ui.card(g, bx, by, cardW, cardH, Ui.alpha(preset.accent(), 0.12f));
                Ui.cardBorder(g, bx, by, cardW, cardH, preset.accent());
            } else {
                Ui.cardBorder(g, bx, by, cardW, cardH, Ui.lerpColor(Ui.BORDER, Ui.alpha(preset.accent(), 0.7f), t));
            }
            g.fill(bx + 7, by + 9, bx + 11, by + 13, preset.accent());
            g.text(this.font, Component.literal(tr(preset.translationKey())).withStyle(ChatFormatting.BOLD), bx + 15, by + 7,
                    isActive ? preset.accent() : Ui.TEXT);
            g.text(this.font, Ui.truncate(this.font, tr(preset.descriptionKey()), cardW - 14), bx + 7, by + 24, Ui.TEXT_DIM);

            this.hits.add(new Hit(bx, by, bx + cardW, by + cardH, true, () -> this.applyPreset(preset)));
        }
        int rows = (PRESETS.length + cols - 1) / cols;
        return y + rows * (cardH + GAP) + 4;
    }

    private int drawToggles(GuiGraphicsExtractor g, int x, int y, int w, int mouseX, int mouseY) {
        y = this.sectionTitle(g, "overdrive.dashboard.section.quick", x, y);
        int cols = w >= 360 ? 2 : 1;
        int rowW = (w - GAP * (cols - 1)) / cols;
        int rowH = 20;

        for (int i = 0; i < this.toggles.size(); i++) {
            Toggle toggle = this.toggles.get(i);
            int col = i % cols;
            int row = i / cols;
            int rx = x + col * (rowW + GAP);
            int ry = y + row * (rowH + 4);
            boolean available = toggle.available().getAsBoolean();
            boolean hovered = available && this.hover(rx, ry, rx + rowW, ry + rowH, mouseX, mouseY);
            float t = this.anim("toggle" + i, hovered);

            Ui.card(g, rx, ry, rowW, rowH, Ui.lerpColor(Ui.CARD, Ui.CARD_HOVER, t));
            String label = tr("overdrive.option." + toggle.key());

            String value;
            int pillBg;
            int pillFg;
            if (!available) {
                value = tr("overdrive.value.managed");
                pillBg = Ui.alpha(Ui.INFO, 0.18f);
                pillFg = Ui.INFO;
            } else if (toggle.on().getAsBoolean()) {
                value = toggle.value().get();
                pillBg = Ui.alpha(Ui.GOOD, 0.20f);
                pillFg = 0xFF7CE38B;
            } else {
                value = toggle.value().get();
                pillBg = Ui.alpha(Ui.TEXT_DIM, 0.25f);
                pillFg = Ui.TEXT_MUTED;
            }
            int pillW = this.font.width(value) + 10;
            g.text(this.font, Ui.truncate(this.font, label, rowW - pillW - 18), rx + 7, ry + 6, available ? Ui.TEXT : Ui.TEXT_DIM);
            Ui.pill(g, this.font, value, rx + rowW - pillW - 5, ry + 4, pillBg, pillFg);

            if (available) {
                this.hits.add(new Hit(rx, ry, rx + rowW, ry + rowH, true, () -> {
                    toggle.action().run();
                    this.markChanged();
                }));
            }
        }
        int rows = (this.toggles.size() + cols - 1) / cols;
        return y + rows * (rowH + 4) + GAP;
    }

    private int drawFeatures(GuiGraphicsExtractor g, int x, int y, int w) {
        y = this.sectionTitle(g, "overdrive.dashboard.section.health", x, y);
        Hooks.Feature[] features = Hooks.Feature.values();
        int cols = w >= 360 ? 2 : 1;
        int rowW = (w - GAP * (cols - 1)) / cols;
        int rowH = 16;

        for (int i = 0; i < features.length; i++) {
            Hooks.Feature feature = features[i];
            int rx = x + (i % cols) * (rowW + GAP);
            int ry = y + (i / cols) * (rowH + 2);

            String status;
            int color;
            String handledBy = handledBy(feature);
            if (handledBy != null) {
                status = tr("overdrive.health.handled", handledBy);
                color = Ui.INFO;
            } else if (!feature.applied()) {
                status = tr("overdrive.health.unavailable");
                color = Ui.BAD;
            } else if (feature.seen()) {
                status = tr("overdrive.health.active");
                color = Ui.GOOD;
            } else {
                status = tr("overdrive.health.standby");
                color = Ui.WARN;
            }

            Ui.card(g, rx, ry, rowW, rowH, Ui.CARD_INSET);
            g.fill(rx + 6, ry + 6, rx + 10, ry + 10, color);
            int statusW = this.font.width(status);
            g.text(this.font, Ui.truncate(this.font, tr(feature.translationKey()), rowW - statusW - 24), rx + 15, ry + 4, Ui.TEXT);
            g.text(this.font, status, rx + rowW - statusW - 6, ry + 4, color);
        }
        int rows = (features.length + cols - 1) / cols;
        y += rows * (rowH + 2);

        if (SafeHook.hasErrors()) {
            Ui.card(g, x, y + 2, w, 16, Ui.alpha(Ui.BAD, 0.18f));
            g.text(this.font, Ui.truncate(this.font, tr("overdrive.health.errors"), w - 12), x + 6, y + 6, Ui.BAD);
            y += 20;
        }
        return y + GAP + 4;
    }

    private static String handledBy(Hooks.Feature feature) {
        return switch (feature) {
            case ENTITY_CULLING, BLOCK_ENTITY_CULLING, TICK_CULLING -> null; // distance / shadow parts always stay ours
            case LEAF_CULLING -> ModCompat.MORE_CULLING ? "MoreCulling" : (ModCompat.CULL_LEAVES ? "Cull Leaves" : null);
            case SIGN_TEXT -> ModCompat.MORE_CULLING ? "MoreCulling" : null;
            case BACKGROUND_FPS -> ModCompat.DYNAMIC_FPS ? "Dynamic FPS" : null;
            case PARTICLES -> null;
        };
    }

    private int drawCompat(GuiGraphicsExtractor g, int x, int y, int w) {
        y = this.sectionTitle(g, "overdrive.dashboard.section.compat", x, y);
        List<String> lines = ModCompat.describe();
        if (lines.isEmpty()) {
            lines = List.of("overdrive.compat.none");
        }
        int h = 8 + lines.size() * 12;
        Ui.card(g, x, y, w, h, Ui.CARD_INSET);
        int ly = y + 5;
        for (String key : lines) {
            g.fill(x + 7, ly + 3, x + 9, ly + 5, Ui.THEME_LIGHT);
            g.text(this.font, Ui.truncate(this.font, tr(key), w - 20), x + 14, ly, Ui.TEXT_MUTED);
            ly += 12;
        }
        return y + h + GAP;
    }

    private void drawFooter(GuiGraphicsExtractor g, int x, int y, int w, int mouseX, int mouseY) {
        g.fill(x + 1, y, x + w - 1, y + 1, Ui.BORDER);
        String hint = tr(this.changed ? "overdrive.dashboard.saved" : "overdrive.dashboard.hint");

        int bh = 18;
        int by = y + (FOOTER_H - bh) / 2;

        String done = tr("gui.done");
        int doneW = Math.max(60, this.font.width(done) + 20);
        int doneX = x + w - doneW - 10;
        boolean doneHover = this.hover(doneX, by, doneX + doneW, by + bh, mouseX, mouseY, false);
        float dt = this.anim("done", doneHover);
        Ui.horizontalGradient(g, doneX + 1, by, doneW - 2, bh, Ui.lerpColor(Ui.THEME, Ui.THEME_LIGHT, dt * 0.4f), Ui.THEME_END);
        g.fill(doneX, by + 1, doneX + 1, by + bh - 1, Ui.THEME);
        g.fill(doneX + doneW - 1, by + 1, doneX + doneW, by + bh - 1, Ui.THEME_END);
        g.centeredText(this.font, Component.literal(done).withStyle(ChatFormatting.BOLD), doneX + doneW / 2, by + 5, 0xFFFFFFFF);
        this.hits.add(new Hit(doneX, by, doneX + doneW, by + bh, false, this::onClose));

        String all = tr("overdrive.dashboard.all_settings");
        int allW = this.font.width(all) + 20;
        int allX = doneX - allW - 6;
        boolean allHover = this.hover(allX, by, allX + allW, by + bh, mouseX, mouseY, false);
        float at = this.anim("all", allHover);
        Ui.card(g, allX, by, allW, bh, Ui.lerpColor(Ui.CARD, Ui.CARD_HOVER, at));
        Ui.cardBorder(g, allX, by, allW, bh, Ui.lerpColor(Ui.BORDER, Ui.THEME, at));
        g.centeredText(this.font, Component.literal(all), allX + allW / 2, by + 5, Ui.TEXT);
        this.hits.add(new Hit(allX, by, allX + allW, by + bh, false, this::openAllSettings));

        g.text(this.font, Ui.truncate(this.font, hint, allX - x - 20), x + 10, by + 5, this.changed ? Ui.GOOD : Ui.TEXT_DIM);
    }

    // ------------------------------------------------------------------ interaction helpers

    private boolean hover(int x1, int y1, int x2, int y2, int mouseX, int mouseY) {
        return this.hover(x1, y1, x2, y2, mouseX, mouseY, true);
    }

    private boolean hover(int x1, int y1, int x2, int y2, int mouseX, int mouseY, boolean clipped) {
        if (clipped && (mouseY < this.contentTop || mouseY >= this.contentBottom)) {
            return false;
        }
        boolean inside = mouseX >= x1 && mouseX < x2 && mouseY >= y1 && mouseY < y2;
        if (inside) {
            this.anyHovered = true;
        }
        return inside;
    }

    private float anim(String id, boolean target) {
        float current = this.hoverAnim.getOrDefault(id, 0f);
        float goal = target ? 1f : 0f;
        float k = 1f - (float) Math.exp(-this.frameDelta * 18f);
        current += (goal - current) * k;
        this.hoverAnim.put(id, current);
        return current;
    }

    private void applyPreset(Preset preset) {
        OverdriveConfig c = OverdriveClient.config();
        LeafCulling leavesBefore = c.leafCulling;
        preset.applyTo(c);
        if (c.leafCulling != leavesBefore) {
            reloadChunks();
        }
        this.markChanged();
    }

    private void markChanged() {
        this.changed = true;
        OverdriveClient.saveConfig();
    }

    private void openAllSettings() {
        if (this.fromSodium) {
            this.onClose();
            return;
        }
        if (this.changed) {
            SodiumCompat.reloadOptionValues();
        }
        Screen sodium = SodiumCompat.createVideoSettings(this);
        if (sodium != null) {
            Minecraft.getInstance().gui.setScreen(sodium);
        }
    }

    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int i = this.hits.size() - 1; i >= 0; i--) {
                Hit hit = this.hits.get(i);
                if (hit.clipped() && (event.y() < this.contentTop || event.y() >= this.contentBottom)) {
                    continue;
                }
                if (hit.contains(event.x(), event.y())) {
                    Minecraft.getInstance().getSoundManager()
                            .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
                    hit.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (this.maxScroll > 0) {
            this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - vertical * 18));
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    /** Keep the world (and the live statistics) running behind the dashboard in singleplayer. */
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (this.changed && this.fromSodium) {
            SodiumCompat.reloadOptionValues();
        }
        Minecraft.getInstance().gui.setScreen(this.parent);
    }
}
