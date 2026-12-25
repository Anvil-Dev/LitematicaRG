package dev.anvilcraft.rg.litematica.project;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a versioned creative schematic project saved under {@code schematics/projects/<name>/}.
 */
public final class SchematicProject {
    private final String name;
    private BlockPos origin;
    private int currentVersion;
    private final List<VersionEntry> versions = new ArrayList<>();

    public SchematicProject(@NotNull String name, @NotNull BlockPos origin) {
        this.name = name;
        this.origin = origin.immutable();
    }

    public String getName() {
        return this.name;
    }

    public BlockPos getOrigin() {
        return this.origin;
    }

    public void setOrigin(@NotNull BlockPos origin) {
        this.origin = origin.immutable();
    }

    public int getCurrentVersion() {
        return this.currentVersion;
    }

    public void setCurrentVersion(int currentVersion) {
        this.currentVersion = currentVersion;
    }

    public List<VersionEntry> getVersions() {
        return this.versions;
    }

    public record VersionEntry(int version, String fileName, String description, long timestamp, int totalBlocks) {
    }
}
