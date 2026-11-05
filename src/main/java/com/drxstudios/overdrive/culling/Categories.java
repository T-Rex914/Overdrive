package com.drxstudios.overdrive.culling;

import com.drxstudios.overdrive.config.OverdriveConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Sorts entity and block entity types into the groups that have their own distance slider.
 * Lookups are by registry id, so modded types land in a sensible group too. Results are cached
 * per type; only the render thread calls this.
 */
public final class Categories {
    public enum EntityGroup { DECORATION, ARMOR_STAND, DROPPED_ITEM, OTHER }

    public enum BlockEntityGroup { CONTAINER, BANNER, HEAD, SIGN, NEVER_CULL, OTHER }

    private static final Map<EntityType<?>, EntityGroup> ENTITY_CACHE = new IdentityHashMap<>();
    private static final Map<BlockEntityType<?>, BlockEntityGroup> BLOCK_ENTITY_CACHE = new IdentityHashMap<>();
    private static final Map<BlockEntityType<?>, Boolean> VANILLA_CACHE = new IdentityHashMap<>();

    private Categories() {
    }

    public static EntityGroup of(EntityType<?> type) {
        EntityGroup group = ENTITY_CACHE.get(type);
        if (group == null) {
            group = classifyEntity(BuiltInRegistries.ENTITY_TYPE.getKey(type));
            ENTITY_CACHE.put(type, group);
        }
        return group;
    }

    public static BlockEntityGroup of(BlockEntityType<?> type) {
        BlockEntityGroup group = BLOCK_ENTITY_CACHE.get(type);
        if (group == null) {
            group = classifyBlockEntity(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type));
            BLOCK_ENTITY_CACHE.put(type, group);
        }
        return group;
    }

    public static boolean isVanilla(BlockEntityType<?> type) {
        Boolean vanilla = VANILLA_CACHE.get(type);
        if (vanilla == null) {
            Identifier id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
            vanilla = id != null && "minecraft".equals(id.getNamespace());
            VANILLA_CACHE.put(type, vanilla);
        }
        return vanilla;
    }

    private static EntityGroup classifyEntity(Identifier id) {
        if (id == null) {
            return EntityGroup.OTHER;
        }
        String path = id.getPath();
        if (path.equals("item_frame") || path.equals("glow_item_frame") || path.equals("painting")) {
            return EntityGroup.DECORATION;
        }
        if (path.equals("armor_stand")) {
            return EntityGroup.ARMOR_STAND;
        }
        if (path.equals("item") || path.equals("experience_orb")) {
            return EntityGroup.DROPPED_ITEM;
        }
        return EntityGroup.OTHER;
    }

    private static BlockEntityGroup classifyBlockEntity(Identifier id) {
        if (id == null) {
            return BlockEntityGroup.OTHER;
        }
        String path = id.getPath();
        boolean vanilla = "minecraft".equals(id.getNamespace());
        if (vanilla) {
            switch (path) {
                case "beacon", "end_gateway", "end_portal", "conduit", "test_instance_block", "structure_block" -> {
                    return BlockEntityGroup.NEVER_CULL;
                }
                case "sign", "hanging_sign" -> {
                    return BlockEntityGroup.SIGN;
                }
                case "banner" -> {
                    return BlockEntityGroup.BANNER;
                }
                case "skull" -> {
                    return BlockEntityGroup.HEAD;
                }
                default -> {
                }
            }
        }
        if (path.contains("chest") || path.contains("shulker_box") || path.equals("barrel")) {
            return BlockEntityGroup.CONTAINER;
        }
        return BlockEntityGroup.OTHER;
    }

    /** Distance limit in blocks for an entity group, or -1 when vanilla decides. */
    public static int limit(EntityGroup group, OverdriveConfig c) {
        int value = switch (group) {
            case DECORATION -> c.itemFrameDistance;
            case ARMOR_STAND -> c.armorStandDistance;
            case DROPPED_ITEM -> c.droppedItemDistance;
            case OTHER -> OverdriveConfig.ENTITY_DISTANCE_MAX;
        };
        return OverdriveConfig.isVanillaEntityDistance(value) ? -1 : value;
    }

    /** Distance limit in blocks for a block entity group, or -1 when vanilla decides. */
    public static int limit(BlockEntityGroup group, OverdriveConfig c) {
        int value = switch (group) {
            case CONTAINER -> c.containerDistance;
            case BANNER -> c.bannerDistance;
            case HEAD -> c.headDistance;
            case OTHER -> c.otherBlockEntityDistance;
            case SIGN, NEVER_CULL -> OverdriveConfig.BLOCK_ENTITY_DISTANCE_MAX;
        };
        return OverdriveConfig.isVanillaBlockEntityDistance(value) ? -1 : value;
    }
}
