package dev.anvilcraft.rg.litematica.schematic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * In-memory representation of a multi-region schematic loaded from {@code .litematic},
 * {@code .schem}, {@code .schematic}, or vanilla {@code .nbt}.
 */
public final class LitematicSchematic {
    private String name;
    private String author;
    private String description;
    private long timeCreated;
    private long timeModified;
    private final Map<String, SchematicRegion> regions = new LinkedHashMap<>();

    public LitematicSchematic(@NotNull String name, @NotNull String author, @NotNull String description) {
        this.name = name;
        this.author = author;
        this.description = description;
        long now = System.currentTimeMillis();
        this.timeCreated = now;
        this.timeModified = now;
    }

    public String getName() {
        return this.name;
    }

    public void setName(@NotNull String name) {
        this.name = name;
    }

    public String getAuthor() {
        return this.author;
    }

    public void setAuthor(@NotNull String author) {
        this.author = author;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(@NotNull String description) {
        this.description = description;
    }

    public long getTimeCreated() {
        return this.timeCreated;
    }

    public void setTimeCreated(long timeCreated) {
        this.timeCreated = timeCreated;
    }

    public long getTimeModified() {
        return this.timeModified;
    }

    public void setTimeModified(long timeModified) {
        this.timeModified = timeModified;
    }

    public void addRegion(@NotNull SchematicRegion region) {
        this.regions.put(region.getName(), region);
    }

    public Map<String, SchematicRegion> getRegions() {
        return Collections.unmodifiableMap(this.regions);
    }

    public int getTotalBlocks() {
        int total = 0;
        for (SchematicRegion r : this.regions.values()) {
            total += r.getNonAirBlockCount();
        }
        return total;
    }

    public long getTotalVolume() {
        long vol = 0;
        for (SchematicRegion r : this.regions.values()) {
            vol += r.getVolume();
        }
        return vol;
    }

    public Vec3i getEnclosingSize() {
        if (this.regions.isEmpty()) {
            return new Vec3i(1, 1, 1);
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (SchematicRegion r : this.regions.values()) {
            BlockPos min = r.toSchematicPos(BlockPos.ZERO);
            BlockPos max = r.toSchematicPos(new BlockPos(r.getAbsSizeX() - 1, r.getAbsSizeY() - 1, r.getAbsSizeZ() - 1));
            minX = Math.min(minX, min.getX());
            minY = Math.min(minY, min.getY());
            minZ = Math.min(minZ, min.getZ());
            maxX = Math.max(maxX, max.getX());
            maxY = Math.max(maxY, max.getY());
            maxZ = Math.max(maxZ, max.getZ());
        }
        return new Vec3i(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
    }

    /**
     * Transforms a schematic-local coordinate by mirror and rotation around the origin.
     */
    public static @NotNull BlockPos transformPos(@NotNull BlockPos localPos, @NotNull Rotation rotation, @NotNull Mirror mirror) {
        int x = localPos.getX();
        int y = localPos.getY();
        int z = localPos.getZ();
        switch (mirror) {
            case LEFT_RIGHT -> z = -z;
            case FRONT_BACK -> x = -x;
            case NONE -> { }
        }
        return switch (rotation) {
            case NONE -> new BlockPos(x, y, z);
            case CLOCKWISE_90 -> new BlockPos(-z, y, x);
            case CLOCKWISE_180 -> new BlockPos(-x, y, -z);
            case COUNTERCLOCKWISE_90 -> new BlockPos(z, y, -x);
        };
    }

    /**
     * Collects all transformed non-air block states relative to placement origin {@code (0, 0, 0)}.
     */
    public @NotNull Map<BlockPos, BlockState> collectTransformedBlocks(@NotNull Rotation rotation, @NotNull Mirror mirror) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (SchematicRegion region : this.regions.values()) {
            for (Map.Entry<BlockPos, BlockState> entry : region.getBlocks().entrySet()) {
                BlockPos rel = region.toSchematicPos(entry.getKey());
                BlockPos transformed = transformPos(rel, rotation, mirror);
                BlockState state = entry.getValue().mirror(mirror).rotate(rotation);
                out.put(transformed, state);
            }
        }
        return out;
    }

    /**
     * Collects all transformed block-entity NBT tags relative to placement origin {@code (0, 0, 0)}.
     */
    public @NotNull Map<BlockPos, CompoundTag> collectTransformedTileEntities(@NotNull Rotation rotation, @NotNull Mirror mirror) {
        Map<BlockPos, CompoundTag> out = new LinkedHashMap<>();
        for (SchematicRegion region : this.regions.values()) {
            for (Map.Entry<BlockPos, CompoundTag> entry : region.getTileEntities().entrySet()) {
                BlockPos rel = region.toSchematicPos(entry.getKey());
                BlockPos transformed = transformPos(rel, rotation, mirror);
                out.put(transformed, entry.getValue());
            }
        }
        return out;
    }

    /**
     * Looks up the expected {@link BlockState} at a world position for a given placement transform.
     */
    public @Nullable BlockState getExpectedStateAt(
        @NotNull BlockPos worldPos,
        @NotNull BlockPos origin,
        @NotNull Rotation rotation,
        @NotNull Mirror mirror
    ) {
        BlockPos rel = worldPos.subtract(origin);
        // Inverse transform
        Rotation invRot = switch (rotation) {
            case NONE -> Rotation.NONE;
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case CLOCKWISE_180 -> Rotation.CLOCKWISE_180;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
        };
        int x = rel.getX();
        int y = rel.getY();
        int z = rel.getZ();
        int rx, rz;
        switch (invRot) {
            case CLOCKWISE_90 -> { rx = -z; rz = x; }
            case CLOCKWISE_180 -> { rx = -x; rz = -z; }
            case COUNTERCLOCKWISE_90 -> { rx = z; rz = -x; }
            default -> { rx = x; rz = z; }
        }
        switch (mirror) {
            case LEFT_RIGHT -> rz = -rz;
            case FRONT_BACK -> rx = -rx;
            case NONE -> { }
        }
        BlockPos unrotated = new BlockPos(rx, y, rz);
        for (SchematicRegion region : this.regions.values()) {
            BlockPos regionOrigin = region.toSchematicPos(BlockPos.ZERO);
            BlockPos local = unrotated.subtract(regionOrigin);
            if (local.getX() >= 0 && local.getX() < region.getAbsSizeX()
                && local.getY() >= 0 && local.getY() < region.getAbsSizeY()
                && local.getZ() >= 0 && local.getZ() < region.getAbsSizeZ()) {
                BlockState state = region.getBlockState(local);
                if (!state.isAir()) {
                    return state.mirror(mirror).rotate(rotation);
                }
            }
        }
        return null;
    }
}
