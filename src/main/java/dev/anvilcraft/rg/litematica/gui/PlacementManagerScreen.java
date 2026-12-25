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

    private final @Nullable Screen parent;
    private ViewTab tab = ViewTab.PLACEMENTS;
    private int scroll = 0;

    public PlacementManagerScreen(@Nullable Screen parent) {
        super(Component.translatableWithFallback("litematica_rg.gui.placements", "Schematic Placements"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int left = Math.max(16, (this.width - 560) / 2);
        int contentW = Math.min(560, this.width - 32);

        this.addRenderableWidget(Button.builder(Component.literal("Active Placements"), b -> {
            this.tab = ViewTab.PLACEMENTS;
            this.scroll = 0;
            this.init();
        }).bounds(left, 38, 130, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Load File"), b -> {
            this.tab = ViewTab.LOAD_FILE;
            this.scroll = 0;
            this.init();
        }).bounds(left + 136, 38, 100, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Syncmatica Shared"), b -> {
            this.tab = ViewTab.SYNCMATICA;
            this.scroll = 0;
            this.init();
        }).bounds(left + 242, 38, 130, 20).build());

        int y = 68;
        int bottom = this.height - 36;
        int rowH = 24;

        if (this.tab == ViewTab.PLACEMENTS) {
            List<SchematicPlacement> list = PlacementManager.getInstance().getPlacements();
            for (int i = this.scroll; i < list.size() && y + 20 < bottom; i++, y += rowH) {
                SchematicPlacement p = list.get(i);
                int rx = left + contentW;
                this.addRenderableWidget(Button.builder(Component.literal("Del"), b -> {
                    PlacementManager.getInstance().removePlacement(p.getId());
                    this.init();
                }).bounds(rx - 34, y, 34, 20).build());

                this.addRenderableWidget(Button.builder(Component.literal("Share"), b -> {
                    SyncmaticaClientManager.getInstance().sharePlacement(p);
                }).bounds(rx - 82, y, 44, 20).build());

                this.addRenderableWidget(Button.builder(Component.literal("Mir:" + p.getMirror().name().charAt(0)), b -> {
                    p.cycleMirror();
                    PlacementManager.getInstance().save();
                    this.init();
                }).bounds(rx - 134, y, 48, 20).build());

                this.addRenderableWidget(Button.builder(Component.literal("Rot"), b -> {
                    p.rotateClockwise();
                    PlacementManager.getInstance().save();
                    this.init();
                }).bounds(rx - 172, y, 34, 20).build());

                this.addRenderableWidget(Button.builder(
                    Component.literal(p.isEnabled() ? "ON" : "OFF")
                        .withStyle(p.isEnabled() ? ChatFormatting.GREEN : ChatFormatting.RED),
                    b -> {
                        p.setEnabled(!p.isEnabled());
                        PlacementManager.getInstance().save();
                        this.init();
                    }
                ).bounds(rx - 210, y, 34, 20).build());
            }
        } else if (this.tab == ViewTab.LOAD_FILE) {
            List<Path> files = SchematicManager.getInstance().listSchematicFiles();
            for (int i = this.scroll; i < files.size() && y + 20 < bottom; i++, y += rowH) {
                Path file = files.get(i);
                this.addRenderableWidget(Button.builder(Component.literal("Place Here"), b -> {
                    Minecraft mc = Minecraft.getInstance();
                    BlockPos origin = mc.player != null ? mc.player.blockPosition() : BlockPos.ZERO;
                    SchematicPlacement created = PlacementManager.getInstance().createFromFile(file, origin);
                    if (created != null) {
                        RGClientNotifier.toast(Component.literal("Loaded: " + created.getName()), RGClientNotifier.COLOR_ENABLED);
                        this.tab = ViewTab.PLACEMENTS;
                        this.init();
                    }
                }).bounds(left + contentW - 86, y, 86, 20).build());
            }
        } else {
            List<SyncmaticaEntry> entries = SyncmaticaClientManager.getInstance().getServerEntries();
            for (int i = this.scroll; i < entries.size() && y + 20 < bottom; i++, y += rowH) {
                SyncmaticaEntry e = entries.get(i);
                this.addRenderableWidget(Button.builder(Component.literal("Remove"), b -> {
                    SyncmaticaClientManager.getInstance().removeShared(e.id());
                }).bounds(left + contentW - 56, y, 56, 20).build());

                this.addRenderableWidget(Button.builder(Component.literal("Sync"), b -> {
                    SyncmaticaClientManager.getInstance().requestDownload(e.id());
                }).bounds(left + contentW - 108, y, 48, 20).build());
            }
        }

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            this.scroll = Math.max(0, this.scroll + (scrollY < 0 ? 1 : -1));
            this.init();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xCC10151E);
        graphics.fill(0, 0, this.width, 34, 0xEE18202D);
        graphics.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 12, 0xFFF1F5F9, true);

        int left = Math.max(16, (this.width - 560) / 2);
        int y = 74;
        int bottom = this.height - 36;
        int rowH = 24;

        if (this.tab == ViewTab.PLACEMENTS) {
            List<SchematicPlacement> list = PlacementManager.getInstance().getPlacements();
            if (list.isEmpty()) {
                graphics.text(this.font, "No placements loaded. Switch to 'Load File' to place a schematic.", left, y, 0xFF94A3B8, false);
            }
            for (int i = this.scroll; i < list.size() && y + 14 < bottom; i++, y += rowH) {
                SchematicPlacement p = list.get(i);
                String text = p.getName() + " @ " + p.getOrigin().toShortString() + " (" + p.getSchematic().getTotalBlocks() + " blks)";
                graphics.text(this.font, this.font.plainSubstrByWidth(text, 330), left, y, 0xFFE2E8F0, false);
            }
        } else if (this.tab == ViewTab.LOAD_FILE) {
            List<Path> files = SchematicManager.getInstance().listSchematicFiles();
            if (files.isEmpty()) {
                graphics.text(this.font, "No schematics found in schematics/ (.litematic, .schem, .schematic, .nbt).", left, y, 0xFF94A3B8, false);
            }
            Path root = SchematicManager.getInstance().getSchematicsDir();
            for (int i = this.scroll; i < files.size() && y + 14 < bottom; i++, y += rowH) {
                String rel = root.relativize(files.get(i)).toString();
                graphics.text(this.font, this.font.plainSubstrByWidth(rel, 440), left, y, 0xFFE2E8F0, false);
            }
        } else {
            List<SyncmaticaEntry> entries = SyncmaticaClientManager.getInstance().getServerEntries();
            if (entries.isEmpty()) {
                graphics.text(this.font, "No shared Syncmatica placements on this server.", left, y, 0xFF94A3B8, false);
            }
            for (int i = this.scroll; i < entries.size() && y + 14 < bottom; i++, y += rowH) {
                SyncmaticaEntry e = entries.get(i);
                String text = e.name() + " by " + e.owner() + " @ " + e.origin().toShortString();
                graphics.text(this.font, this.font.plainSubstrByWidth(text, 420), left, y, 0xFFE2E8F0, false);
            }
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
