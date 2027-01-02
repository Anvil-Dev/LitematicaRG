package dev.anvilcraft.rg.litematica.analysis;

import dev.anvilcraft.rg.api.client.RGClientProfileStore;
import dev.anvilcraft.rg.litematica.LitematicaClientRules;
import dev.anvilcraft.rg.litematica.LitematicaRG;
import dev.anvilcraft.rg.litematica.placement.PlacementManager;
import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.gui.HudLayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Computes material lists for {@link SchematicPlacement}s against the live world &amp; player inventory,
 * exports CSV/TXT reports under {@code config/rolling_gate/litematica_rg/material_lists/},
 * and renders the optional HUD tracker.
 */
public final class MaterialListManager implements HudLayer {
    public static final Identifier HUD_LAYER_ID = LitematicaRG.id("material_list_hud");
    private static final MaterialListManager INSTANCE = new MaterialListManager();

    private List<MaterialListEntry> cachedEntries = List.of();
    private long lastRefreshMs = 0L;

    private MaterialListManager() {
    }

    public static MaterialListManager getInstance() {
        return INSTANCE;
    }

    public @NotNull List<MaterialListEntry> getEntries() {
        return this.cachedEntries;
    }

    public @NotNull List<MaterialListEntry> refresh(@Nullable SchematicPlacement placement) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (placement == null || level == null) {
            this.cachedEntries = List.of();
            return this.cachedEntries;
        }
        Map<Block, Integer> totalMap = new HashMap<>();
        Map<Block, Integer> missingMap = new HashMap<>();

        Map<BlockPos, BlockState> expectedBlocks = placement.getSchematic()
            .collectTransformedBlocks(placement.getRotation(), placement.getMirror());
        BlockPos origin = placement.getOrigin();
        BlockPos.MutableBlockPos worldPos = new BlockPos.MutableBlockPos();

        for (Map.Entry<BlockPos, BlockState> entry : expectedBlocks.entrySet()) {
            BlockState expected = entry.getValue();
            if (expected.isAir()) continue;
            Block block = expected.getBlock();
            totalMap.merge(block, 1, Integer::sum);

            worldPos.setWithOffset(origin, entry.getKey());
            BlockState actual = level.getBlockState(worldPos);
            if (!actual.is(block)) {
                missingMap.merge(block, 1, Integer::sum);
            }
        }

        Map<Item, Integer> invCounts = new HashMap<>();
        if (mc.player != null) {
            Inventory inv = mc.player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (!stack.isEmpty()) {
                    invCounts.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
        }

        List<MaterialListEntry> entries = new ArrayList<>(totalMap.size());
        for (Map.Entry<Block, Integer> e : totalMap.entrySet()) {
            Block block = e.getKey();
            Item item = block.asItem();
            int total = e.getValue();
            int missing = missingMap.getOrDefault(block, 0);
            int available = item != Items.AIR ? invCounts.getOrDefault(item, 0) : 0;
            entries.add(new MaterialListEntry(block, item, total, missing, available));
        }
        entries.sort(Comparator.comparingInt(MaterialListEntry::missing).reversed()
            .thenComparing(Comparator.comparingInt(MaterialListEntry::totalRequired).reversed()));

        this.cachedEntries = List.copyOf(entries);
        this.lastRefreshMs = System.currentTimeMillis();
        return this.cachedEntries;
    }

    public @NotNull Path exportCsv(@NotNull String baseName) throws IOException {
        Path dir = RGClientProfileStore.getModDir(LitematicaRG.MODID).resolve("material_lists");
        Files.createDirectories(dir);
        Path out = dir.resolve(baseName.replaceAll("[^a-zA-Z0-9._-]", "_") + ".csv");
        StringBuilder sb = new StringBuilder("Item,ID,Total,Missing,Available\n");
        for (MaterialListEntry e : this.cachedEntries) {
            sb.append('"').append(e.block().getName().getString().replace("\"", "\"\"")).append('"').append(',')
                .append(BuiltInRegistries.BLOCK.getKey(e.block())).append(',')
                .append(e.totalRequired()).append(',')
                .append(e.missing()).append(',')
                .append(e.availableInInventory()).append('\n');
        }
        Files.writeString(out, sb.toString());
        return out;
    }

    public @NotNull Path exportTxt(@NotNull String baseName) throws IOException {
        Path dir = RGClientProfileStore.getModDir(LitematicaRG.MODID).resolve("material_lists");
        Files.createDirectories(dir);
        Path out = dir.resolve(baseName.replaceAll("[^a-zA-Z0-9._-]", "_") + ".txt");
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-32s | %8s | %8s | %9s%n", "Block", "Total", "Missing", "Available"));
        sb.append("-".repeat(66)).append('\n');
        for (MaterialListEntry e : this.cachedEntries) {
            sb.append(String.format("%-32s | %8d | %8d | %9d%n",
                e.block().getName().getString(), e.totalRequired(), e.missing(), e.availableInInventory()));
        }
        Files.writeString(out, sb.toString());
        return out;
    }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics) {
        if (!LitematicaClientRules.showMaterialListHud) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || (mc.gui != null && mc.gui.screen() != null)) {
            return;
        }
        SchematicPlacement active = PlacementManager.getInstance().getSelectedPlacement();
        if (active == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastRefreshMs > 1000L) {
            this.refresh(active);
        }
        if (this.cachedEntries.isEmpty()) {
            return;
        }

        Font font = mc.font;
        int maxLines = Math.max(1, LitematicaClientRules.materialListHudMaxLines);
        List<MaterialListEntry> toShow = this.cachedEntries.stream()
            .filter(e -> e.missing() > 0)
            .limit(maxLines)
            .toList();
        if (toShow.isEmpty()) {
            return;
        }

        Component header = Component.translatableWithFallback(
            "litematica_rg.hud.materials",
            "Materials: %s",
            active.getName()
        ).withStyle(ChatFormatting.GOLD);
        int width = font.width(header) + 12;
        List<Component> lines = new ArrayList<>(toShow.size());
        for (MaterialListEntry e : toShow) {
            String row = e.block().getName().getString() + " : " + e.missing() + " (" + e.availableInInventory() + ")";
            Component comp = Component.literal(row)
                .withStyle(e.availableInInventory() >= e.missing() ? ChatFormatting.GREEN : ChatFormatting.WHITE);
            lines.add(comp);
            width = Math.max(width, font.width(comp) + 12);
        }

        int lineHeight = 11;
        int boxHeight = (lines.size() + 1) * lineHeight + 8;
        int x = graphics.guiWidth() - width - 8;
        int y = 8;

        graphics.fill(x - 1, y - 1, x + width + 1, y + boxHeight + 1, 0xEE334155);
        graphics.fill(x, y, x + width, y + boxHeight, 0xEA0F172A);
        graphics.text(font, header, x + 6, y + 4, 0xFFFBBF24, true);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), x + 6, y + 4 + (i + 1) * lineHeight, 0xFFE2E8F0, false);
        }
    }
}
