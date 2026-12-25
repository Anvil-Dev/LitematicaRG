package dev.anvilcraft.rg.litematica.tool;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * All 9 Litematica tool modes.
 */
public enum ToolMode {
    AREA_SELECTION("area_selection", "Area Selection"),
    SCHEMATIC_PLACEMENT("schematic_placement", "Schematic Placement"),
    FILL("fill", "Fill"),
    REPLACE_BLOCK("replace_block", "Replace Block"),
    PASTE_SCHEMATIC("paste_schematic", "Paste Schematic"),
    GRID_PASTE("grid_paste", "Grid Paste"),
    MOVE("move", "Move"),
    DELETE("delete", "Delete"),
    REBUILD("rebuild", "Rebuild");

    private final String id;
    private final String fallbackName;

    ToolMode(String id, String fallbackName) {
        this.id = id;
        this.fallbackName = fallbackName;
    }

    public String id() {
        return this.id;
    }

    public @NotNull Component displayName() {
        return Component.translatableWithFallback("litematica_rg.tool_mode." + this.id, this.fallbackName);
    }

    public ToolMode cycle(int delta) {
        ToolMode[] values = values();
        int idx = Math.floorMod(this.ordinal() + delta, values.length);
        return values[idx];
    }
}
