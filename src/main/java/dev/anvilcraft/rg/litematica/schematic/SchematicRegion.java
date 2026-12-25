package dev.anvilcraft.rg.litematica.schematic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents one named subregion inside a {@link LitematicSchematic}.
 */
public final class SchematicRegion {
    private final String name;
    private final BlockPos position;
    private final Vec3i size;
    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final Map<BlockPos, CompoundTag> tileEntities = new LinkedHashMap<>();
    private final List<CompoundTag> entities = new ArrayList<>();
    private final List<CompoundTag> pendingBlockTicks = new ArrayList<>();

    public SchematicRegion(@NotNull String name, @NotNull BlockPos position, @NotNull Vec3i size) {
        this.name = name;
        this.position = position.immutable();
        this.size = new Vec3i(size.getX(), size.getY(), size.getZ());
    }

    public String getName() {
        return this.name;
    }

    public BlockPos getPosition() {
        return this.position;
    }

    public Vec3i getSize() {
        return this.size;
    }

    public int getAbsSizeX() {
        return Math.max(1, Math.abs(this.size.getX()));
    }

    public int getAbsSizeY() {
        return Math.max(1, Math.abs(this.size.getY()));
    }

    public int getAbsSizeZ() {
        return Math.max(1, Math.abs(this.size.getZ()));
    }

    public long getVolume() {
        return (long) getAbsSizeX() * (long) getAbsSizeY() * (long) getAbsSizeZ();
    }

    public void setBlockState(@NotNull BlockPos localPos, @NotNull BlockState state) {
        if (state.isAir()) {
            this.blocks.remove(localPos);
        } else {
            this.blocks.put(localPos.immutable(), state);
        }
    }

    public @NotNull BlockState getBlockState(@NotNull BlockPos localPos) {
        return this.blocks.getOrDefault(localPos, Blocks.AIR.defaultBlockState());
    }

    public Map<BlockPos, BlockState> getBlocks() {
        return Collections.unmodifiableMap(this.blocks);
    }

    public int getNonAirBlockCount() {
        return this.blocks.size();
    }

    public void putTileEntity(@NotNull BlockPos localPos, @NotNull CompoundTag tag) {
        this.tileEntities.put(localPos.immutable(), tag.copy());
    }

    public @Nullable CompoundTag getTileEntity(@NotNull BlockPos localPos) {
        return this.tileEntities.get(localPos);
    }

    public Map<BlockPos, CompoundTag> getTileEntities() {
        return Collections.unmodifiableMap(this.tileEntities);
    }

    public void addEntity(@NotNull CompoundTag entityTag) {
        this.entities.add(entityTag.copy());
    }

    public List<CompoundTag> getEntities() {
        return Collections.unmodifiableList(this.entities);
    }

    public void addPendingBlockTick(@NotNull CompoundTag tickTag) {
        this.pendingBlockTicks.add(tickTag.copy());
    }

    public List<CompoundTag> getPendingBlockTicks() {
        return Collections.unmodifiableList(this.pendingBlockTicks);
    }

    /**
     * Returns the schematic-relative position for a local region position, accounting for negative region sizes.
     */
    public BlockPos toSchematicPos(@NotNull BlockPos localPos) {
        int ox = this.size.getX() < 0 ? this.position.getX() + this.size.getX() + 1 : this.position.getX();
        int oy = this.size.getY() < 0 ? this.position.getY() + this.size.getY() + 1 : this.position.getY();
        int oz = this.size.getZ() < 0 ? this.position.getZ() + this.size.getZ() + 1 : this.position.getZ();
        return new BlockPos(ox + localPos.getX(), oy + localPos.getY(), oz + localPos.getZ());
    }
}
