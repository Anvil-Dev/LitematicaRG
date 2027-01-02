package dev.anvilcraft.rg.litematica.tool;

import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.litematica.LitematicaClientRules;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import dev.anvilcraft.rg.litematica.selection.LayerMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-NeoForge (zero-Mixin) Easy Place &amp; Schematic Pick Block handler.
 * <p>
 * Hooks {@link InputEvent.InteractionKeyMappingTriggered} to auto-select the matching block
 * from the player's hotbar/inventory before placement and prevent accidental wrong-block placement,
 * as well as middle-click ghost-block picking.
 */
public final class EasyPlaceHandler {
    private static final EasyPlaceHandler INSTANCE = new EasyPlaceHandler();
    private boolean initialized = false;

    private EasyPlaceHandler() {
    }

    public static EasyPlaceHandler getInstance() {
        return INSTANCE;
    }

    public void init() {
        if (this.initialized) return;
        this.initialized = true;
        NeoForge.EVENT_BUS.addListener(this::onInteractionKey);
    }

    private void onInteractionKey(@NotNull InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        if (mc.gui != null && mc.gui.screen() != null) return;
        if (!LitematicaClientRules.enableRendering) return;

        if (event.isPickBlock() && LitematicaClientRules.pickBlockEnabled) {
            if (handlePickBlock(mc, player)) {
                event.setCanceled(true);
            }
            return;
        }

        if (event.isUseItem() && LitematicaClientRules.easyPlaceMode) {
            handleEasyPlace(mc, player, event);
        }
    }

    private boolean handlePickBlock(Minecraft mc, LocalPlayer player) {
        BlockPos pos = findTargetedGhostPos(mc);
        if (pos == null) return false;
        BlockState expected = findExpectedState(pos);
        if (expected == null || expected.isAir()) return false;
        Item item = expected.getBlock().asItem();
        if (item == Items.AIR) return false;
        if (selectItemInHotbar(player, item)) {
            RGClientNotifier.actionBar(Component.translatableWithFallback(
                "litematica_rg.msg.picked", "Picked: %s", expected.getBlock().getName()));
            return true;
        }
        return false;
    }

    private void handleEasyPlace(Minecraft mc, LocalPlayer player, InputEvent.InteractionKeyMappingTriggered event) {
        if (!(mc.hitResult instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos placePos = bhr.getBlockPos().relative(bhr.getDirection());
        BlockState expected = findExpectedState(placePos);
        if (expected == null || expected.isAir()) {
            return;
        }
        if (LitematicaClientRules.easyPlaceReplaceableOnly && !mc.level.getBlockState(placePos).canBeReplaced()) {
            event.setCanceled(true);
            return;
        }
        Item needed = expected.getBlock().asItem();
        if (needed == Items.AIR) {
            return;
        }
        if (player.getMainHandItem().is(needed)) {
            return;
        }
        if (!selectItemInHotbar(player, needed)) {
            // Prevent accidental placement of the wrong block
            event.setCanceled(true);
            RGClientNotifier.actionBar(Component.translatableWithFallback(
                "litematica_rg.msg.easy_place_missing", "Easy Place: missing %s", expected.getBlock().getName()));
        }
    }

    private static @Nullable BlockPos findTargetedGhostPos(Minecraft mc) {
        if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            BlockPos adjacent = bhr.getBlockPos().relative(bhr.getDirection());
            if (findExpectedState(adjacent) != null) {
                return adjacent;
            }
            if (findExpectedState(bhr.getBlockPos()) != null) {
                return bhr.getBlockPos();
            }
        }
        return null;
    }

    private static @Nullable BlockState findExpectedState(@NotNull BlockPos worldPos) {
        if (!LayerMode.current().isVisible(worldPos)) {
            return null;
        }
        for (SchematicPlacement p : PlacementManager.getInstance().getPlacements()) {
            if (!p.isEnabled()) continue;
            BlockState state = p.getSchematic().getExpectedStateAt(worldPos, p.getOrigin(), p.getRotation(), p.getMirror());
            if (state != null && !state.isAir()) {
                return state;
            }
        }
        return null;
    }

    private static boolean selectItemInHotbar(LocalPlayer player, Item item) {
        Inventory inv = player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = inv.getItem(slot);
            if (!stack.isEmpty() && stack.is(item)) {
                inv.setSelectedSlot(slot);
                return true;
            }
        }
        return false;
    }
}
