package dev.anvilcraft.rg.litematica.selection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

/**
 * One axis-aligned box subregion inside an {@link AreaSelection}.
 */
public final class SubRegion {
    private String name;
    private BlockPos pos1;
    private BlockPos pos2;

    public SubRegion(@NotNull String name, @NotNull BlockPos pos1, @NotNull BlockPos pos2) {
        this.name = name;
        this.pos1 = pos1.immutable();
        this.pos2 = pos2.immutable();
    }

    public String getName() {
        return this.name;
    }

    public void setName(@NotNull String name) {
        this.name = name;
    }

    public BlockPos getPos1() {
        return this.pos1;
    }

    public void setPos1(@NotNull BlockPos pos1) {
        this.pos1 = pos1.immutable();
    }

    public BlockPos getPos2() {
        return this.pos2;
    }

    public void setPos2(@NotNull BlockPos pos2) {
        this.pos2 = pos2.immutable();
    }

    public BlockPos minPos() {
        return new BlockPos(
            Math.min(this.pos1.getX(), this.pos2.getX()),
            Math.min(this.pos1.getY(), this.pos2.getY()),
            Math.min(this.pos1.getZ(), this.pos2.getZ())
        );
    }

    public BlockPos maxPos() {
        return new BlockPos(
            Math.max(this.pos1.getX(), this.pos2.getX()),
            Math.max(this.pos1.getY(), this.pos2.getY()),
            Math.max(this.pos1.getZ(), this.pos2.getZ())
        );
    }

    public Vec3i size() {
        BlockPos min = minPos();
        BlockPos max = maxPos();
        return new Vec3i(max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1);
    }

    public AABB toAABB() {
        BlockPos min = minPos();
        BlockPos max = maxPos();
        return new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1.0, max.getY() + 1.0, max.getZ() + 1.0);
    }
}
