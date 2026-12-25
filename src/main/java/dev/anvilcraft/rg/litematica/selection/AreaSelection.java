package dev.anvilcraft.rg.litematica.selection;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Multi-subregion area selection used for saving schematics, filling, replacing, and deleting.
 */
public final class AreaSelection {
    private String name;
    private BlockPos origin;
    private final List<SubRegion> subRegions = new ArrayList<>();
    private int selectedIndex = 0;

    public AreaSelection(@NotNull String name, @NotNull BlockPos origin) {
        this.name = name;
        this.origin = origin.immutable();
    }

    public String getName() {
        return this.name;
    }

    public void setName(@NotNull String name) {
        this.name = name;
    }

    public BlockPos getOrigin() {
        return this.origin;
    }

    public void setOrigin(@NotNull BlockPos origin) {
        this.origin = origin.immutable();
    }

    public List<SubRegion> getSubRegions() {
        return Collections.unmodifiableList(this.subRegions);
    }

    public void addSubRegion(@NotNull SubRegion region) {
        this.subRegions.add(region);
        this.selectedIndex = this.subRegions.size() - 1;
    }

    public void removeSubRegion(int index) {
        if (index >= 0 && index < this.subRegions.size()) {
            this.subRegions.remove(index);
            this.selectedIndex = Math.clamp(this.selectedIndex, 0, Math.max(0, this.subRegions.size() - 1));
        }
    }

    public @Nullable SubRegion getSelectedSubRegion() {
        if (this.subRegions.isEmpty()) {
            return null;
        }
        int idx = Math.clamp(this.selectedIndex, 0, this.subRegions.size() - 1);
        return this.subRegions.get(idx);
    }

    public void setSelectedIndex(int index) {
        if (!this.subRegions.isEmpty()) {
            this.selectedIndex = Math.clamp(index, 0, this.subRegions.size() - 1);
        }
    }

    public int getSelectedIndex() {
        return this.selectedIndex;
    }

    public List<AABB> getAllBoxes() {
        List<AABB> boxes = new ArrayList<>(this.subRegions.size());
        for (SubRegion sr : this.subRegions) {
            boxes.add(sr.toAABB());
        }
        return boxes;
    }
}
