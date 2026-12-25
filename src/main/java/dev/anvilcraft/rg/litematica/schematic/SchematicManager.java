package dev.anvilcraft.rg.litematica.schematic;

import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.selection.AreaSelection;
import dev.anvilcraft.rg.litematica.selection.SubRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Manages the {@code schematics/} directory, cached schematics, and saving area selections.
 */
public final class SchematicManager {
    private static final SchematicManager INSTANCE = new SchematicManager();
    private final Map<Path, LitematicSchematic> cache = new ConcurrentHashMap<>();

    private SchematicManager() {
    }

    public static SchematicManager getInstance() {
        return INSTANCE;
    }

    public @NotNull Path getSchematicsDir() {
        Path dir = FMLPaths.GAMEDIR.get().resolve("schematics");
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
        }
        return dir;
    }

    public @NotNull List<Path> listSchematicFiles() {
        Path dir = getSchematicsDir();
        List<Path> result = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(dir, 3)) {
            stream.filter(Files::isRegularFile)
                .filter(p -> {
                    String lower = p.getFileName().toString().toLowerCase(Locale.ROOT);
                    return lower.endsWith(".litematic") || lower.endsWith(".schem")
                        || lower.endsWith(".schematic") || lower.endsWith(".nbt");
                })
                .sorted(Comparator.comparing(p -> dir.relativize(p).toString().toLowerCase(Locale.ROOT)))
                .forEach(result::add);
        } catch (IOException e) {
            LitematicaRG.LOGGER.warn("Failed to list schematics directory: {}", e.getMessage());
        }
        return result;
    }

    public @Nullable LitematicSchematic load(@NotNull Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        return this.cache.computeIfAbsent(normalized, p -> {
            try {
                return LitematicFormatIO.loadAuto(p);
            } catch (IOException e) {
                LitematicaRG.LOGGER.error("Failed to load schematic {}", p, e);
                return null;
            }
        });
    }

    public void invalidateCache(@NotNull Path path) {
        this.cache.remove(path.toAbsolutePath().normalize());
    }

    /**
     * Captures all blocks and block entities inside an {@link AreaSelection} from the world
     * and writes them to {@code schematics/<name>.litematic}.
     */
    public @NotNull Path saveSelection(
        @NotNull Level level,
        @NotNull AreaSelection selection,
        @NotNull String name,
        @NotNull String author
    ) throws IOException {
        LitematicSchematic schematic = captureSelection(level, selection, name, author);
        String safeName = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!safeName.endsWith(".litematic")) {
            safeName += ".litematic";
        }
        Path out = getSchematicsDir().resolve(safeName);
        LitematicFormatIO.writeLitematic(schematic, out);
        this.cache.put(out.toAbsolutePath().normalize(), schematic);
        return out;
    }

    public static @NotNull LitematicSchematic captureSelection(
        @NotNull Level level,
        @NotNull AreaSelection selection,
        @NotNull String name,
        @NotNull String author
    ) {
        LitematicSchematic schematic = new LitematicSchematic(name, author, "Captured by LitematicaRG");
        BlockPos origin = selection.getOrigin();
        for (SubRegion sr : selection.getSubRegions()) {
            BlockPos min = sr.minPos();
            BlockPos max = sr.maxPos();
            Vec3i size = sr.size();
            BlockPos relPos = min.subtract(origin);
            SchematicRegion region = new SchematicRegion(sr.getName(), relPos, size);
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    for (int x = min.getX(); x <= max.getX(); x++) {
                        cursor.set(x, y, z);
                        BlockState state = level.getBlockState(cursor);
                        if (!state.isAir()) {
                            BlockPos local = new BlockPos(x - min.getX(), y - min.getY(), z - min.getZ());
                            region.setBlockState(local, state);
                            BlockEntity be = level.getBlockEntity(cursor);
                            if (be != null) {
                                CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
                                region.putTileEntity(local, tag);
                            }
                        }
                    }
                }
            }
            schematic.addRegion(region);
        }
        return schematic;
    }
}
