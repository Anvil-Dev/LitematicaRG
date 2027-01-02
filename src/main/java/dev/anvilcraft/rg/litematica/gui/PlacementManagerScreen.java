package dev.anvilcraft.rg.litematica.gui;

import dev.anvilcraft.rg.api.client.hud.RGClientNotifier;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import dev.anvilcraft.rg.litematica.schematic.SchematicManager;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaClientManager;
import dev.anvilcraft.rg.litematica.sync.SyncmaticaEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;

/**
 * Schematic Placement Manager, Local Schematic Loader, and Syncmatica Shared Placements GUI ({@code M + P}).
 */
public class PlacementManagerScreen extends Screen {
    private enum ViewTab { PLACEMENTS, LOAD_FILE, SYNCMATICA }

    private static final int LIST_TOP = 68;
    private static final int ROW_H = 24;
    private static final int PLACEMENT_BUTTONS_WIDTH = 200;
    private static final int LOAD_BUTTON_WIDTH = 82;
    private static final int SYNC_BUTTONS_WIDTH = 104;

    private final @Nullable Screen parent;
    private ViewTab tab = ViewTab.PLACEMENTS;
    private int scroll = 0;

    public PlacementManagerScreen(@Nullable Screen parent) {
        super(Component.translatableWithFallback("litematica_rg.gui.placements", "Schematic Placements"));
        this.parent = parent;
    }

    private int contentWidth() {
        return Math.min(560, Math.max(300, this.width - 24));
    }

    private int leftMargin(int contentW) {
        return (this.width - contentW) / 2;
    }

    private int visibleRows() {
        int bottom = this.height - 36;
        return Math.max(1, (bottom - LIST_TOP) / ROW_H);
    }

    private int currentListSize() {
        return switch (this.tab) {
            case PLACEMENTS -> PlacementManager.getInstance().getPlacements().size();
            case LOAD_FILE -> SchematicManager.getInstance().listSchematicFiles().size();
            case SYNCMATICA -> SyncmaticaClientManager.getInstance().getServerEntries().size();
        };
    }

    private void clampScroll() {
        int maxScroll = Math.max(0, this.currentListSize() - this.visibleRows());
        this.scroll = Math.clamp(this.scroll, 0, maxScroll);
    }

    @Override
    protected void init() {
        this.clearWidgets();
        this.clampScroll();

        int contentW = this.contentWidth();
        int left = this.leftMargin(contentW);
        int tabGap = 4;
        int tabW = Math.min(130, (contentW - tabGap * 2) / 3);

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.placements.tab.active", "Active Placements"),
            b -> {
                this.tab = ViewTab.PLACEMENTS;
                this.scroll = 0;
                this.init();
            }
        ).bounds(left, 38, tabW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.placements.tab.load", "Load File"),
            b -> {
                this.tab = ViewTab.LOAD_FILE;
                this.scroll = 0;
                this.init();
            }
        ).bounds(left + tabW + tabGap, 38, tabW, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.placements.tab.syncmatica", "Syncmatica Shared"),
            b -> {
                this.tab = ViewTab.SYNCMATICA;
                this.scroll = 0;
                this.init();
            }
        ).bounds(left + (tabW + tabGap) * 2, 38, tabW, 20).build());

        int y = LIST_TOP;
        int bottom = this.height - 36;
        int rx = left + contentW;

        if (this.tab == ViewTab.PLACEMENTS) {
            List<SchematicPlacement> list = PlacementManager.getInstance().getPlacements();
            SchematicPlacement selected = PlacementManager.getInstance().getSelectedPlacement();
            for (int i = this.scroll; i < list.size() && y + 20 <= bottom; i++, y += ROW_H) {
                SchematicPlacement p = list.get(i);
                boolean isSelected = selected != null && selected.getId().equals(p.getId());

                this.addRenderableWidget(Button.builder(
                    Component.translatableWithFallback("litematica_rg.gui.btn.del", "Del"),
                    b -> {
                        PlacementManager.getInstance().removePlacement(p.getId());
                        this.init();
                    }
                ).bounds(rx - 28, y, 28, 20).build());

                this.addRenderableWidget(Button.builder(
                    Component.translatableWithFallback("litematica_rg.gui.btn.share", "Share"),
                    b -> SyncmaticaClientManager.getInstance().sharePlacement(p)
                ).bounds(rx - 68, y, 38, 20).build());

                this.addRenderableWidget(Button.builder(
                    Component.literal("M:" + p.getMirror().name().charAt(0)),
                    b -> {
                        p.cycleMirror();
                        PlacementManager.getInstance().save();
                        this.init();
                    }
                ).bounds(rx - 104, y, 34, 20).build());

                this.addRenderableWidget(Button.builder(
                    Component.translatableWithFallback("litematica_rg.gui.btn.rot", "Rot"),
                    b -> {
                        p.rotateClockwise();
                        PlacementManager.getInstance().save();
                        this.init();
                    }
                ).bounds(rx - 134, y, 28, 20).build());

                this.addRenderableWidget(Button.builder(
                    Component.translatableWithFallback(
                        p.isEnabled() ? "litematica_rg.gui.state.on" : "litematica_rg.gui.state.off",
                        p.isEnabled() ? "ON" : "OFF"
                    ).withStyle(style -> style.withColor(p.isEnabled() ? 0xFF55FF55 : 0xFFFF6B6B)),
                    b -> {
                        p.setEnabled(!p.isEnabled());
                        PlacementManager.getInstance().save();
                        this.init();
                    }
                ).bounds(rx - 166, y, 30, 20).build());

                this.addRenderableWidget(Button.builder(
                    Component.literal(isSelected ? "★" : "☆")
                        .withStyle(isSelected ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                    b -> {
                        PlacementManager.getInstance().setSelectedId(p.getId());
                        PlacementManager.getInstance().save();
                        this.init();
                    }
                ).bounds(rx - 194, y, 26, 20).build());
            }
        } else if (this.tab == ViewTab.LOAD_FILE) {
            List<Path> files = SchematicManager.getInstance().listSchematicFiles();
            for (int i = this.scroll; i < files.size() && y + 20 <= bottom; i++, y += ROW_H) {
                Path file = files.get(i);
                this.addRenderableWidget(Button.builder(
                    Component.translatableWithFallback("litematica_rg.gui.btn.place_here", "Place Here"),
                    b -> {
                        Minecraft mc = Minecraft.getInstance();
                        BlockPos origin = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
                        SchematicPlacement created = PlacementManager.getInstance().createFromFile(file, origin);
                        if (created != null) {
                            RGClientNotifier.toast(
                                Component.translatableWithFallback("litematica_rg.msg.loaded", "Loaded: %s", created.getName()),
                                RGClientNotifier.COLOR_ENABLED
                            );
                            this.tab = ViewTab.PLACEMENTS;
                            this.scroll = 0;
                            this.init();
                        }
                    }
                ).bounds(rx - LOAD_BUTTON_WIDTH, y, LOAD_BUTTON_WIDTH, 20).build());
            }
        } else {
            List<SyncmaticaEntry> entries = SyncmaticaClientManager.getInstance().getServerEntries();
            for (int i = this.scroll; i < entries.size() && y + 20 <= bottom; i++, y += ROW_H) {
                SyncmaticaEntry e = entries.get(i);
                this.addRenderableWidget(Button.builder(
                    Component.translatableWithFallback("litematica_rg.gui.btn.remove", "Remove"),
                    b -> SyncmaticaClientManager.getInstance().removeShared(e.id())
                ).bounds(rx - 52, y, 52, 20).build());

                this.addRenderableWidget(Button.builder(
                    Component.translatableWithFallback("litematica_rg.gui.btn.sync", "Sync"),
                    b -> SyncmaticaClientManager.getInstance().requestDownload(e.id())
                ).bounds(rx - SYNC_BUTTONS_WIDTH, y, 48, 20).build());
            }
        }

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            int maxScroll = Math.max(0, this.currentListSize() - this.visibleRows());
            int next = Math.clamp(this.scroll + (scrollY < 0 ? 1 : -1), 0, maxScroll);
            if (next != this.scroll) {
                this.scroll = next;
                this.init();
            }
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
        int y = LIST_TOP + 6;
        int bottom = this.height - 36;

        if (this.tab == ViewTab.PLACEMENTS) {
            List<SchematicPlacement> list = PlacementManager.getInstance().getPlacements();
            SchematicPlacement selected = PlacementManager.getInstance().getSelectedPlacement();
            int maxTextW = Math.max(48, contentW - PLACEMENT_BUTTONS_WIDTH);
            if (list.isEmpty()) {
                Component empty = Component.translatableWithFallback(
                    "litematica_rg.gui.placements.empty",
                    "No placements loaded. Switch to 'Load File' to place a schematic."
                );
                graphics.text(this.font, this.font.plainSubstrByWidth(empty.getString(), contentW), left, y, 0xFF94A3B8, false);
            }
            for (int i = this.scroll; i < list.size() && y + 14 <= bottom; i++, y += ROW_H) {
                SchematicPlacement p = list.get(i);
                boolean isSelected = selected != null && selected.getId().equals(p.getId());
                String prefix = isSelected ? "▶ " : "";
                String text = prefix + p.getName() + " @ " + p.getOrigin().toShortString() + " (" + p.getSchematic().getTotalBlocks() + ")";
                int color = isSelected ? 0xFFFBBF24 : 0xFFE2E8F0;
                graphics.text(this.font, this.font.plainSubstrByWidth(text, maxTextW), left, y, color, isSelected);
            }
        } else if (this.tab == ViewTab.LOAD_FILE) {
            List<Path> files = SchematicManager.getInstance().listSchematicFiles();
            int maxTextW = Math.max(48, contentW - LOAD_BUTTON_WIDTH - 8);
            if (files.isEmpty()) {
                Component empty = Component.translatableWithFallback(
                    "litematica_rg.gui.placements.no_files",
                    "No schematics found in schematics/ (.litematic, .schem, .schematic, .nbt)."
                );
                graphics.text(this.font, this.font.plainSubstrByWidth(empty.getString(), contentW), left, y, 0xFF94A3B8, false);
            }
            Path root = SchematicManager.getInstance().getSchematicsDir();
            for (int i = this.scroll; i < files.size() && y + 14 <= bottom; i++, y += ROW_H) {
                String rel = root.relativize(files.get(i)).toString();
                graphics.text(this.font, this.font.plainSubstrByWidth(rel, maxTextW), left, y, 0xFFE2E8F0, false);
            }
        } else {
            List<SyncmaticaEntry> entries = SyncmaticaClientManager.getInstance().getServerEntries();
            int maxTextW = Math.max(48, contentW - SYNC_BUTTONS_WIDTH - 8);
            if (entries.isEmpty()) {
                Component empty = Component.translatableWithFallback(
                    "litematica_rg.gui.placements.no_syncmatica",
                    "No shared Syncmatica placements on this server."
                );
                graphics.text(this.font, this.font.plainSubstrByWidth(empty.getString(), contentW), left, y, 0xFF94A3B8, false);
            }
            for (int i = this.scroll; i < entries.size() && y + 14 <= bottom; i++, y += ROW_H) {
                SyncmaticaEntry e = entries.get(i);
                String text = e.name() + " (" + e.owner() + ") @ " + e.origin().toShortString();
                graphics.text(this.font, this.font.plainSubstrByWidth(text, maxTextW), left, y, 0xFFE2E8F0, false);
            }
        }

        int totalItems = this.currentListSize();
        int visible = this.visibleRows();
        if (totalItems > visible) {
            int trackTop = LIST_TOP;
            int trackH = Math.max(1, bottom - trackTop);
            int barX = left + contentW + 4;
            int thumbH = Math.max(16, (int) ((double) visible * trackH / totalItems));
            int maxScroll = Math.max(1, totalItems - visible);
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
