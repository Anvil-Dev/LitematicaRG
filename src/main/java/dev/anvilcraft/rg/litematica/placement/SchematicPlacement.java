package dev.anvilcraft.rg.litematica.placement;

import dev.anvilcraft.rg.litematica.schematic.LitematicSchematic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.UUID;

/**
 * Represents one placed schematic instance in the world with origin, rotation, mirror, and sync metadata.
 */
public final class SchematicPlacement {
    private final UUID id;
    private String name;
    private final @Nullable Path schematicPath;
    private final LitematicSchematic schematic;
    private BlockPos origin;
    private Rotation rotation = Rotation.NONE;
    private Mirror mirror = Mirror.NONE;
    private boolean enabled = true;
    private boolean locked = false;
    private boolean synced = false;
    private long revision = 1L;

    public SchematicPlacement(
        @NotNull UUID id,
        @NotNull String name,
        @Nullable Path schematicPath,
        @NotNull LitematicSchematic schematic,
        @NotNull BlockPos origin
    ) {
        this.id = id;
        this.name = name;
        this.schematicPath = schematicPath;
        this.schematic = schematic;
        this.origin = origin.immutable();
    }

    public UUID getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(@NotNull String name) {
        this.name = name;
    }

    public @Nullable Path getSchematicPath() {
        return this.schematicPath;
    }

    public LitematicSchematic getSchematic() {
        return this.schematic;
    }

    public BlockPos getOrigin() {
        return this.origin;
    }

    public void setOrigin(@NotNull BlockPos origin) {
        if (!this.locked) {
            this.origin = origin.immutable();
            this.revision++;
        }
    }

    public void nudge(@NotNull Vec3i delta) {
        if (!this.locked) {
            this.origin = this.origin.offset(delta);
            this.revision++;
        }
    }

    public Rotation getRotation() {
        return this.rotation;
    }

    public void setRotation(@NotNull Rotation rotation) {
        if (!this.locked) {
            this.rotation = rotation;
            this.revision++;
        }
    }

    public void rotateClockwise() {
        Rotation next = switch (this.rotation) {
            case NONE -> Rotation.CLOCKWISE_90;
            case CLOCKWISE_90 -> Rotation.CLOCKWISE_180;
            case CLOCKWISE_180 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.NONE;
        };
        this.setRotation(next);
    }

    public Mirror getMirror() {
        return this.mirror;
    }

    public void setMirror(@NotNull Mirror mirror) {
        if (!this.locked) {
            this.mirror = mirror;
            this.revision++;
        }
    }

    public void cycleMirror() {
        Mirror next = switch (this.mirror) {
            case NONE -> Mirror.LEFT_RIGHT;
            case LEFT_RIGHT -> Mirror.FRONT_BACK;
            case FRONT_BACK -> Mirror.NONE;
        };
        this.setMirror(next);
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        this.revision++;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public boolean isSynced() {
        return this.synced;
    }

    public void setSynced(boolean synced) {
        this.synced = synced;
    }

    public long getRevision() {
        return this.revision;
    }

    public void markDirty() {
        this.revision++;
    }

    public AABB getBoundingBox() {
        Vec3i size = this.schematic.getEnclosingSize();
        BlockPos p1 = this.origin;
        BlockPos p2 = this.origin.offset(LitematicSchematic.transformPos(
            new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1),
            this.rotation,
            this.mirror
        ));
        return new AABB(
            Math.min(p1.getX(), p2.getX()),
            Math.min(p1.getY(), p2.getY()),
            Math.min(p1.getZ(), p2.getZ()),
            Math.max(p1.getX(), p2.getX()) + 1.0,
            Math.max(p1.getY(), p2.getY()) + 1.0,
            Math.max(p1.getZ(), p2.getZ()) + 1.0
        );
    }
}
