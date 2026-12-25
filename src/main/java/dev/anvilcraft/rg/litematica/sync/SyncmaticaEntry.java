package dev.anvilcraft.rg.litematica.sync;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Shared Syncmatica placement metadata synchronized between server and clients.
 */
public record SyncmaticaEntry(
    @NotNull UUID id,
    @NotNull String name,
    @NotNull String owner,
    @NotNull String dimension,
    @NotNull BlockPos origin,
    @NotNull Rotation rotation,
    @NotNull Mirror mirror,
    long fileSizeBytes
) {
}
