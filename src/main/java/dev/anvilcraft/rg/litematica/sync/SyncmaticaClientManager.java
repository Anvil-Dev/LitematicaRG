package dev.anvilcraft.rg.litematica.sync;

import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.network.SyncmaticaRemovePacket;
import dev.anvilcraft.rg.litematica.network.SyncmaticaRequestDownloadPacket;
import dev.anvilcraft.rg.litematica.network.SyncmaticaUploadPacket;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import dev.anvilcraft.rg.litematica.schematic.LitematicFormatIO;
import dev.anvilcraft.rg.litematica.schematic.LitematicSchematic;
import dev.anvilcraft.rg.litematica.schematic.SchematicManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Client-side Syncmatica state and network actions.
 */
public final class SyncmaticaClientManager {
    private static final SyncmaticaClientManager INSTANCE = new SyncmaticaClientManager();
    private final List<SyncmaticaEntry> serverEntries = new ArrayList<>();

    private SyncmaticaClientManager() {
    }

    public static SyncmaticaClientManager getInstance() {
        return INSTANCE;
    }

    public List<SyncmaticaEntry> getServerEntries() {
        return Collections.unmodifiableList(this.serverEntries);
    }

    public void updateEntries(@NotNull List<SyncmaticaEntry> entries) {
        this.serverEntries.clear();
        this.serverEntries.addAll(entries);
    }

    public void clear() {
        this.serverEntries.clear();
    }

    public void sharePlacement(@NotNull SchematicPlacement placement) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        try {
            byte[] bytes = LitematicFormatIO.writeLitematicBytes(placement.getSchematic());
            SyncmaticaEntry entry = new SyncmaticaEntry(
                placement.getId(),
                placement.getName(),
                mc.player.getScoreboardName(),
                mc.level.dimension().identifier().toString(),
                placement.getOrigin(),
                placement.getRotation(),
                placement.getMirror(),
                bytes.length
            );
            ClientPacketDistributor.sendToServer(new SyncmaticaUploadPacket(entry, bytes));
            placement.setSynced(true);
            RGClientNotifier.toast(Component.literal("Shared '" + placement.getName() + "' via Syncmatica"), RGClientNotifier.COLOR_ENABLED);
        } catch (IOException e) {
            LitematicaRG.LOGGER.error("Failed to serialize placement for Syncmatica upload", e);
        }
    }

    public void requestDownload(@NotNull UUID id) {
        ClientPacketDistributor.sendToServer(new SyncmaticaRequestDownloadPacket(id));
    }

    public void removeShared(@NotNull UUID id) {
        ClientPacketDistributor.sendToServer(new SyncmaticaRemovePacket(id));
    }

    public void handleDownloaded(@NotNull SyncmaticaEntry entry, byte @NotNull [] data) {
        try {
            Path cacheDir = SchematicManager.getInstance().getSchematicsDir().resolve("syncmatica");
            Files.createDirectories(cacheDir);
            Path localFile = cacheDir.resolve(entry.id() + ".litematic");
            Files.write(localFile, data);
            LitematicSchematic schematic = LitematicFormatIO.readLitematicBytes(data, entry.name());
            SchematicPlacement placement = new SchematicPlacement(entry.id(), entry.name(), localFile, schematic, entry.origin());
            placement.setRotation(entry.rotation());
            placement.setMirror(entry.mirror());
            placement.setSynced(true);
            PlacementManager.getInstance().addPlacement(placement);
            RGClientNotifier.toast(Component.literal("Synced placement: " + entry.name()), RGClientNotifier.COLOR_INFO);
        } catch (IOException e) {
            LitematicaRG.LOGGER.error("Failed to load downloaded Syncmatica schematic {}", entry.name(), e);
        }
    }
}
