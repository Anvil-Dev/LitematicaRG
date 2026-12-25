package dev.anvilcraft.rg.litematica.project;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.anvilcraft.rg.api.client.RGClientProfileStore;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.schematic.LitematicFormatIO;
import dev.anvilcraft.rg.litematica.schematic.LitematicSchematic;
import dev.anvilcraft.rg.litematica.schematic.SchematicManager;
import dev.anvilcraft.rg.litematica.selection.AreaSelection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/**
 * Manages versioned {@link SchematicProject}s under {@code schematics/projects/<name>/},
 * supporting incremental version saving and version-to-version block diffing.
 */
public final class SchematicProjectManager {
    private static final SchematicProjectManager INSTANCE = new SchematicProjectManager();
    private @Nullable SchematicProject activeProject;

    private SchematicProjectManager() {
    }

    public static SchematicProjectManager getInstance() {
        return INSTANCE;
    }

    public @NotNull Path getProjectsRoot() {
        Path dir = SchematicManager.getInstance().getSchematicsDir().resolve("projects");
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
        }
        return dir;
    }

    public @Nullable SchematicProject getActiveProject() {
        return this.activeProject;
    }

    public @NotNull SchematicProject createOrOpen(@NotNull String name, @NotNull BlockPos origin) throws IOException {
        Path projectDir = getProjectsRoot().resolve(name.replaceAll("[^a-zA-Z0-9._-]", "_"));
        Files.createDirectories(projectDir);
        Path metaFile = projectDir.resolve("project.json");
        if (Files.exists(metaFile)) {
            this.activeProject = loadProject(metaFile);
            return this.activeProject;
        }
        SchematicProject project = new SchematicProject(name, origin);
        this.activeProject = project;
        saveProjectMeta(project, metaFile);
        return project;
    }

    /**
     * Saves a new incremental version ({@code v001.litematic}, {@code v002.litematic}, ...)
     * of the given {@link AreaSelection} into the active project.
     */
    public @NotNull SchematicProject.VersionEntry saveNewVersion(
        @NotNull Level level,
        @NotNull AreaSelection selection,
        @NotNull String author,
        @NotNull String description
    ) throws IOException {
        if (this.activeProject == null) {
            this.createOrOpen(selection.getName(), selection.getOrigin());
        }
        SchematicProject project = Objects.requireNonNull(this.activeProject);
        int nextVer = project.getVersions().size() + 1;
        String fileName = String.format("v%03d.litematic", nextVer);
        Path projectDir = getProjectsRoot().resolve(project.getName().replaceAll("[^a-zA-Z0-9._-]", "_"));
        Files.createDirectories(projectDir);

        LitematicSchematic schematic = SchematicManager.captureSelection(level, selection, project.getName() + " v" + nextVer, author);
        LitematicFormatIO.writeLitematic(schematic, projectDir.resolve(fileName));

        SchematicProject.VersionEntry entry = new SchematicProject.VersionEntry(
            nextVer,
            fileName,
            description,
            System.currentTimeMillis(),
            schematic.getTotalBlocks()
        );
        project.getVersions().add(entry);
        project.setCurrentVersion(nextVer);
        saveProjectMeta(project, projectDir.resolve("project.json"));
        return entry;
    }

    /**
     * Computes a block diff (added / removed / changed) between two versions of the active project.
     */
    public @NotNull DiffResult diffVersions(int fromVersion, int toVersion) throws IOException {
        if (this.activeProject == null) {
            return new DiffResult(0, 0, 0);
        }
        Path projectDir = getProjectsRoot().resolve(this.activeProject.getName().replaceAll("[^a-zA-Z0-9._-]", "_"));
        LitematicSchematic a = LitematicFormatIO.readLitematic(projectDir.resolve(String.format("v%03d.litematic", fromVersion)));
        LitematicSchematic b = LitematicFormatIO.readLitematic(projectDir.resolve(String.format("v%03d.litematic", toVersion)));
        Map<BlockPos, BlockState> mapA = a.collectTransformedBlocks(Rotation.NONE, Mirror.NONE);
        Map<BlockPos, BlockState> mapB = b.collectTransformedBlocks(Rotation.NONE, Mirror.NONE);

        int added = 0, removed = 0, changed = 0;
        for (Map.Entry<BlockPos, BlockState> e : mapB.entrySet()) {
            BlockState prev = mapA.get(e.getKey());
            if (prev == null) {
                added++;
            } else if (!prev.equals(e.getValue())) {
                changed++;
            }
        }
        for (BlockPos pos : mapA.keySet()) {
            if (!mapB.containsKey(pos)) {
                removed++;
            }
        }
        return new DiffResult(added, removed, changed);
    }

    private static SchematicProject loadProject(Path metaFile) throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(metaFile)).getAsJsonObject();
        String name = root.get("name").getAsString();
        BlockPos origin = new BlockPos(
            root.has("x") ? root.get("x").getAsInt() : 0,
            root.has("y") ? root.get("y").getAsInt() : 64,
            root.has("z") ? root.get("z").getAsInt() : 0
        );
        SchematicProject p = new SchematicProject(name, origin);
        if (root.has("currentVersion")) p.setCurrentVersion(root.get("currentVersion").getAsInt());
        if (root.has("versions") && root.get("versions").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("versions")) {
                JsonObject v = el.getAsJsonObject();
                p.getVersions().add(new SchematicProject.VersionEntry(
                    v.get("version").getAsInt(),
                    v.get("fileName").getAsString(),
                    v.has("description") ? v.get("description").getAsString() : "",
                    v.has("timestamp") ? v.get("timestamp").getAsLong() : 0L,
                    v.has("totalBlocks") ? v.get("totalBlocks").getAsInt() : 0
                ));
            }
        }
        return p;
    }

    private static void saveProjectMeta(SchematicProject project, Path metaFile) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("name", project.getName());
        root.addProperty("x", project.getOrigin().getX());
        root.addProperty("y", project.getOrigin().getY());
        root.addProperty("z", project.getOrigin().getZ());
        root.addProperty("currentVersion", project.getCurrentVersion());
        JsonArray versions = new JsonArray();
        for (SchematicProject.VersionEntry v : project.getVersions()) {
            JsonObject o = new JsonObject();
            o.addProperty("version", v.version());
            o.addProperty("fileName", v.fileName());
            o.addProperty("description", v.description());
            o.addProperty("timestamp", v.timestamp());
            o.addProperty("totalBlocks", v.totalBlocks());
            versions.add(o);
        }
        root.add("versions", versions);
        Files.writeString(metaFile, RGClientProfileStore.GSON.toJson(root));
    }

    public record DiffResult(int added, int removed, int changed) {
    }
}
