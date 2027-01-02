package dev.anvilcraft.rg.litematica.gui;

import dev.anvilcraft.rg.litematica.analysis.SchematicVerifier;
import dev.anvilcraft.rg.litematica.analysis.VerifierCategory;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Interactive Schematic Verifier GUI to inspect, highlight, and ignore mismatch categories ({@code M + V}).
 */
public class SchematicVerifierScreen extends Screen {
    private final @Nullable Screen parent;

    public SchematicVerifierScreen(@Nullable Screen parent) {
        super(Component.translatableWithFallback("litematica_rg.gui.verifier", "Schematic Verifier"));
        this.parent = parent;
    }

    private int contentWidth() {
        return Math.min(460, Math.max(300, this.width - 24));
    }

    private int rightButtonWidth(int contentW) {
        return Math.min(92, Math.max(66, (contentW - 140) / 2));
    }

    @Override
    protected void init() {
        this.clearWidgets();
        SchematicVerifier verifier = SchematicVerifier.getInstance();
        verifier.scan(PlacementManager.getInstance().getSelectedPlacement());

        int contentW = this.contentWidth();
        int left = (this.width - contentW) / 2;
        int btnW = this.rightButtonWidth(contentW);

        this.addRenderableWidget(Button.builder(
            Component.translatableWithFallback("litematica_rg.gui.verifier.rescan", "Rescan Placement"),
            b -> this.init()
        ).bounds(left, 40, Math.min(128, contentW / 2), 20).build());

        int y = 74;
        for (VerifierCategory cat : VerifierCategory.values()) {
            boolean highlighted = verifier.isHighlighted(cat);
            boolean ignored = verifier.isIgnored(cat);

            Component stateComp = Component.translatableWithFallback(
                highlighted ? "litematica_rg.gui.state.on" : "litematica_rg.gui.state.off",
                highlighted ? "ON" : "OFF"
            );
            this.addRenderableWidget(Button.builder(
                Component.translatableWithFallback("litematica_rg.gui.verifier.highlight", "Highlight: %s", stateComp)
                    .withStyle(style -> style.withColor(highlighted ? 0xFF55FF55 : 0xFFFF6B6B)),
                b -> {
                    verifier.toggleHighlight(cat);
                    this.init();
                }
            ).bounds(left + contentW - btnW * 2 - 4, y, btnW, 20).build());

            this.addRenderableWidget(Button.builder(
                Component.translatableWithFallback(
                    ignored ? "litematica_rg.gui.verifier.ignored" : "litematica_rg.gui.verifier.active",
                    ignored ? "Ignored" : "Active"
                ).withStyle(style -> style.withColor(ignored ? 0xFFFF6B6B : 0xFF38BDF8)),
                b -> {
                    verifier.toggleIgnore(cat);
                    this.init();
                }
            ).bounds(left + contentW - btnW, y, btnW, 20)
                .tooltip(Tooltip.create(Component.translatableWithFallback(
                    "litematica_rg.gui.verifier.ignore_tooltip",
                    "Click to ignore or include this mismatch category"
                )))
                .build());

            y += 26;
        }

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
        int btnW = this.rightButtonWidth(contentW);
        int rescanW = Math.min(128, contentW / 2);

        SchematicVerifier verifier = SchematicVerifier.getInstance();
        String correctText = Component.translatableWithFallback(
            "litematica_rg.gui.verifier.correct_blocks",
            "Correct Blocks: %s",
            verifier.getCorrectBlocks()
        ).getString();
        graphics.text(
            this.font,
            this.font.plainSubstrByWidth(correctText, Math.max(60, contentW - rescanW - 10)),
            left + rescanW + 10,
            46,
            0xFF4ADE80,
            true
        );

        int maxLabelW = Math.max(60, contentW - btnW * 2 - 28);
        int y = 80;
        for (VerifierCategory cat : VerifierCategory.values()) {
            graphics.fill(left, y - 2, left + 10, y + 10, cat.color());
            String catName = Component.translatableWithFallback(
                "litematica_rg.verifier.category." + cat.name().toLowerCase(),
                cat.name()
            ).getString();
            String line = catName + ": " + verifier.getCount(cat);
            graphics.text(this.font, this.font.plainSubstrByWidth(line, maxLabelW), left + 16, y, 0xFFE2E8F0, false);
            y += 26;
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
