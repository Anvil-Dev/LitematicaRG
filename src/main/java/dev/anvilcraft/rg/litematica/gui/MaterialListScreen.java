package dev.anvilcraft.rg.litematica.gui;

import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.litematica.LitematicaClientRules;
import dev.anvilcraft.rg.litematica.analysis.MaterialListEntry;
import dev.anvilcraft.rg.litematica.analysis.MaterialListManager;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;

/**
 * Material List GUI with world/inventory comparison, HUD toggle, and CSV/TXT export ({@code M + L}).
 */
public class MaterialListScreen extends Screen {
    private final @Nullable Screen parent;
    private int scroll = 0;

    public MaterialListScreen(@Nullable Screen parent) {
        super(Component.translatableWithFallback("litematica_rg.gui.material_list", "Material List"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        SchematicPlacement active = PlacementManager.getInstance().getSelectedPlacement();
        MaterialListManager.getInstance().refresh(active);

        int left = Math.max(20, (this.width - 520) / 2);
        this.addRenderableWidget(Button.builder(Component.literal("Refresh"), b -> this.init())
            .bounds(left, 38, 70, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("HUD: " + (LitematicaClientRules.showMaterialListHud ? "ON" : "OFF"))
                .withStyle(LitematicaClientRules.showMaterialListHud ? ChatFormatting.GREEN : ChatFormatting.RED),
            b -> {
                LitematicaClientRules.showMaterialListHud = !LitematicaClientRules.showMaterialListHud;
                this.init();
            }
        ).bounds(left + 76, 38, 86, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Export CSV"), b -> {
            String name = active != null ? active.getName() : "material_list";
            try {
                Path out = MaterialListManager.getInstance().exportCsv(name);
                RGClientNotifier.toast(Component.literal("Exported: " + out.getFileName()), RGClientNotifier.COLOR_ENABLED);
            } catch (Exception e) {
                RGClientNotifier.toast(Component.literal("Export failed: " + e.getMessage()), RGClientNotifier.COLOR_DISABLED);
            }
        }).bounds(left + 168, 38, 84, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Export TXT"), b -> {
            String name = active != null ? active.getName() : "material_list";
            try {
                Path out = MaterialListManager.getInstance().exportTxt(name);
                RGClientNotifier.toast(Component.literal("Exported: " + out.getFileName()), RGClientNotifier.COLOR_ENABLED);
            } catch (Exception e) {
                RGClientNotifier.toast(Component.literal("Export failed: " + e.getMessage()), RGClientNotifier.COLOR_DISABLED);
            }
        }).bounds(left + 258, 38, 84, 20).build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            this.scroll = Math.max(0, this.scroll + (scrollY < 0 ? 1 : -1));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xCC10151E);
        graphics.fill(0, 0, this.width, 34, 0xEE18202D);
        graphics.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 12, 0xFFF1F5F9, true);

        int left = Math.max(20, (this.width - 520) / 2);
        int y = 68;
        graphics.text(this.font, "Block", left, y, 0xFFFBBF24, true);
        graphics.text(this.font, "Total", left + 260, y, 0xFFFBBF24, true);
        graphics.text(this.font, "Missing", left + 340, y, 0xFFFBBF24, true);
        graphics.text(this.font, "In Inv", left + 420, y, 0xFFFBBF24, true);
        y += 14;

        List<MaterialListEntry> entries = MaterialListManager.getInstance().getEntries();
        if (entries.isEmpty()) {
            graphics.text(this.font, "No active schematic placement.", left, y + 6, 0xFF94A3B8, false);
        }
        int bottom = this.height - 36;
        for (int i = this.scroll; i < entries.size() && y + 12 < bottom; i++, y += 14) {
            MaterialListEntry e = entries.get(i);
            int color = e.missing() == 0 ? 0xFF4ADE80 : (e.availableInInventory() >= e.missing() ? 0xFF38BDF8 : 0xFFE2E8F0);
            graphics.text(this.font, this.font.plainSubstrByWidth(e.block().getName().getString(), 245), left, y, color, false);
            graphics.text(this.font, String.valueOf(e.totalRequired()), left + 260, y, 0xFFCBD5E1, false);
            graphics.text(this.font, String.valueOf(e.missing()), left + 340, y, e.missing() > 0 ? 0xFFF87171 : 0xFF4ADE80, false);
            graphics.text(this.font, String.valueOf(e.availableInInventory()), left + 420, y, 0xFFCBD5E1, false);
        }
        super.extractRenderState(graphics);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
