package com.drxstudios.overdrive.culling;

import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.compat.IrisCompat;
import com.drxstudios.overdrive.compat.ModCompat;
import com.drxstudios.overdrive.config.OverdriveConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Render-thread side of all culling decisions. Every method here is called from a mixin hook and
 * is designed to cost a handful of field reads in the common case.
 */
public final class CullingManager {
    // Entities bigger than this (in cubic blocks) are never occlusion tested; tracing them is not worth it.
    private static final double MAX_OCCLUSION_VOLUME = 16 * 16 * 16 * 8;
    private static final double ENTITY_INFLATE = 0.5;
    private static final double STALE_CAMERA_DISTANCE_SQ = 0.75 * 0.75;
    private static final long STUCK_QUEUE_NANOS = 1_000_000_000L;
    private static final int TICK_CULL_HIDDEN_FRAMES = 3;

    private final OcclusionCuller culler = new OcclusionCuller();
    private final FrameStats stats = new FrameStats();

    private int frame;
    private boolean hasCamera;
    private double camX, camY, camZ;
    private float forwardX, forwardY, forwardZ = 1.0f;
    private ClientLevel level;
    private boolean pendingWake;
    private boolean workerStarted;

    public FrameStats stats() {
        return this.stats;
    }

    public OcclusionCuller culler() {
        return this.culler;
    }

    public int frame() {
        return this.frame;
    }

    public void start() {
        if (!this.workerStarted) {
            this.culler.start();
            this.workerStarted = true;
        }
    }

    public void stop() {
        this.culler.stop();
    }

    // ------------------------------------------------------------------ frame bookkeeping

    /** Called once per frame after the level has been extracted for rendering. */
    public void onFrameExtracted(Camera camera) {
        this.stats.endFrame();
        this.frame++;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel currentLevel = mc.level;
        if (currentLevel != this.level) {
            this.level = currentLevel;
        }

        if (camera == null || currentLevel == null) {
            this.hasCamera = false;
            this.culler.setCamera(null);
            return;
        }

        Vec3 pos = camera.position();
        this.camX = pos.x;
        this.camY = pos.y;
        this.camZ = pos.z;
        this.hasCamera = true;

        double pitch = Math.toRadians(camera.xRot());
        double yaw = Math.toRadians(camera.yRot());
        double cosPitch = Math.cos(pitch);
        this.forwardX = (float) (-Math.sin(yaw) * cosPitch);
        this.forwardY = (float) (-Math.sin(pitch));
        this.forwardZ = (float) (Math.cos(yaw) * cosPitch);

        this.culler.setCamera(new OcclusionCuller.Camera(currentLevel, this.camX, this.camY, this.camZ));
        if (this.pendingWake) {
            this.pendingWake = false;
            this.culler.wake();
        }
    }

    // ------------------------------------------------------------------ entities

    /**
     * Decides whether an entity that vanilla (and Sodium) would draw should be skipped.
     *
     * @param box the renderer's culling box for this entity
     */
    public boolean shouldHideEntity(Entity entity, AABB box, double camX, double camY, double camZ, boolean affectedByCulling) {
        OverdriveConfig c = OverdriveClient.config();
        Minecraft mc = Minecraft.getInstance();

        double dx = entity.getX() - camX, dy = entity.getY() - camY, dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        if (IrisCompat.isRenderingShadowPass()) {
            // Shadow map: never use camera occlusion (hidden entities still cast visible shadows),
            // only the optional shadow distance limit.
            int limit = c.shadowEntityDistance;
            if (limit < OverdriveConfig.SHADOW_DISTANCE_MAX && entity != mc.getCameraEntity()
                    && distSq > (double) limit * limit) {
                this.stats.shadowEntitiesCulled++;
                return true;
            }
            return false;
        }

        CullState state = ((CullableHolder) entity).overdrive$cullState();
        this.stats.entitiesConsidered++;

        int limit = Categories.limit(Categories.of(entity.getType()), c);
        if (limit > 0 && distSq > (double) limit * limit) {
            this.stats.entitiesDistanceCulled++;
            return true;
        }

        if (!c.entityOcclusionCulling || ModCompat.occlusionHandledElsewhere() || !affectedByCulling
                || this.isExemptFromOcclusion(entity, box, mc, c)) {
            state.lastVisibleFrame = this.frame;
            return false;
        }

        if (this.occluded(state, box.minX - ENTITY_INFLATE, box.minY - ENTITY_INFLATE, box.minZ - ENTITY_INFLATE,
                box.maxX + ENTITY_INFLATE, box.maxY + ENTITY_INFLATE, box.maxZ + ENTITY_INFLATE, camX, camY, camZ)) {
            this.stats.entitiesOcclusionCulled++;
            return true;
        }

        state.lastVisibleFrame = this.frame;
        return false;
    }

    private boolean isExemptFromOcclusion(Entity entity, AABB box, Minecraft mc, OverdriveConfig c) {
        if (entity == mc.getCameraEntity() || entity == mc.player) {
            return true;
        }
        if (entity instanceof Player && !c.cullPlayers) {
            return true; // keeps vanilla behaviour of seeing other players' name tags through walls
        }
        if (mc.shouldEntityAppearGlowing(entity) || entity.shouldShowName()) {
            return true; // outlines and name tags are meant to be seen through walls
        }
        if (mc.player != null && entity.hasIndirectPassenger(mc.player)) {
            return true;
        }
        double volume = (box.maxX - box.minX) * (box.maxY - box.minY) * (box.maxZ - box.minZ);
        return volume > MAX_OCCLUSION_VOLUME;
    }

    // ------------------------------------------------------------------ block entities

    public boolean shouldHideBlockEntity(BlockEntity blockEntity, boolean global, boolean rendersOffScreen) {
        if (global || rendersOffScreen || !this.hasCamera) {
            return false;
        }

        OverdriveConfig c = OverdriveClient.config();
        BlockPos pos = blockEntity.getBlockPos();
        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.5, cz = pos.getZ() + 0.5;
        double dx = cx - this.camX, dy = cy - this.camY, dz = cz - this.camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        Categories.BlockEntityGroup group = Categories.of(blockEntity.getType());
        if (group == Categories.BlockEntityGroup.NEVER_CULL) {
            return false;
        }

        if (IrisCompat.isRenderingShadowPass()) {
            int limit = c.shadowBlockEntityDistance;
            if (limit < OverdriveConfig.SHADOW_DISTANCE_MAX && distSq > (double) limit * limit) {
                this.stats.shadowBlockEntitiesCulled++;
                return true;
            }
            return false;
        }

        this.stats.blockEntitiesConsidered++;

        int limit = Categories.limit(group, c);
        if (limit > 0 && distSq > (double) limit * limit) {
            this.stats.blockEntitiesDistanceCulled++;
            return true;
        }

        if (!c.blockEntityOcclusionCulling || ModCompat.occlusionHandledElsewhere()) {
            return false;
        }

        // Many block entity models reach past their own block (double chests, beds, banners), and
        // modded ones can be larger still, so the test box is generous.
        double inflate = Categories.isVanilla(blockEntity.getType()) ? 0.5 : 1.5;
        CullState state = ((CullableHolder) blockEntity).overdrive$cullState();
        if (this.occluded(state, pos.getX() - inflate, pos.getY() - inflate, pos.getZ() - inflate,
                pos.getX() + 1 + inflate, pos.getY() + 1 + inflate, pos.getZ() + 1 + inflate,
                this.camX, this.camY, this.camZ)) {
            this.stats.blockEntitiesOcclusionCulled++;
            return true;
        }
        state.lastVisibleFrame = this.frame;
        return false;
    }

    // ------------------------------------------------------------------ shared occlusion logic

    private boolean occluded(CullState s, double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                             double camX, double camY, double camZ) {
        long now = System.nanoTime();
        boolean culled = s.culled; // volatile read first, then the result camera written before it

        boolean stale = false;
        if (culled) {
            double ddx = camX - s.resultCamX, ddy = camY - s.resultCamY, ddz = camZ - s.resultCamZ;
            stale = ddx * ddx + ddy * ddy + ddz * ddz > STALE_CAMERA_DISTANCE_SQ;
        }

        if (s.queued && now - s.lastQueuedNanos > STUCK_QUEUE_NANOS) {
            s.queued = false; // the worker lost it (e.g. world change); allow a fresh request
        }

        long interval = OverdriveClient.config().cullRate.intervalNanos();
        if (!s.queued && (stale || now - s.lastQueuedNanos >= interval)) {
            s.setBox(minX, minY, minZ, maxX, maxY, maxZ);
            s.lastQueuedNanos = now;
            s.queued = true;
            this.culler.submit(s);
            this.pendingWake = true;
        }

        // A result computed from a noticeably different camera position is not trusted: draw the
        // object until the fresh test comes back. This is what prevents pop-in when moving.
        return culled && !stale;
    }

    // ------------------------------------------------------------------ sign text & particles

    public boolean shouldHideSignText(BlockPos pos) {
        if (!this.hasCamera || ModCompat.signTextHandledElsewhere()) {
            return false;
        }
        int limit = OverdriveClient.config().signTextDistance;
        if (limit >= OverdriveConfig.SIGN_TEXT_DISTANCE_MAX) {
            return false;
        }
        double dx = pos.getX() + 0.5 - this.camX, dy = pos.getY() + 0.5 - this.camY, dz = pos.getZ() + 0.5 - this.camZ;
        if (dx * dx + dy * dy + dz * dz > (double) limit * limit) {
            this.stats.signTextsCulled++;
            return true;
        }
        return false;
    }

    /** @param x camera-relative particle position (as passed to the particle's quad extraction) */
    public boolean shouldHideParticle(float x, float y, float z) {
        OverdriveConfig c = OverdriveClient.config();
        float distSq = x * x + y * y + z * z;

        int limit = c.particleDistance;
        if (limit < OverdriveConfig.PARTICLE_DISTANCE_MAX && distSq > (float) limit * limit) {
            this.stats.particlesCulled++;
            return true;
        }

        if (c.particleBehindCameraCulling && this.hasCamera) {
            // Cull only particles well behind the camera (more than ~120 degrees off the view
            // direction), so even a fast mouse flick between frames never reveals a gap.
            float dot = x * this.forwardX + y * this.forwardY + z * this.forwardZ;
            if (dot < 0 && dot * dot > 0.25f * distSq && dot < -1.0f) {
                this.stats.particlesCulled++;
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ tick culling

    /** True if the client can skip the full tick of an entity nobody has seen for a few frames. */
    public boolean shouldSkipTick(Entity entity) {
        OverdriveConfig c = OverdriveClient.config();
        if (!c.entityTickCulling || ModCompat.occlusionHandledElsewhere()) {
            return false;
        }
        if (!c.tickCullingWithShaders && IrisCompat.isShaderPackInUse()) {
            return false; // hidden mobs can still cast moving shadows
        }
        if (!(entity instanceof LivingEntity) || entity instanceof Player || entity instanceof Warden) {
            return false; // wardens play their heartbeat sound from the client tick
        }
        if (entity.isPassenger() || entity.isVehicle()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.getCameraEntity() || entity == mc.player) {
            return false;
        }
        CullState state = ((CullableHolder) entity).overdrive$peekCullState();
        if (state == null) {
            return false;
        }
        return this.frame - state.lastVisibleFrame > TICK_CULL_HIDDEN_FRAMES;
    }
}
