package dev.anvilcraft.rg.litematica.render;

import dev.anvilcraft.rg.api.client.RGColorUtil;
import dev.anvilcraft.rg.api.client.render.RGWorldRenderHelper;
import dev.anvilcraft.rg.litematica.LitematicaClientRules;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.analysis.SchematicVerifier;
import dev.anvilcraft.rg.litematica.analysis.VerifierCategory;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import dev.anvilcraft.rg.litematica.selection.AreaSelection;
import dev.anvilcraft.rg.litematica.selection.AreaSelectionManager;
import dev.anvilcraft.rg.litematica.selection.SubRegion;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Renders 3D area selection boxes (merged via AnvilLib {@code OutlineUtil}),
 * placement bounding boxes, and verifier mismatch highlights using {@link RGWorldRenderHelper}.
 */
public final class LitematicaWorldOverlay {
    private LitematicaWorldOverlay() {
    }

    public static void register() {
        RGWorldRenderHelper.register(LitematicaRG.id("world_overlay"), LitematicaWorldOverlay::collect);
    }

    private static void collect(@NotNull RGWorldRenderHelper.RenderContext ctx) {
        if (!LitematicaClientRules.enableRendering) {
            return;
        }

        // 1. Area selection subregions (merged outer boundary via OutlineUtil)
        AreaSelection selection = AreaSelectionManager.getInstance().getCurrentSelection();
        if (selection != null && !selection.getSubRegions().isEmpty()) {
            int selColor = RGColorUtil.parseArgb(LitematicaClientRules.areaSelectionColor, 0xFF38BDF8);
            List<AABB> boxes = selection.getAllBoxes();
            ctx.drawMergedBoxesOutline(boxes, selColor, 2.0F);
            SubRegion active = selection.getSelectedSubRegion();
            if (active != null) {
                ctx.drawBlockOutline(active.getPos1(), 0xFFFF5555, 2.5F);
                ctx.drawBlockOutline(active.getPos2(), 0xFF55FF55, 2.5F);
            }
        }

        // 2. Placement bounding boxes
        int placementColor = RGColorUtil.parseArgb(LitematicaClientRules.placementBoxColor, 0xFF4ADE80);
        for (SchematicPlacement placement : PlacementManager.getInstance().getPlacements()) {
            if (!placement.isEnabled()) continue;
            ctx.drawBoxOutline(placement.getBoundingBox(), placementColor, 1.5F);
            ctx.drawBlockOutline(placement.getOrigin(), 0xFFFACC15, 2.5F);
        }

        // 3. Schematic Verifier highlighted mismatches
        SchematicVerifier verifier = SchematicVerifier.getInstance();
        for (VerifierCategory cat : VerifierCategory.values()) {
            if (!verifier.isHighlighted(cat)) continue;
            int color = cat == VerifierCategory.WRONG_BLOCK
                ? RGColorUtil.parseArgb(LitematicaClientRules.verifierErrorColor, cat.color())
                : cat.color();
            List<SchematicVerifier.Mismatch> list = verifier.getMismatches(cat);
            int limit = Math.min(list.size(), 512);
            for (int i = 0; i < limit; i++) {
                ctx.drawBlockOutline(list.get(i).pos(), color, 2.0F);
            }
        }
    }
}
