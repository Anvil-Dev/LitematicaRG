package dev.anvilcraft.rg.litematica.gui;

import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.litematica.project.SchematicProject;
import dev.anvilcraft.rg.litematica.project.SchematicProjectManager;
import dev.anvilcraft.rg.litematica.schematic.SchematicManager;
import dev.anvilcraft.rg.litematica.selection.AreaSelection;
import dev.anvilcraft.rg.litematica.selection.AreaSelectionManager;
import dev.anvilcraft.rg.litematica.selection.SubRegion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

/**
 * Area Selection Manager &amp; Schematic Project incremental saver GUI ({@code M + U}).
 */
public class AreaSelectionScreen extends Screen {
    private final @Nullable Screen parent;
    private @Nullable EditBox nameBox;

    public AreaSelectionScreen(@Nullable Screen parent) {
        super(Component.translatableWithFallback("litematica_rg.gui.area_selections", "Area Selections & Projects"));
        this.parent = parent;
    }

    private int contentWidth() {
        return Math.min(480, Math.max(300, this.width - 24));
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int contentW = this.contentWidth();
        int left = (this.width - contentW) / 2;
        int saveBtnW = Math.min(96, Math.max(76, (contentW - 120) / 2));
        int boxW = Math.max(80, contentW - saveBtnW * 2 - 8);

        AreaSelection current = AreaSelectionManager.getInstance().getCurrentSelection();
        String defaultName = current != null ? current.getName() : "my_build";
        this.nameBox = new EditBox(
            this.font,
            left,
            44,
            boxW,
            20,
            Component.translatableWithFallback("litematica_rg.gui.area.schematic_name", "Schematic Name")
        );
        this.nameBox.setValue(defaultName);
        this.addRenderableWidget(this.nameBox);

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.btn.save_litematic", "Save .litematic"),
            b -> {
                Minecraft mc = Minecraft.getInstance();
                AreaSelection sel = AreaSelectionManager.getInstance().getCurrentSelection();
                if (mc.level == null || mc.player == null || sel == null || sel.getSubRegions().isEmpty()) {
                    RGClientNotifier.toast(
                        Component.translatableWithFallback("litematica_rg.msg.create_selection_first", "Create an area selection first"),
                        RGClientNotifier.COLOR_WARNING
                    );
                    return;
                }
                String name = this.nameBox != null && !this.nameBox.getValue().isBlank() ? this.nameBox.getValue().trim() : sel.getName();
                try {
                    Path out = SchematicManager.getInstance().saveSelection(mc.level, sel, name, mc.player.getScoreboardName());
                    RGClientNotifier.toast(
                        Component.translatableWithFallback("litematica_rg.msg.saved", "Saved: %s", out.getFileName().toString()),
                        RGClientNotifier.COLOR_ENABLED
                    );
                } catch (Exception e) {
                    RGClientNotifier.toast(Component.literal("Save failed: " + e.getMessage()), RGClientNotifier.COLOR_DISABLED);
                }
            }
        ).bounds(left + boxW + 4, 44, saveBtnW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.btn.save_project", "Save Project v+"),
            b -> {
                Minecraft mc = Minecraft.getInstance();
                AreaSelection sel = AreaSelectionManager.getInstance().getCurrentSelection();
                if (mc.level == null || mc.player == null || sel == null || sel.getSubRegions().isEmpty()) {
                    RGClientNotifier.toast(
                        Component.translatableWithFallback("litematica_rg.msg.create_selection_first", "Create an area selection first"),
                        RGClientNotifier.COLOR_WARNING
                    );
                    return;
                }
                String name = this.nameBox != null && !this.nameBox.getValue().isBlank() ? this.nameBox.getValue().trim() : sel.getName();
                try {
                    SchematicProjectManager.getInstance().createOrOpen(name, sel.getOrigin());
                    SchematicProject.VersionEntry ver = SchematicProjectManager.getInstance()
                        .saveNewVersion(mc.level, sel, mc.player.getScoreboardName(), "Saved via GUI");
                    RGClientNotifier.toast(
                        Component.translatableWithFallback("litematica_rg.msg.project_saved", "Project %s saved v%s", name, ver.version()),
                        RGClientNotifier.COLOR_ENABLED
                    );
                    this.init();
                } catch (Exception e) {
                    RGClientNotifier.toast(Component.literal("Project save failed: " + e.getMessage()), RGClientNotifier.COLOR_DISABLED);
                }
            }
        ).bounds(left + boxW + saveBtnW + 8, 44, saveBtnW, 20).build());

        int actionBtnW = Math.min(130, (contentW - 6) / 2);
        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.btn.new_selection", "+ New Selection"),
            b -> {
                Minecraft mc = Minecraft.getInstance();
                BlockPos pos = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
                String name = "Selection " + (AreaSelectionManager.getInstance().getSelections().size() + 1);
                AreaSelectionManager.getInstance().createNew(name, pos);
                this.init();
            }
        ).bounds(left, 72, actionBtnW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.btn.add_subregion", "+ Add SubRegion"),
            b -> {
                Minecraft mc = Minecraft.getInstance();
                BlockPos pos = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
                AreaSelection sel = AreaSelectionManager.getInstance().getOrCreateCurrent(pos);
                sel.addSubRegion(new SubRegion("SubRegion " + (sel.getSubRegions().size() + 1), pos, pos));
                AreaSelectionManager.getInstance().save();
                this.init();
            }
        ).bounds(left + actionBtnW + 6, 72, actionBtnW, 20).build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xCC10151E);
        graphics.fill(0, 0, this.width, 34, 0xEE18202D);
        graphics.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 12, 0xFFF1F5F9, true);

        int contentW = this.contentWidth();
        int left = (this.width - contentW) / 2;
        int y = 104;
        int bottom = this.height - 36;
        AreaSelection sel = AreaSelectionManager.getInstance().getCurrentSelection();
        if (sel == null) {
            Component empty = Component.translatableWithFallback(
                "litematica_rg.gui.area.empty",
                "No active area selection. Hold tool or click '+ New Selection'."
            );
            graphics.text(this.font, this.font.plainSubstrByWidth(empty.getString(), contentW), left, y, 0xFF94A3B8, false);
        } else {
            String header = Component.translatableWithFallback(
                "litematica_rg.gui.area.active",
                "Active: %s (Origin: %s)",
                sel.getName(),
                sel.getOrigin().toShortString()
            ).getString();
            graphics.text(this.font, this.font.plainSubstrByWidth(header, contentW), left, y, 0xFF38BDF8, true);
            y += 16;
            for (SubRegion sr : sel.getSubRegions()) {
                if (y + 14 > bottom) break;
                String line = " - " + sr.getName() + " [" + sr.minPos().toShortString() + " -> " + sr.maxPos().toShortString() + "] " + sr.size().toShortString();
                graphics.text(this.font, this.font.plainSubstrByWidth(line, contentW), left, y, 0xFFE2E8F0, false);
                y += 14;
            }
        }

        SchematicProject proj = SchematicProjectManager.getInstance().getActiveProject();
        if (proj != null && y + 20 <= bottom) {
            y += 8;
            String projLine = Component.translatableWithFallback(
                "litematica_rg.gui.area.project",
                "Active Project: %s (v%s, %s versions)",
                proj.getName(),
                proj.getCurrentVersion(),
                proj.getVersions().size()
            ).getString();
            graphics.text(this.font, this.font.plainSubstrByWidth(projLine, contentW), left, y, 0xFF4ADE80, true);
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
