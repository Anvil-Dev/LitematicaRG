package dev.anvilcraft.rg.litematica.gui;

import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.litematica.LitematicaClient;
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
    private static final int HEADER_Y = 66;
    private static final int LIST_TOP = 82;
    private static final int ROW_H = 14;

    private final @Nullable Screen parent;
    private int scroll = 0;

    public MaterialListScreen(@Nullable Screen parent) {
        super(Component.translatableWithFallback("litematica_rg.gui.material_list", "Material List"));
        this.parent = parent;
    }

    private int contentWidth() {
        return Math.min(520, Math.max(300, this.width - 24));
    }

    private int leftMargin(int contentW) {
        return (this.width - contentW) / 2;
    }

    private int visibleRows() {
        int bottom = this.height - 36;
        return Math.max(1, (bottom - LIST_TOP) / ROW_H);
    }

    private void clampScroll(int entryCount) {
        int maxScroll = Math.max(0, entryCount - this.visibleRows());
        this.scroll = Math.clamp(this.scroll, 0, maxScroll);
    }

    @Override
    protected void init() {
        this.clearWidgets();
        SchematicPlacement active = PlacementManager.getInstance().getSelectedPlacement();
        List<MaterialListEntry> entries = MaterialListManager.getInstance().refresh(active);
        this.clampScroll(entries.size());

        int contentW = this.contentWidth();
        int left = this.leftMargin(contentW);
        int gap = 4;
        int btnW = Math.min(86, (contentW - gap * 3) / 4);

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.btn.refresh", "Refresh"),
            b -> this.init()
        ).bounds(left, 38, btnW, 20).build());

        Component hudState = Component.translatableWithFallback(
            LitematicaClientRules.showMaterialListHud ? "litematica_rg.gui.state.on" : "litematica_rg.gui.state.off",
            LitematicaClientRules.showMaterialListHud ? "ON" : "OFF"
        );
        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.material_list.hud", "HUD: %s", hudState)
                .withStyle(style -> style.withColor(LitematicaClientRules.showMaterialListHud ? 0xFF55FF55 : 0xFFFF6B6B)),
            b -> {
                LitematicaClient.toggleBooleanRule("show_material_list_hud", "Material List HUD");
                this.init();
            }
        ).bounds(left + btnW + gap, 38, btnW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.btn.export_csv", "Export CSV"),
            b -> {
                String name = active != null ? active.getName() : "material_list";
                try {
                    Path out = MaterialListManager.getInstance().exportCsv(name);
                    RGClientNotifier.toast(
                        Component.translatableWithFallback("litematica_rg.msg.exported", "Exported: %s", out.getFileName().toString()),
                        RGClientNotifier.COLOR_ENABLED
                    );
                } catch (Exception e) {
                    RGClientNotifier.toast(Component.literal("Export failed: " + e.getMessage()), RGClientNotifier.COLOR_DISABLED);
                }
            }
        ).bounds(left + (btnW + gap) * 2, 38, btnW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.btn.export_txt", "Export TXT"),
            b -> {
                String name = active != null ? active.getName() : "material_list";
                try {
                    Path out = MaterialListManager.getInstance().exportTxt(name);
                    RGClientNotifier.toast(
                        Component.translatableWithFallback("litematica_rg.msg.exported", "Exported: %s", out.getFileName().toString()),
                        RGClientNotifier.COLOR_ENABLED
                    );
                } catch (Exception e) {
                    RGClientNotifier.toast(Component.literal("Export failed: " + e.getMessage()), RGClientNotifier.COLOR_DISABLED);
                }
            }
        ).bounds(left + (btnW + gap) * 3, 38, btnW, 20).build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            int maxScroll = Math.max(0, MaterialListManager.getInstance().getEntries().size() - this.visibleRows());
            this.scroll = Math.clamp(this.scroll + (scrollY < 0 ? 1 : -1), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xCC10151E);
        graphics.fill(0, 0, this.width, 34, 0xEE18202D);
        graphics.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 12, 0xFFF1F5F9, true);

        int contentW = this.contentWidth();
        int left = this.leftMargin(contentW);
        int colInInv = left + contentW - 44;
        int colMissing = colInInv - 56;
        int colTotal = colMissing - 52;
        int maxBlockW = Math.max(60, colTotal - left - 8);

        graphics.text(this.font, Component.translatableWithFallback("litematica_rg.gui.material_list.col_block", "Block"), left, HEADER_Y, 0xFFFBBF24, true);
        graphics.text(this.font, Component.translatableWithFallback("litematica_rg.gui.material_list.col_total", "Total"), colTotal, HEADER_Y, 0xFFFBBF24, true);
        graphics.text(this.font, Component.translatableWithFallback("litematica_rg.gui.material_list.col_missing", "Missing"), colMissing, HEADER_Y, 0xFFFBBF24, true);
        graphics.text(this.font, Component.translatableWithFallback("litematica_rg.gui.material_list.col_in_inv", "In Inv"), colInInv, HEADER_Y, 0xFFFBBF24, true);

        List<MaterialListEntry> entries = MaterialListManager.getInstance().getEntries();
        this.clampScroll(entries.size());
        int y = LIST_TOP;
        if (entries.isEmpty()) {
            Component empty = Component.translatableWithFallback("litematica_rg.gui.material_list.empty", "No active schematic placement.");
            graphics.text(this.font, this.font.plainSubstrByWidth(empty.getString(), contentW), left, y + 4, 0xFF94A3B8, false);
        }
        int bottom = this.height - 36;
        for (int i = this.scroll; i < entries.size() && y + 12 <= bottom; i++, y += ROW_H) {
            MaterialListEntry e = entries.get(i);
            int color = e.missing() == 0 ? 0xFF4ADE80 : (e.availableInInventory() >= e.missing() ? 0xFF38BDF8 : 0xFFE2E8F0);
            graphics.text(this.font, this.font.plainSubstrByWidth(e.block().getName().getString(), maxBlockW), left, y, color, false);
            graphics.text(this.font, String.valueOf(e.totalRequired()), colTotal, y, 0xFFCBD5E1, false);
            graphics.text(this.font, String.valueOf(e.missing()), colMissing, y, e.missing() > 0 ? 0xFFF87171 : 0xFF4ADE80, false);
            graphics.text(this.font, String.valueOf(e.availableInInventory()), colInInv, y, 0xFFCBD5E1, false);
        }
        int visible = this.visibleRows();
        if (entries.size() > visible) {
            int trackTop = LIST_TOP;
            int trackH = Math.max(1, bottom - trackTop);
            int barX = left + contentW + 4;
            int thumbH = Math.max(16, (int) ((double) visible * trackH / entries.size()));
            int maxScroll = Math.max(1, entries.size() - visible);
            int thumbY = trackTop + (int) ((double) this.scroll / maxScroll * (trackH - thumbH));
            graphics.fill(barX, trackTop, barX + 4, bottom, 0x44334155);
            graphics.fill(barX, thumbY, barX + 4, thumbY + thumbH, 0xCC64748B);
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
