package dev.anvilcraft.rg.litematica.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.lib.v2.rendering.projection.ProjectionRenderer;
import dev.anvilcraft.lib.v2.rendering.projection.ProjectionScene;
import dev.anvilcraft.rg.litematica.LitematicaClientRules;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import dev.anvilcraft.rg.litematica.selection.LayerMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * GPU-cached translucent ghost-block and diff-overlay projection manager powered by
 * AnvilLib's {@link ProjectionScene} + {@link ProjectionRenderer}.
 * <p>
 * Renders in {@link RenderLevelStageEvent.AfterLevel} using standalone passes so it works
 * cleanly with classic transparency, improved transparency (OIT), and shader packs.
 */
public final class LitematicaProjectionManager {
    private static final LitematicaProjectionManager INSTANCE = new LitematicaProjectionManager();

    private final Map<UUID, CachedProjection> renderers = new HashMap<>();
    private String lastLayerSignature = "";
    private int lastAlpha = -1;
    private boolean initialized = false;

    private LitematicaProjectionManager() {
    }

    public static LitematicaProjectionManager getInstance() {
        return INSTANCE;
    }

    public void init() {
        if (this.initialized) return;
        this.initialized = true;
        NeoForge.EVENT_BUS.addListener(this::onRenderAfterLevel);
        NeoForge.EVENT_BUS.addListener(this::onLevelUnload);
    }

    public void invalidateAll() {
        this.lastLayerSignature = "";
    }

    public void disposeAll() {
        for (CachedProjection cached : this.renderers.values()) {
            cached.renderer.close();
        }
        this.renderers.clear();
    }

    private void onLevelUnload(@NotNull LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            this.disposeAll();
        }
    }

    private void onRenderAfterLevel(@NotNull RenderLevelStageEvent.AfterLevel event) {
        if (!LitematicaClientRules.enableRendering) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        List<SchematicPlacement> placements = PlacementManager.getInstance().getPlacements();
        if (placements.isEmpty()) {
            return;
        }

        int alpha = LitematicaClientRules.renderBlocksAsTranslucent
            ? Math.clamp((int) Math.round(LitematicaClientRules.ghostBlockAlpha * 255.0), 1, 255)
            : 255;
        String layerSig = LitematicaClientRules.layerMode + ":" + LitematicaClientRules.layerAxis
            + ":" + LitematicaClientRules.layerSingle
            + ":" + LitematicaClientRules.layerRangeMin
            + ":" + LitematicaClientRules.layerRangeMax;
        boolean globalChanged = !layerSig.equals(this.lastLayerSignature) || alpha != this.lastAlpha;
        this.lastLayerSignature = layerSig;
        this.lastAlpha = alpha;

        Set<UUID> activeIds = new HashSet<>();
        CameraRenderState camera = event.getLevelRenderState().cameraRenderState;
        List<ProjectionRenderer.Prepared> preparedList = new ArrayList<>();

        for (SchematicPlacement placement : placements) {
            if (!placement.isEnabled()) continue;
            activeIds.add(placement.getId());
            CachedProjection cached = this.renderers.computeIfAbsent(placement.getId(), id -> new CachedProjection());
            if (globalChanged || !cached.renderer.isValid() || cached.revision != placement.getRevision()) {
                rebuildProjection(cached, placement, level, alpha);
            }
            PoseStack pose = new PoseStack();
            pose.mulPose(event.getModelViewMatrix());
            BlockPos origin = placement.getOrigin();
            pose.translate(origin.getX() - camera.pos.x, origin.getY() - camera.pos.y, origin.getZ() - camera.pos.z);

            ProjectionRenderer.Prepared prepared = LitematicaClientRules.renderSchematicOverlay
                ? cached.renderer.prepare(pose, camera, level, origin)
                : cached.renderer.prepare(pose, camera);
            if (prepared != null) {
                preparedList.add(prepared);
            }
        }

        // Release renderers for removed/disabled placements
        this.renderers.entrySet().removeIf(entry -> {
            if (!activeIds.contains(entry.getKey())) {
                entry.getValue().renderer.close();
                return true;
            }
            return false;
        });

        if (preparedList.isEmpty()) {
            return;
        }

        var mvStack = RenderSystem.getModelViewStack();
        mvStack.pushMatrix();
        try {
            mvStack.identity();
            ProjectionRenderer.renderAll(preparedList);
        } finally {
            mvStack.popMatrix();
        }
    }

    private static void rebuildProjection(
        CachedProjection cached,
        SchematicPlacement placement,
        ClientLevel level,
        int alpha
    ) {
        BlockPos origin = placement.getOrigin();
        ProjectionScene scene = new ProjectionScene(level, origin);
        LayerMode mode = LayerMode.current();
        Map<BlockPos, BlockState> blocks = placement.getSchematic()
            .collectTransformedBlocks(placement.getRotation(), placement.getMirror());
        for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
            BlockPos local = entry.getKey();
            BlockPos worldPos = origin.offset(local);
            if (mode.isVisible(worldPos)) {
                scene.put(local, entry.getValue(), null);
            }
        }
        cached.renderer.rebuild(scene, alpha);
        cached.revision = placement.getRevision();
    }

    private static final class CachedProjection {
        final ProjectionRenderer renderer = new ProjectionRenderer();
        long revision = -1L;
    }
}
