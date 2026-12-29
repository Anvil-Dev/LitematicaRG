package dev.anvilcraft.rg.litematica.placement;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.anvilcraft.rg.api.client.RGClientProfileStore;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.schematic.LitematicSchematic;
import dev.anvilcraft.rg.litematica.schematic.SchematicManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Manages active client {@link SchematicPlacement}s with JSON persistence via {@link RGClientProfileStore}.
 */
public final class PlacementManager {
    private static final String PROFILE_NAME = "placements";
    private static final PlacementManager INSTANCE = new PlacementManager();

    private final List<SchematicPlacement> placements = new ArrayList<>();
    private @Nullable UUID selectedId;
    private boolean loaded = false;

    private PlacementManager() {
    }

    public static PlacementManager getInstance() {
        return INSTANCE;
    }

    public void ensureLoaded() {
        if (!this.loaded) {
            this.load();
        }
    }

    public List<SchematicPlacement> getPlacements() {
        this.ensureLoaded();
        return Collections.unmodifiableList(this.placements);
    }

    public @Nullable SchematicPlacement getSelectedPlacement() {
        this.ensureLoaded();
        if (this.placements.isEmpty()) {
            return null;
        }
        if (this.selectedId != null) {
            for (SchematicPlacement p : this.placements) {
                if (p.getId().equals(this.selectedId)) {
                    return p;
                }
            }
        }
        return this.placements.getFirst();
    }

    public void setSelectedId(@Nullable UUID id) {
        this.ensureLoaded();
        this.selectedId = id;
    }

    public @Nullable SchematicPlacement getById(@NotNull UUID id) {
        this.ensureLoaded();
        for (SchematicPlacement p : this.placements) {
            if (p.getId().equals(id)) {
                return p;
            }
        }
        return null;
    }

    public @NotNull SchematicPlacement addPlacement(@NotNull SchematicPlacement placement) {
        this.ensureLoaded();
        this.placements.removeIf(p -> p.getId().equals(placement.getId()));
        this.placements.add(placement);
        this.selectedId = placement.getId();
        this.save();
        return placement;
    }

    public @Nullable SchematicPlacement createFromFile(@NotNull Path path, @NotNull BlockPos origin) {
        this.ensureLoaded();
        LitematicSchematic schematic = SchematicManager.getInstance().load(path);
        if (schematic == null) {
            return null;
        }
        SchematicPlacement placement = new SchematicPlacement(
            UUID.randomUUID(),
            schematic.getName(),
            path,
            schematic,
            origin
        );
        return this.addPlacement(placement);
    }

    public void removePlacement(@NotNull UUID id) {
        this.ensureLoaded();
        this.placements.removeIf(p -> p.getId().equals(id));
        if (id.equals(this.selectedId)) {
            this.selectedId = this.placements.isEmpty() ? null : this.placements.getFirst().getId();
        }
        this.save();
    }

    public void markAllDirty() {
        for (SchematicPlacement p : this.placements) {
            p.markDirty();
        }
    }

    public void load() {
        this.loaded = true;
        this.placements.clear();
        JsonObject root = RGClientProfileStore.loadJson(LitematicaRG.MODID, PROFILE_NAME);
        if (root.has("selectedId")) {
            try {
                this.selectedId = UUID.fromString(root.get("selectedId").getAsString());
            } catch (Exception ignored) {
                this.selectedId = null;
            }
        }
        if (!root.has("placements") || !root.get("placements").isJsonArray()) {
            return;
        }
        for (JsonElement el : root.getAsJsonArray("placements")) {
            if (!el.isJsonObject()) continue;
            JsonObject obj = el.getAsJsonObject();
            if (!obj.has("path")) continue;
            Path path = Path.of(obj.get("path").getAsString());
            LitematicSchematic schematic;
            try {
                schematic = SchematicManager.getInstance().load(path);
            } catch (Exception e) {
                LitematicaRG.LOGGER.warn("Deferred/failed loading schematic {}: {}", path, e.getMessage());
                continue;
            }
            if (schematic == null) continue;
            UUID id = obj.has("id") ? UUID.fromString(obj.get("id").getAsString()) : UUID.randomUUID();
            String name = obj.has("name") ? obj.get("name").getAsString() : schematic.getName();
            BlockPos origin = new BlockPos(
                obj.has("x") ? obj.get("x").getAsInt() : 0,
                obj.has("y") ? obj.get("y").getAsInt() : 64,
                obj.has("z") ? obj.get("z").getAsInt() : 0
            );
            SchematicPlacement p = new SchematicPlacement(id, name, path, schematic, origin);
            if (obj.has("rotation")) {
                try { p.setRotation(Rotation.valueOf(obj.get("rotation").getAsString())); } catch (Exception ignored) {}
            }
            if (obj.has("mirror")) {
                try { p.setMirror(Mirror.valueOf(obj.get("mirror").getAsString())); } catch (Exception ignored) {}
            }
            if (obj.has("enabled")) p.setEnabled(obj.get("enabled").getAsBoolean());
            if (obj.has("locked")) p.setLocked(obj.get("locked").getAsBoolean());
            this.placements.add(p);
        }
    }

    public void save() {
        JsonObject root = new JsonObject();
        if (this.selectedId != null) {
            root.addProperty("selectedId", this.selectedId.toString());
        }
        JsonArray arr = new JsonArray();
        for (SchematicPlacement p : this.placements) {
            if (p.getSchematicPath() == null) continue;
            JsonObject obj = new JsonObject();
            obj.addProperty("id", p.getId().toString());
            obj.addProperty("name", p.getName());
            obj.addProperty("path", p.getSchematicPath().toAbsolutePath().toString());
            obj.addProperty("x", p.getOrigin().getX());
            obj.addProperty("y", p.getOrigin().getY());
            obj.addProperty("z", p.getOrigin().getZ());
            obj.addProperty("rotation", p.getRotation().name());
            obj.addProperty("mirror", p.getMirror().name());
            obj.addProperty("enabled", p.isEnabled());
            obj.addProperty("locked", p.isLocked());
            arr.add(obj);
        }
        root.add("placements", arr);
        RGClientProfileStore.saveJson(LitematicaRG.MODID, PROFILE_NAME, root);
    }
}
