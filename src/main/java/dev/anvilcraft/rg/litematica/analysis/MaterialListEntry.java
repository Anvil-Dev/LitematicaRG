package dev.anvilcraft.rg.litematica.analysis;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

/**
 * One material row in a schematic material list.
 */
public record MaterialListEntry(
    @NotNull Block block,
    @NotNull Item item,
    int totalRequired,
    int missing,
    int availableInInventory
) {
    public int placed() {
        return Math.max(0, this.totalRequired - this.missing);
    }

    public int stillNeeded() {
        return Math.max(0, this.missing - this.availableInInventory);
    }
}
