package dev.anvilcraft.rg.litematica.gui;

import dev.anvilcraft.rg.api.client.gui.RGConfigScreen;
import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.litematica.LitematicaClientRules;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.tool.ToolController;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Main LitematicaRG menu hub (default hotkey: {@code M}).
 */
public class LitematicaMainScreen extends Screen {
    private final @Nullable Screen parent;

    public LitematicaMainScreen(@Nullable Screen parent) {
        super(Component.translatableWithFallback("litematica_rg.gui.main.title", "LitematicaRG Main Menu"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int colW = 190;
        int gap = 12;
        int leftX = this.width / 2 - colW - gap / 2;
        int rightX = this.width / 2 + gap / 2;
        int y = 52;
        int step = 26;

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.placements", "Schematic Placements"),
            b -> open(new PlacementManagerScreen(this))
        ).bounds(leftX, y, colW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.area_selections", "Area Selections & Projects"),
            b -> open(new AreaSelectionScreen(this))
        ).bounds(rightX, y, colW, 20).build());

        y += step;
        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.material_list", "Material List"),
            b -> open(new MaterialListScreen(this))
        ).bounds(leftX, y, colW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.verifier", "Schematic Verifier"),
            b -> open(new SchematicVerifierScreen(this))
        ).bounds(rightX, y, colW, 20).build());

        y += step;
        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.config", "Configuration & Hotkeys"),
            b -> open(RGConfigScreen.openNamespace(this, LitematicaRG.MODID))
        ).bounds(leftX, y, colW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Tool Mode Wheel: " + ToolController.getInstance().getCurrentMode().displayName().getString()),
            b -> {
                this.onClose();
                ToolController.getInstance().openToolWheel();
            }
        ).bounds(rightX, y, colW, 20).build());

        y += step + 8;
        this.addRenderableWidget(Button.builder(
            Component.literal("Rendering: " + (LitematicaClientRules.enableRendering ? "ON" : "OFF"))
                .withStyle(LitematicaClientRules.enableRendering ? ChatFormatting.GREEN : ChatFormatting.RED),
            b -> {
                LitematicaClientRules.enableRendering = !LitematicaClientRules.enableRendering;
                RGClientNotifier.notifyToggle("Schematic Rendering", LitematicaClientRules.enableRendering);
                this.rebuildWidgets();
            }
        ).bounds(leftX, y, colW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Easy Place: " + (LitematicaClientRules.easyPlaceMode ? "ON" : "OFF"))
                .withStyle(LitematicaClientRules.easyPlaceMode ? ChatFormatting.GREEN : ChatFormatting.RED),
            b -> {
                LitematicaClientRules.easyPlaceMode = !LitematicaClientRules.easyPlaceMode;
                RGClientNotifier.notifyToggle("Easy Place", LitematicaClientRules.easyPlaceMode);
                this.rebuildWidgets();
            }
        ).bounds(rightX, y, colW, 20).build());

        this.addRenderableWidget(Button.builder(
            CommonComponents.GUI_DONE,
            b -> this.onClose()
        ).bounds(this.width / 2 - 60, this.height - 28, 120, 20).build());
    }

    private void open(Screen screen) {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(screen);
        }
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xCC10151E);
        graphics.fill(0, 0, this.width, 36, 0xEE18202D);
        graphics.fill(0, 36, this.width, 37, 0xFF334155);
        graphics.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 13, 0xFFF1F5F9, true);
        super.extractRenderState(graphics);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
