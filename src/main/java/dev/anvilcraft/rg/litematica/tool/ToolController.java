package dev.anvilcraft.rg.litematica.tool;

import dev.anvilcraft.lib.v2.wheel.api.WheelEntryRenderer;
import dev.anvilcraft.lib.v2.wheel.api.WheelMenuBuilder;
import dev.anvilcraft.lib.v2.wheel.api.WheelMenuModel;
import dev.anvilcraft.lib.v2.wheel.api.WheelSelectionEffect;
import dev.anvilcraft.lib.v2.wheel.client.input.WheelScreenController;
import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.litematica.LitematicaClientRules;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import dev.anvilcraft.rg.litematica.selection.AreaSelection;
import dev.anvilcraft.rg.litematica.selection.AreaSelectionManager;
import dev.anvilcraft.rg.litematica.selection.SubRegion;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.NotNull;

/**
 * Controls the active {@link ToolMode}, handles scroll-wheel mode switching,
 * tool item left/right click actions, and opens the AnvilLib {@link WheelMenuBuilder} radial menu.
 */
public final class ToolController {
    private static final ToolController INSTANCE = new ToolController();
    private final WheelScreenController wheelController = new WheelScreenController();
    private ToolMode currentMode = ToolMode.AREA_SELECTION;
    private boolean initialized = false;

    private ToolController() {
    }

    public static ToolController getInstance() {
        return INSTANCE;
    }

    public void init() {
        if (this.initialized) return;
        this.initialized = true;
        NeoForge.EVENT_BUS.addListener(this::onMouseScroll);
        NeoForge.EVENT_BUS.addListener(this::onInteractionKey);
    }

    public @NotNull ToolMode getCurrentMode() {
        return this.currentMode;
    }

    public void setCurrentMode(@NotNull ToolMode mode) {
        this.currentMode = mode;
        RGClientNotifier.actionBar(
            Component.translatableWithFallback("litematica_rg.msg.tool_mode", "Tool Mode: ")
                .withStyle(ChatFormatting.GRAY)
                .append(mode.displayName().copy().withStyle(ChatFormatting.GOLD))
        );
    }

    public void cycleMode(int delta) {
        this.setCurrentMode(this.currentMode.cycle(delta));
    }

    /**
     * Opens AnvilLib's radial wheel menu to select any of the 9 {@link ToolMode}s.
     */
    public void openToolWheel() {
        WheelMenuBuilder builder = WheelMenuBuilder.create()
            .slotsPerPage(9)
            .selectionEffect(WheelSelectionEffect.ANNULAR_SECTOR)
            .withoutFocus();
        for (ToolMode mode : ToolMode.values()) {
            boolean active = mode == this.currentMode;
            builder.action(
                mode.id(),
                mode.displayName(),
                createModeRenderer(mode, active),
                ctx -> this.setCurrentMode(mode)
            );
        }
        WheelMenuModel model = builder.build();
        this.wheelController.openTap(model);
    }

    private static WheelEntryRenderer createModeRenderer(@NotNull ToolMode mode, boolean active) {
        ItemStack icon = new ItemStack(iconForMode(mode));
        String labelText = mode.displayName().getString();
        int textColor = active ? 0xFFFBBF24 : 0xFFE2E8F0;
        return (graphics, pose, width, height) -> {
            graphics.item(icon, -8, -10);
            Font font = Minecraft.getInstance().font;
            String clipped = font.plainSubstrByWidth(labelText, Math.max(44, width - 4));
            graphics.text(font, clipped, -font.width(clipped) / 2, 7, textColor, true);
        };
    }

    private static ItemLike iconForMode(@NotNull ToolMode mode) {
        return switch (mode) {
            case AREA_SELECTION -> Items.STICK;
            case SCHEMATIC_PLACEMENT -> Items.STRUCTURE_BLOCK;
            case FILL -> Items.BRICKS;
            case REPLACE_BLOCK -> Items.PISTON;
            case PASTE_SCHEMATIC -> Items.WRITABLE_BOOK;
            case GRID_PASTE -> Items.IRON_BARS;
            case MOVE -> Items.ENDER_PEARL;
            case DELETE -> Items.TNT;
            case REBUILD -> Items.ANVIL;
        };
    }

    public boolean isHoldingTool(@NotNull LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) return false;
        Identifier expected = Identifier.tryParse(LitematicaClientRules.toolItemId);
        if (expected == null) return false;
        Identifier actual = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return expected.equals(actual);
    }

    private void onMouseScroll(@NotNull InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || (mc.gui != null && mc.gui.screen() != null)) return;
        if (!isHoldingTool(mc.player)) return;
        if (!mc.hasControlDown()) return;
        double delta = event.getScrollDeltaY();
        if (delta == 0) return;
        this.cycleMode(delta > 0 ? -1 : 1);
        event.setCanceled(true);
    }

    private void onInteractionKey(@NotNull InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.gui != null && mc.gui.screen() != null) return;
        if (!isHoldingTool(mc.player)) return;
        if (!event.isAttack() && !event.isUseItem()) return;

        BlockPos target = resolveTargetPos(mc);
        boolean isLeftClick = event.isAttack();

        switch (this.currentMode) {
            case AREA_SELECTION -> {
                if (isLeftClick) {
                    AreaSelectionManager.getInstance().setPos1(target);
                    RGClientNotifier.actionBar(Component.translatableWithFallback(
                        "litematica_rg.msg.area_pos_1", "Set Area Pos 1: %s", target.toShortString()));
                } else {
                    AreaSelectionManager.getInstance().setPos2(target);
                    RGClientNotifier.actionBar(Component.translatableWithFallback(
                        "litematica_rg.msg.area_pos_2", "Set Area Pos 2: %s", target.toShortString()));
                }
                event.setSwingHand(true);
                event.setCanceled(true);
            }
            case SCHEMATIC_PLACEMENT -> {
                SchematicPlacement sel = PlacementManager.getInstance().getSelectedPlacement();
                if (sel != null && !isLeftClick) {
                    sel.setOrigin(target);
                    PlacementManager.getInstance().save();
                    RGClientNotifier.actionBar(Component.translatableWithFallback(
                        "litematica_rg.msg.moved_placement",
                        "Moved placement '%s' to %s",
                        sel.getName(),
                        target.toShortString()
                    ));
                    event.setSwingHand(true);
                    event.setCanceled(true);
                }
            }
            case FILL, REPLACE_BLOCK, PASTE_SCHEMATIC, GRID_PASTE, MOVE, DELETE, REBUILD -> {
                if (!isLeftClick && mc.player.isCreative()) {
                    executeCreativeOperation(mc.player, target);
                    event.setSwingHand(true);
                    event.setCanceled(true);
                }
            }
        }
    }

    private void executeCreativeOperation(LocalPlayer player, BlockPos target) {
        AreaSelection sel = AreaSelectionManager.getInstance().getCurrentSelection();
        SubRegion sr = sel != null ? sel.getSelectedSubRegion() : null;
        if (this.currentMode == ToolMode.DELETE && sr != null && player.connection != null) {
            BlockPos min = sr.minPos();
            BlockPos max = sr.maxPos();
            player.connection.sendCommand(String.format("fill %d %d %d %d %d %d minecraft:air",
                min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ()));
            RGClientNotifier.toast(
                Component.translatableWithFallback("litematica_rg.msg.exec_delete", "Executed Delete in selection"),
                RGClientNotifier.COLOR_WARNING
            );
        } else if (this.currentMode == ToolMode.FILL && sr != null && player.connection != null) {
            Identifier offhandId = BuiltInRegistries.ITEM.getKey(player.getOffhandItem().getItem());
            BlockPos min = sr.minPos();
            BlockPos max = sr.maxPos();
            String blockId = player.getOffhandItem().isEmpty() ? "minecraft:stone" : offhandId.toString();
            player.connection.sendCommand(String.format("fill %d %d %d %d %d %d %s",
                min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ(), blockId));
            RGClientNotifier.toast(
                Component.translatableWithFallback("litematica_rg.msg.exec_fill", "Executed Fill with %s", blockId),
                RGClientNotifier.COLOR_INFO
            );
        } else {
            RGClientNotifier.actionBar(this.currentMode.displayName().getString() + " @ " + target.toShortString());
        }
    }

    private static BlockPos resolveTargetPos(Minecraft mc) {
        if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            return bhr.getBlockPos();
        }
        return mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
    }
}
