package dev.anvilcraft.rg.litematica.schematic;

import dev.anvilcraft.rg.litematica.LitematicaRG;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Multi-format schematic reader &amp; writer supporting:
 * <ul>
 *     <li>Native {@code .litematic} (read + write, multi-region bit-packed NBT)</li>
 *     <li>Sponge {@code .schem} (v2 / v3 varint block data)</li>
 *     <li>Classic MCEdit {@code .schematic}</li>
 *     <li>Vanilla {@code .nbt} structure templates</li>
 * </ul>
 */
public final class LitematicFormatIO {
    private static final int LITEMATIC_VERSION = 6;

    private LitematicFormatIO() {
    }

    public static @NotNull LitematicSchematic loadAuto(@NotNull Path path) throws IOException {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".litematic")) {
            return readLitematic(path);
        }
        if (lower.endsWith(".schem")) {
            return readSpongeSchem(path);
        }
        if (lower.endsWith(".schematic")) {
            return readClassicSchematic(path);
        }
        if (lower.endsWith(".nbt")) {
            return readVanillaStructure(path);
        }
        // Fallback: inspect root NBT keys
        CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        if (root.contains("Regions")) {
            return parseLitematicTag(root, stripExt(path));
        }
        if (root.contains("Palette") || root.contains("Schematic")) {
            return parseSpongeTag(root, stripExt(path));
        }
        if (root.contains("palette") && root.contains("blocks")) {
            return parseVanillaStructureTag(root, stripExt(path));
        }
        return parseClassicSchematicTag(root, stripExt(path));
    }

    public static @NotNull LitematicSchematic readLitematic(@NotNull Path path) throws IOException {
        CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        return parseLitematicTag(root, stripExt(path));
    }

    public static @NotNull LitematicSchematic readLitematicBytes(byte @NotNull [] data, @NotNull String fallbackName) throws IOException {
        try (ByteArrayInputStream in = new ByteArrayInputStream(data)) {
            CompoundTag root = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            return parseLitematicTag(root, fallbackName);
        }
    }

    public static byte @NotNull [] writeLitematicBytes(@NotNull LitematicSchematic schematic) throws IOException {
        CompoundTag root = toLitematicTag(schematic);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            NbtIo.writeCompressed(root, out);
            return out.toByteArray();
        }
    }

    public static void writeLitematic(@NotNull LitematicSchematic schematic, @NotNull Path path) throws IOException {
        Files.createDirectories(path.getParent());
        NbtIo.writeCompressed(toLitematicTag(schematic), path);
    }

    private static CompoundTag toLitematicTag(@NotNull LitematicSchematic schematic) {
        CompoundTag root = new CompoundTag();
        root.putInt("Version", LITEMATIC_VERSION);
        root.putInt("SubVersion", 1);
        root.putInt("MinecraftDataVersion", SharedConstants.getCurrentVersion().dataVersion().version());

        CompoundTag meta = new CompoundTag();
        meta.putString("Name", schematic.getName());
        meta.putString("Author", schematic.getAuthor());
        meta.putString("Description", schematic.getDescription());
        meta.putLong("TimeCreated", schematic.getTimeCreated());
        meta.putLong("TimeModified", System.currentTimeMillis());
        meta.putInt("RegionCount", schematic.getRegions().size());
        meta.putInt("TotalBlocks", schematic.getTotalBlocks());
        meta.putInt("TotalVolume", (int) Math.min(Integer.MAX_VALUE, schematic.getTotalVolume()));
        Vec3i enclosing = schematic.getEnclosingSize();
        meta.put("EnclosingSize", writeVec3i(enclosing));
        root.put("Metadata", meta);

        CompoundTag regionsTag = new CompoundTag();
        for (SchematicRegion region : schematic.getRegions().values()) {
            regionsTag.put(region.getName(), writeRegionTag(region));
        }
        root.put("Regions", regionsTag);
        return root;
    }

    private static CompoundTag writeRegionTag(@NotNull SchematicRegion region) {
        CompoundTag tag = new CompoundTag();
        tag.put("Position", writeVec3i(region.getPosition()));
        tag.put("Size", writeVec3i(region.getSize()));

        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> paletteIndex = new LinkedHashMap<>();
        palette.add(Blocks.AIR.defaultBlockState());
        paletteIndex.put(Blocks.AIR.defaultBlockState(), 0);

        for (BlockState state : region.getBlocks().values()) {
            if (!paletteIndex.containsKey(state)) {
                paletteIndex.put(state, palette.size());
                palette.add(state);
            }
        }

        ListTag paletteTag = new ListTag();
        for (BlockState state : palette) {
            paletteTag.add(NbtUtils.writeBlockState(state));
        }
        tag.put("BlockStatePalette", paletteTag);

        int sx = region.getAbsSizeX();
        int sy = region.getAbsSizeY();
        int sz = region.getAbsSizeZ();
        long volume = (long) sx * sy * sz;
        int bits = LitematicBitArray.bitsForPaletteSize(palette.size());
        LitematicBitArray bitArray = new LitematicBitArray(bits, volume);

        for (Map.Entry<BlockPos, BlockState> entry : region.getBlocks().entrySet()) {
            BlockPos pos = entry.getKey();
            if (pos.getX() < 0 || pos.getX() >= sx || pos.getY() < 0 || pos.getY() >= sy || pos.getZ() < 0 || pos.getZ() >= sz) {
                continue;
            }
            long idx = ((long) pos.getY() * sz + pos.getZ()) * sx + pos.getX();
            bitArray.setAt(idx, paletteIndex.getOrDefault(entry.getValue(), 0));
        }
        tag.putLongArray("BlockStates", bitArray.getBackingLongArray());

        ListTag teList = new ListTag();
        for (Map.Entry<BlockPos, CompoundTag> entry : region.getTileEntities().entrySet()) {
            CompoundTag teTag = entry.getValue().copy();
            teTag.putInt("x", entry.getKey().getX());
            teTag.putInt("y", entry.getKey().getY());
            teTag.putInt("z", entry.getKey().getZ());
            teList.add(teTag);
        }
        tag.put("TileEntities", teList);

        ListTag entityList = new ListTag();
        for (CompoundTag entityTag : region.getEntities()) {
            entityList.add(entityTag.copy());
        }
        tag.put("Entities", entityList);

        ListTag ticksList = new ListTag();
        for (CompoundTag tickTag : region.getPendingBlockTicks()) {
            ticksList.add(tickTag.copy());
        }
        tag.put("PendingBlockTicks", ticksList);
        return tag;
    }

    private static LitematicSchematic parseLitematicTag(@NotNull CompoundTag root, @NotNull String fallbackName) {
        CompoundTag meta = root.getCompoundOrEmpty("Metadata");
        String name = meta.getStringOr("Name", fallbackName);
        String author = meta.getStringOr("Author", "Unknown");
        String desc = meta.getStringOr("Description", "");
        LitematicSchematic schematic = new LitematicSchematic(name, author, desc);
        schematic.setTimeCreated(meta.getLongOr("TimeCreated", System.currentTimeMillis()));
        schematic.setTimeModified(meta.getLongOr("TimeModified", System.currentTimeMillis()));

        HolderGetter<Block> blockLookup = BuiltInRegistries.BLOCK;
        CompoundTag regionsTag = root.getCompoundOrEmpty("Regions");
        for (String regionName : regionsTag.keySet()) {
            CompoundTag rTag = regionsTag.getCompoundOrEmpty(regionName);
            BlockPos pos = readBlockPos(rTag.getCompoundOrEmpty("Position"));
            Vec3i size = readVec3i(rTag.getCompoundOrEmpty("Size"));
            SchematicRegion region = new SchematicRegion(regionName, pos, size);

            ListTag paletteTag = rTag.getListOrEmpty("BlockStatePalette");
            List<BlockState> palette = new ArrayList<>(paletteTag.size());
            for (int i = 0; i < paletteTag.size(); i++) {
                palette.add(NbtUtils.readBlockState(blockLookup, paletteTag.getCompoundOrEmpty(i)));
            }
            if (palette.isEmpty()) {
                palette.add(Blocks.AIR.defaultBlockState());
            }

            long[] rawStates = rTag.getLongArray("BlockStates").orElse(new long[0]);
            int sx = region.getAbsSizeX();
            int sy = region.getAbsSizeY();
            int sz = region.getAbsSizeZ();
            long volume = (long) sx * sy * sz;
            int bits = LitematicBitArray.bitsForPaletteSize(palette.size());
            LitematicBitArray bitArray = new LitematicBitArray(bits, volume, rawStates);

            for (int y = 0; y < sy; y++) {
                for (int z = 0; z < sz; z++) {
                    for (int x = 0; x < sx; x++) {
                        long idx = ((long) y * sz + z) * sx + x;
                        int pIdx = bitArray.getAt(idx);
                        if (pIdx >= 0 && pIdx < palette.size()) {
                            BlockState state = palette.get(pIdx);
                            if (!state.isAir()) {
                                region.setBlockState(new BlockPos(x, y, z), state);
                            }
                        }
                    }
                }
            }

            ListTag tileEntities = rTag.getListOrEmpty("TileEntities");
            for (int i = 0; i < tileEntities.size(); i++) {
                CompoundTag te = tileEntities.getCompoundOrEmpty(i);
                BlockPos tePos = new BlockPos(te.getIntOr("x", 0), te.getIntOr("y", 0), te.getIntOr("z", 0));
                region.putTileEntity(tePos, te);
            }

            ListTag entities = rTag.getListOrEmpty("Entities");
            for (int i = 0; i < entities.size(); i++) {
                region.addEntity(entities.getCompoundOrEmpty(i));
            }

            ListTag ticks = rTag.getListOrEmpty("PendingBlockTicks");
            for (int i = 0; i < ticks.size(); i++) {
                region.addPendingBlockTick(ticks.getCompoundOrEmpty(i));
            }

            schematic.addRegion(region);
        }
        return schematic;
    }

    public static @NotNull LitematicSchematic readSpongeSchem(@NotNull Path path) throws IOException {
        CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        return parseSpongeTag(root, stripExt(path));
    }

    private static LitematicSchematic parseSpongeTag(@NotNull CompoundTag root, @NotNull String fallbackName) {
        CompoundTag container = root.contains("Schematic") ? root.getCompoundOrEmpty("Schematic") : root;
        int sx = Math.max(1, container.getShortOr("Width", (short) 1) & 0xFFFF);
        int sy = Math.max(1, container.getShortOr("Height", (short) 1) & 0xFFFF);
        int sz = Math.max(1, container.getShortOr("Length", (short) 1) & 0xFFFF);

        CompoundTag blocksSection = container.contains("Blocks") ? container.getCompoundOrEmpty("Blocks") : container;
        CompoundTag paletteTag = blocksSection.getCompoundOrEmpty("Palette");
        Map<Integer, BlockState> palette = new LinkedHashMap<>();
        for (String stateStr : paletteTag.keySet()) {
            int id = paletteTag.getIntOr(stateStr, 0);
            palette.put(id, parseBlockStateString(stateStr));
        }

        byte[] blockData = blocksSection.getByteArray("Data")
            .orElseGet(() -> container.getByteArray("BlockData").orElse(new byte[0]));

        LitematicSchematic schematic = new LitematicSchematic(fallbackName, "Sponge", "Imported from .schem");
        SchematicRegion region = new SchematicRegion(fallbackName, BlockPos.ZERO, new Vec3i(sx, sy, sz));

        int index = 0;
        int i = 0;
        int maxVolume = sx * sy * sz;
        while (i < blockData.length && index < maxVolume) {
            int value = 0;
            int varintLen = 0;
            while (i < blockData.length) {
                int b = blockData[i++] & 0xFF;
                value |= (b & 0x7F) << (varintLen++ * 7);
                if ((b & 0x80) == 0 || varintLen > 5) {
                    break;
                }
            }
            BlockState state = palette.getOrDefault(value, Blocks.AIR.defaultBlockState());
            if (!state.isAir()) {
                int y = index / (sx * sz);
                int rem = index % (sx * sz);
                int z = rem / sx;
                int x = rem % sx;
                region.setBlockState(new BlockPos(x, y, z), state);
            }
            index++;
        }

        ListTag beList = blocksSection.contains("BlockEntities")
            ? blocksSection.getListOrEmpty("BlockEntities")
            : container.getListOrEmpty("BlockEntities");
        for (int b = 0; b < beList.size(); b++) {
            CompoundTag be = beList.getCompoundOrEmpty(b);
            int[] posArr = be.getIntArray("Pos").orElse(new int[0]);
            if (posArr.length == 3) {
                region.putTileEntity(new BlockPos(posArr[0], posArr[1], posArr[2]), be);
            }
        }

        schematic.addRegion(region);
        return schematic;
    }

    public static @NotNull LitematicSchematic readClassicSchematic(@NotNull Path path) throws IOException {
        CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        return parseClassicSchematicTag(root, stripExt(path));
    }

    private static LitematicSchematic parseClassicSchematicTag(@NotNull CompoundTag root, @NotNull String fallbackName) {
        int sx = Math.max(1, root.getShortOr("Width", (short) 1) & 0xFFFF);
        int sy = Math.max(1, root.getShortOr("Height", (short) 1) & 0xFFFF);
        int sz = Math.max(1, root.getShortOr("Length", (short) 1) & 0xFFFF);
        byte[] blocks = root.getByteArray("Blocks").orElse(new byte[0]);
        LitematicSchematic schematic = new LitematicSchematic(fallbackName, "MCEdit", "Imported from legacy .schematic");
        SchematicRegion region = new SchematicRegion(fallbackName, BlockPos.ZERO, new Vec3i(sx, sy, sz));
        for (int y = 0; y < sy; y++) {
            for (int z = 0; z < sz; z++) {
                for (int x = 0; x < sx; x++) {
                    int idx = (y * sz + z) * sx + x;
                    if (idx < blocks.length) {
                        int legacyId = blocks[idx] & 0xFF;
                        if (legacyId != 0) {
                            region.setBlockState(new BlockPos(x, y, z), mapLegacyId(legacyId));
                        }
                    }
                }
            }
        }
        schematic.addRegion(region);
        return schematic;
    }

    public static @NotNull LitematicSchematic readVanillaStructure(@NotNull Path path) throws IOException {
        CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        return parseVanillaStructureTag(root, stripExt(path));
    }

    private static LitematicSchematic parseVanillaStructureTag(@NotNull CompoundTag root, @NotNull String fallbackName) {
        ListTag sizeTag = root.getListOrEmpty("size");
        int sx = sizeTag.size() >= 3 ? Math.max(1, sizeTag.getIntOr(0, 1)) : 1;
        int sy = sizeTag.size() >= 3 ? Math.max(1, sizeTag.getIntOr(1, 1)) : 1;
        int sz = sizeTag.size() >= 3 ? Math.max(1, sizeTag.getIntOr(2, 1)) : 1;

        HolderGetter<Block> blockLookup = BuiltInRegistries.BLOCK;
        ListTag paletteTag = root.getListOrEmpty("palette");
        List<BlockState> palette = new ArrayList<>(paletteTag.size());
        for (int i = 0; i < paletteTag.size(); i++) {
            palette.add(NbtUtils.readBlockState(blockLookup, paletteTag.getCompoundOrEmpty(i)));
        }

        LitematicSchematic schematic = new LitematicSchematic(fallbackName, "Vanilla", "Imported from .nbt structure");
        SchematicRegion region = new SchematicRegion(fallbackName, BlockPos.ZERO, new Vec3i(sx, sy, sz));

        ListTag blocksTag = root.getListOrEmpty("blocks");
        for (int i = 0; i < blocksTag.size(); i++) {
            CompoundTag bTag = blocksTag.getCompoundOrEmpty(i);
            ListTag posTag = bTag.getListOrEmpty("pos");
            if (posTag.size() < 3) continue;
            BlockPos pos = new BlockPos(posTag.getIntOr(0, 0), posTag.getIntOr(1, 0), posTag.getIntOr(2, 0));
            int stateIdx = bTag.getIntOr("state", 0);
            if (stateIdx >= 0 && stateIdx < palette.size()) {
                BlockState state = palette.get(stateIdx);
                if (!state.isAir()) {
                    region.setBlockState(pos, state);
                }
            }
            if (bTag.contains("nbt")) {
                region.putTileEntity(pos, bTag.getCompoundOrEmpty("nbt"));
            }
        }
        schematic.addRegion(region);
        return schematic;
    }

    private static BlockState parseBlockStateString(String stateStr) {
        try {
            int bracket = stateStr.indexOf('[');
            String blockName = bracket >= 0 ? stateStr.substring(0, bracket) : stateStr;
            Identifier id = Identifier.tryParse(blockName);
            if (id == null) return Blocks.AIR.defaultBlockState();
            Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
            BlockState state = block.defaultBlockState();
            if (bracket >= 0 && stateStr.endsWith("]")) {
                String propsPart = stateStr.substring(bracket + 1, stateStr.length() - 1);
                for (String pair : propsPart.split(",")) {
                    int eq = pair.indexOf('=');
                    if (eq <= 0) continue;
                    String k = pair.substring(0, eq).trim();
                    String v = pair.substring(eq + 1).trim();
                    Property<?> prop = block.getStateDefinition().getProperty(k);
                    if (prop != null) {
                        state = applyProperty(state, prop, v);
                    }
                }
            }
            return state;
        } catch (Exception e) {
            LitematicaRG.LOGGER.debug("Failed to parse block state '{}': {}", stateStr, e.getMessage());
            return Blocks.AIR.defaultBlockState();
        }
    }

    private static <T extends Comparable<T>> BlockState applyProperty(BlockState state, Property<T> prop, String value) {
        Optional<T> parsed = prop.getValue(value);
        return parsed.map(t -> state.setValue(prop, t)).orElse(state);
    }

    private static BlockState mapLegacyId(int id) {
        return switch (id) {
            case 1 -> Blocks.STONE.defaultBlockState();
            case 2 -> Blocks.GRASS_BLOCK.defaultBlockState();
            case 3 -> Blocks.DIRT.defaultBlockState();
            case 4 -> Blocks.COBBLESTONE.defaultBlockState();
            case 5 -> Blocks.OAK_PLANKS.defaultBlockState();
            case 7 -> Blocks.BEDROCK.defaultBlockState();
            case 12 -> Blocks.SAND.defaultBlockState();
            case 13 -> Blocks.GRAVEL.defaultBlockState();
            case 17 -> Blocks.OAK_LOG.defaultBlockState();
            case 20 -> Blocks.GLASS.defaultBlockState();
            case 45 -> Blocks.BRICKS.defaultBlockState();
            case 49 -> Blocks.OBSIDIAN.defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    private static CompoundTag writeVec3i(Vec3i v) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("x", v.getX());
        tag.putInt("y", v.getY());
        tag.putInt("z", v.getZ());
        return tag;
    }

    private static BlockPos readBlockPos(CompoundTag tag) {
        return new BlockPos(tag.getIntOr("x", 0), tag.getIntOr("y", 0), tag.getIntOr("z", 0));
    }

    private static Vec3i readVec3i(CompoundTag tag) {
        return new Vec3i(tag.getIntOr("x", 1), tag.getIntOr("y", 1), tag.getIntOr("z", 1));
    }

    private static String stripExt(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
