package dev.anvilcraft.rg.litematica.sync;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.anvilcraft.rg.api.client.RGClientProfileStore;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.LitematicaServerRules;
import dev.anvilcraft.rg.litematica.network.SyncmaticaDownloadPacket;
import dev.anvilcraft.rg.litematica.network.SyncmaticaPlacementSyncPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side Syncmatica repository stored under {@code world/litematica_sync/}.
 */
public final class SyncmaticaServerManager {
    private static final SyncmaticaServerManager INSTANCE = new SyncmaticaServerManager();

    private final Map<UUID, SyncmaticaEntry> entries = new LinkedHashMap<>();
    private @Nullable Path repoDir;
    private @Nullable MinecraftServer server;

    private SyncmaticaServerManager() {
    }

    public static SyncmaticaServerManager getInstance() {
        return INSTANCE;
    }

    public void onServerStarting(@NotNull MinecraftServer server) {
        this.server = server;
        this.repoDir = server.getWorldPath(LevelResource.ROOT).resolve("litematica_sync");
        this.entries.clear();
        try {
            Files.createDirectories(this.repoDir);
            loadIndex();
        } catch (IOException e) {
            LitematicaRG.LOGGER.error("Failed to initialize litematica_sync repository", e);
        }
    }

    public void onServerStopped() {
        this.entries.clear();
        this.repoDir = null;
        this.server = null;
    }

    public Collection<SyncmaticaEntry> getEntries() {
        return Collections.unmodifiableCollection(this.entries.values());
    }

    public void syncAllToPlayer(@NotNull ServerPlayer player) {
        if (!LitematicaServerRules.enableSyncmatica) return;
        if (!player.connection.hasChannel(SyncmaticaPlacementSyncPacket.TYPE)) return;
        PacketDistributor.sendToPlayer(player, new SyncmaticaPlacementSyncPacket(new ArrayList<>(this.entries.values())));
    }

    public void broadcastAll() {
        if (this.server == null || !LitematicaServerRules.enableSyncmatica) return;
        SyncmaticaPlacementSyncPacket packet = new SyncmaticaPlacementSyncPacket(new ArrayList<>(this.entries.values()));
        for (ServerPlayer player : this.server.getPlayerList().getPlayers()) {
            if (player.connection.hasChannel(SyncmaticaPlacementSyncPacket.TYPE)) {
                PacketDistributor.sendToPlayer(player, packet);
            }
        }
    }

    public boolean handleUpload(@NotNull ServerPlayer player, @NotNull SyncmaticaEntry entry, byte @NotNull [] fileBytes) {
        if (!LitematicaServerRules.enableSyncmatica || this.repoDir == null) {
            return false;
        }
        long maxBytes = (long) LitematicaServerRules.syncmaticaMaxFileSizeKb * 1024L;
        if (fileBytes.length == 0 || fileBytes.length > maxBytes) {
            return false;
        }
        try {
            Path file = this.repoDir.resolve(entry.id() + ".litematic");
            Files.write(file, fileBytes);
            SyncmaticaEntry stored = new SyncmaticaEntry(
                entry.id(),
                entry.name(),
                player.getScoreboardName(),
                entry.dimension(),
                entry.origin(),
                entry.rotation(),
                entry.mirror(),
                fileBytes.length
            );
            this.entries.put(stored.id(), stored);
            saveIndex();
            broadcastAll();
            return true;
        } catch (IOException e) {
            LitematicaRG.LOGGER.error("Failed to save uploaded Syncmatica schematic {}", entry.name(), e);
            return false;
        }
    }

    public void handleDownloadRequest(@NotNull ServerPlayer player, @NotNull UUID id) {
        if (!LitematicaServerRules.enableSyncmatica || this.repoDir == null) return;
        if (!player.connection.hasChannel(SyncmaticaDownloadPacket.TYPE)) return;
        SyncmaticaEntry entry = this.entries.get(id);
        if (entry == null) return;
        Path file = this.repoDir.resolve(id + ".litematic");
        if (!Files.exists(file)) return;
        try {
            byte[] data = Files.readAllBytes(file);
            PacketDistributor.sendToPlayer(player, new SyncmaticaDownloadPacket(entry, data));
        } catch (IOException e) {
            LitematicaRG.LOGGER.error("Failed to read Syncmatica file {}", file, e);
        }
    }

    public void handleRemove(@NotNull ServerPlayer player, @NotNull UUID id) {
        if (!LitematicaServerRules.enableSyncmatica || this.repoDir == null) return;
        SyncmaticaEntry existing = this.entries.get(id);
        if (existing == null) return;
        boolean isOwner = existing.owner().equalsIgnoreCase(player.getScoreboardName());
        boolean isOp = player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        if (!isOwner && !isOp) {
            LitematicaRG.LOGGER.warn(
                "Player {} attempted to remove Syncmatica placement '{}' owned by {} without permission",
                player.getScoreboardName(),
                existing.name(),
                existing.owner()
            );
            return;
        }
        this.entries.remove(id);
        try {
            Files.deleteIfExists(this.repoDir.resolve(id + ".litematic"));
            saveIndex();
        } catch (IOException e) {
            LitematicaRG.LOGGER.warn("Failed to delete Syncmatica file for {}: {}", id, e.getMessage());
        }
        broadcastAll();
    }

    private void loadIndex() throws IOException {
        if (this.repoDir == null) return;
        Path index = this.repoDir.resolve("placements.json");
        if (!Files.exists(index)) return;
        JsonObject root = JsonParser.parseString(Files.readString(index)).getAsJsonObject();
        if (!root.has("entries") || !root.get("entries").isJsonArray()) return;
        for (JsonElement el : root.getAsJsonArray("entries")) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            UUID id = UUID.fromString(o.get("id").getAsString());
            SyncmaticaEntry entry = new SyncmaticaEntry(
                id,
                o.get("name").getAsString(),
                o.has("owner") ? o.get("owner").getAsString() : "Server",
                o.has("dimension") ? o.get("dimension").getAsString() : "minecraft:overworld",
                new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt()),
                Rotation.valueOf(o.get("rotation").getAsString()),
                Mirror.valueOf(o.get("mirror").getAsString()),
                o.has("size") ? o.get("size").getAsLong() : 0L
            );
            this.entries.put(id, entry);
        }
    }

    private void saveIndex() throws IOException {
        if (this.repoDir == null) return;
        JsonObject root = new JsonObject();
        JsonArray arr = new JsonArray();
        for (SyncmaticaEntry e : this.entries.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", e.id().toString());
            o.addProperty("name", e.name());
            o.addProperty("owner", e.owner());
            o.addProperty("dimension", e.dimension());
            o.addProperty("x", e.origin().getX());
            o.addProperty("y", e.origin().getY());
            o.addProperty("z", e.origin().getZ());
            o.addProperty("rotation", e.rotation().name());
            o.addProperty("mirror", e.mirror().name());
            o.addProperty("size", e.fileSizeBytes());
            arr.add(o);
        }
        root.add("entries", arr);
        Files.writeString(this.repoDir.resolve("placements.json"), RGClientProfileStore.GSON.toJson(root));
    }
}
