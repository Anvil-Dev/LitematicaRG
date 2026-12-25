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
 * Area Selection Manager &amp; Schematic Project incremental saver GUI ({@code M + S}).
 */
public class AreaSelectionScreen extends Screen {
    private final @Nullable Screen parent;
    private @Nullable EditBox nameBox;

    public AreaSelectionScreen(@Nullable Screen parent) {
        super(Component.translatableWithFallback("litematica_rg.gui.area_selections", "Area Selections & Projects"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int left = Math.max(20, (this.width - 480) / 2);
        int width = Math.min(480, this.width - 40);

        AreaSelection current = AreaSelectionManager.getInstance().getCurrentSelection();
        String defaultName = current != null ? current.getName() : "my_build";
        this.nameBox = new EditBox(this.font, left, 46, width - 204, 20, Component.literal("Schematic Name"));
        this.nameBox.setValue(defaultName);
        this.addRenderableWidget(this.nameBox);

        this.addRenderableWidget(Button.builder(Component.literal("Save .litematic"), b -> {
            Minecraft mc = Minecraft.getInstance();
            AreaSelection sel = AreaSelectionManager.getInstance().getCurrentSelection();
            if (mc.level == null || mc.player == null || sel == null || sel.getSubRegions().isEmpty()) {
                RGClientNotifier.toast(Component.literal("Create an area selection first"), RGClientNotifier.COLOR_WARNING);
                return;
            }
            String name = this.nameBox != null && !this.nameBox.getValue().isBlank() ? this.nameBox.getValue().trim() : sel.getName();
            try {
                Path out = SchematicManager.getInstance().saveSelection(mc.level, sel, name, mc.player.getScoreboardName());
                RGClientNotifier.toast(Component.literal("Saved: " + out.getFileName()), RGClientNotifier.COLOR_ENABLED);
            } catch (Exception e) {
                RGClientNotifier.toast(Component.literal("Save failed: " + e.getMessage()), RGClientNotifier.COLOR_DISABLED);
            }
        }).bounds(left + width - 198, 46, 96, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Save Project v+"), b -> {
            Minecraft mc = Minecraft.getInstance();
            AreaSelection sel = AreaSelectionManager.getInstance().getCurrentSelection();
            if (mc.level == null || mc.player == null || sel == null || sel.getSubRegions().isEmpty()) {
                RGClientNotifier.toast(Component.literal("Create an area selection first"), RGClientNotifier.COLOR_WARNING);
                return;
            }
            String name = this.nameBox != null && !this.nameBox.getValue().isBlank() ? this.nameBox.getValue().trim() : sel.getName();
            try {
                SchematicProjectManager.getInstance().createOrOpen(name, sel.getOrigin());
                SchematicProject.VersionEntry ver = SchematicProjectManager.getInstance()
                    .saveNewVersion(mc.level, sel, mc.player.getScoreboardName(), "Saved via GUI");
                RGClientNotifier.toast(Component.literal("Project " + name + " saved v" + ver.version()), RGClientNotifier.COLOR_ENABLED);
                this.init();
            } catch (Exception e) {
                RGClientNotifier.toast(Component.literal("Project save failed: " + e.getMessage()), RGClientNotifier.COLOR_DISABLED);
            }
        }).bounds(left + width - 98, 46, 98, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("+ New Selection"), b -> {
            Minecraft mc = Minecraft.getInstance();
            BlockPos pos = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
            String name = "Selection " + (AreaSelectionManager.getInstance().getSelections().size() + 1);
            AreaSelectionManager.getInstance().createNew(name, pos);
            this.init();
        }).bounds(left, 74, 118, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("+ Add SubRegion"), b -> {
            Minecraft mc = Minecraft.getInstance();
            BlockPos pos = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
            AreaSelection sel = AreaSelectionManager.getInstance().getOrCreateCurrent(pos);
            sel.addSubRegion(new SubRegion("SubRegion " + (sel.getSubRegions().size() + 1), pos, pos));
            AreaSelectionManager.getInstance().save();
            this.init();
        }).bounds(left + 124, 74, 118, 20).build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xCC10151E);
        graphics.fill(0, 0, this.width, 34, 0xEE18202D);
        graphics.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 12, 0xFFF1F5F9, true);

        int left = Math.max(20, (this.width - 480) / 2);
        int y = 108;
        AreaSelection sel = AreaSelectionManager.getInstance().getCurrentSelection();
        if (sel == null) {
            graphics.text(this.font, "No active area selection. Hold stick or click '+ New Selection'.", left, y, 0xFF94A3B8, false);
        } else {
            graphics.text(this.font, "Active: " + sel.getName() + " (Origin: " + sel.getOrigin().toShortString() + ")", left, y, 0xFF38BDF8, true);
            y += 16;
            for (SubRegion sr : sel.getSubRegions()) {
                String line = " - " + sr.getName() + " [" + sr.minPos().toShortString() + " -> " + sr.maxPos().toShortString() + "] Size: " + sr.size().toShortString();
                graphics.text(this.font, line, left, y, 0xFFE2E8F0, false);
                y += 14;
            }
        }

        SchematicProject proj = SchematicProjectManager.getInstance().getActiveProject();
        if (proj != null) {
            y += 10;
            graphics.text(this.font, "Active Project: " + proj.getName() + " (v" + proj.getCurrentVersion() + ", " + proj.getVersions().size() + " versions)", left, y, 0xFF4ADE80, true);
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
