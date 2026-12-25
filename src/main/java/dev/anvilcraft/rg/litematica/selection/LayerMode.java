package dev.anvilcraft.rg.litematica.selection;

import dev.anvilcraft.rg.litematica.LitematicaClientRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.NotNull;

/**
 * The 5 Litematica layer rendering modes.
 */
public enum LayerMode {
    ALL,
    SINGLE_LAYER,
    LAYER_RANGE,
    ALL_BELOW,
    ALL_ABOVE;

    public static @NotNull LayerMode current() {
        try {
            return valueOf(LitematicaClientRules.layerMode);
        } catch (IllegalArgumentException e) {
            return ALL;
        }
    }

    public static @NotNull Direction.Axis currentAxis() {
        return switch (LitematicaClientRules.layerAxis) {
            case "X" -> Direction.Axis.X;
            case "Z" -> Direction.Axis.Z;
            default -> Direction.Axis.Y;
        };
    }

    public boolean isVisible(@NotNull BlockPos worldPos) {
        if (this == ALL) {
            return true;
        }
        int coord = switch (currentAxis()) {
            case X -> worldPos.getX();
            case Y -> worldPos.getY();
            case Z -> worldPos.getZ();
        };
        return switch (this) {
            case ALL -> true;
            case SINGLE_LAYER -> coord == LitematicaClientRules.layerSingle;
            case LAYER_RANGE -> coord >= Math.min(LitematicaClientRules.layerRangeMin, LitematicaClientRules.layerRangeMax)
                && coord <= Math.max(LitematicaClientRules.layerRangeMin, LitematicaClientRules.layerRangeMax);
            case ALL_BELOW -> coord <= LitematicaClientRules.layerSingle;
            case ALL_ABOVE -> coord >= LitematicaClientRules.layerSingle;
        };
    }

    public static void moveLayer(int delta) {
        LayerMode mode = current();
        if (mode == LAYER_RANGE) {
            LitematicaClientRules.layerRangeMin += delta;
            LitematicaClientRules.layerRangeMax += delta;
        } else {
            LitematicaClientRules.layerSingle += delta;
        }
    }
}
