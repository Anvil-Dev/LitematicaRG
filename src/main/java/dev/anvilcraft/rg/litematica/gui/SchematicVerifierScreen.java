package dev.anvilcraft.rg.litematica.gui;

import dev.anvilcraft.rg.litematica.analysis.SchematicVerifier;
import dev.anvilcraft.rg.litematica.analysis.VerifierCategory;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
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

    @Override
    protected void init() {
        this.clearWidgets();
        SchematicVerifier verifier = SchematicVerifier.getInstance();
        verifier.scan(PlacementManager.getInstance().getSelectedPlacement());

        int left = Math.max(20, (this.width - 460) / 2);
        int contentW = Math.min(460, this.width - 40);

        this.addRenderableWidget(Button.builder(Component.literal("Rescan Placement"), b -> this.init())
            .bounds(left, 40, 128, 20).build());

        int y = 78;
        for (VerifierCategory cat : VerifierCategory.values()) {
            boolean highlighted = verifier.isHighlighted(cat);
            boolean ignored = verifier.isIgnored(cat);

            this.addRenderableWidget(Button.builder(
                Component.literal(highlighted ? "Highlight: ON" : "Highlight: OFF")
                    .withStyle(highlighted ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                b -> {
                    verifier.toggleHighlight(cat);
                    this.init();
                }
            ).bounds(left + contentW - 196, y, 96, 20).build());

            this.addRenderableWidget(Button.builder(
                Component.literal(ignored ? "Ignored" : "Active")
                    .withStyle(ignored ? ChatFormatting.RED : ChatFormatting.AQUA),
                b -> {
                    verifier.toggleIgnore(cat);
                    this.init();
                }
            ).bounds(left + contentW - 94, y, 94, 20).build());

            y += 28;
        }

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xCC10151E);
        graphics.fill(0, 0, this.width, 34, 0xEE18202D);
        graphics.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 12, 0xFFF1F5F9, true);

        int left = Math.max(20, (this.width - 460) / 2);
        SchematicVerifier verifier = SchematicVerifier.getInstance();
        graphics.text(this.font, "Correct Blocks: " + verifier.getCorrectBlocks(), left + 144, 46, 0xFF4ADE80, true);

        int y = 84;
        for (VerifierCategory cat : VerifierCategory.values()) {
            graphics.fill(left, y - 2, left + 10, y + 10, cat.color());
            graphics.text(this.font, cat.name() + ": " + verifier.getCount(cat), left + 18, y, 0xFFE2E8F0, false);
            y += 28;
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
