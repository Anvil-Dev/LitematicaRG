package dev.anvilcraft.rg.litematica.analysis;

import dev.anvilcraft.rg.litematica.placement.SchematicPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Verifies a {@link SchematicPlacement} against the live {@link ClientLevel}, categorizing
 * mismatches into {@link VerifierCategory#MISSING}, {@link VerifierCategory#EXTRA},
 * {@link VerifierCategory#WRONG_BLOCK}, and {@link VerifierCategory#WRONG_STATE}.
 */
public final class SchematicVerifier {
    private static final SchematicVerifier INSTANCE = new SchematicVerifier();

    private final Map<VerifierCategory, List<Mismatch>> mismatches = new EnumMap<>(VerifierCategory.class);
    private final Set<VerifierCategory> highlightedCategories = EnumSet.of(
        VerifierCategory.WRONG_BLOCK,
        VerifierCategory.WRONG_STATE
    );
    private final Set<VerifierCategory> ignoredCategories = EnumSet.noneOf(VerifierCategory.class);
    private int correctBlocks = 0;

    private SchematicVerifier() {
        for (VerifierCategory c : VerifierCategory.values()) {
            this.mismatches.put(c, new ArrayList<>());
        }
    }

    public static SchematicVerifier getInstance() {
        return INSTANCE;
    }

    public void scan(@Nullable SchematicPlacement placement) {
        for (List<Mismatch> list : this.mismatches.values()) {
            list.clear();
        }
        this.correctBlocks = 0;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (placement == null || level == null) {
            return;
        }

        Map<BlockPos, BlockState> expected = placement.getSchematic()
            .collectTransformedBlocks(placement.getRotation(), placement.getMirror());
        BlockPos origin = placement.getOrigin();

        for (Map.Entry<BlockPos, BlockState> e : expected.entrySet()) {
            BlockPos worldPos = origin.offset(e.getKey());
            BlockState exp = e.getValue();
            BlockState actual = level.getBlockState(worldPos);
            if (actual.equals(exp)) {
                this.correctBlocks++;
            } else if (actual.isAir()) {
                this.mismatches.get(VerifierCategory.MISSING).add(new Mismatch(worldPos, exp, actual));
            } else if (actual.is(exp.getBlock())) {
                this.mismatches.get(VerifierCategory.WRONG_STATE).add(new Mismatch(worldPos, exp, actual));
            } else {
                this.mismatches.get(VerifierCategory.WRONG_BLOCK).add(new Mismatch(worldPos, exp, actual));
            }
        }

        // Scan enclosing box for EXTRA blocks (bounded to avoid huge scans)
        AABB bounds = placement.getBoundingBox();
        long volume = (long) (bounds.maxX - bounds.minX) * (long) (bounds.maxY - bounds.minY) * (long) (bounds.maxZ - bounds.minZ);
        if (volume <= 262_144L) {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int y = (int) bounds.minY; y < (int) bounds.maxY; y++) {
                for (int z = (int) bounds.minZ; z < (int) bounds.maxZ; z++) {
                    for (int x = (int) bounds.minX; x < (int) bounds.maxX; x++) {
                        BlockPos local = new BlockPos(x - origin.getX(), y - origin.getY(), z - origin.getZ());
                        if (expected.containsKey(local)) continue;
                        cursor.set(x, y, z);
                        BlockState actual = level.getBlockState(cursor);
                        if (!actual.isAir()) {
                            this.mismatches.get(VerifierCategory.EXTRA)
                                .add(new Mismatch(cursor.immutable(), null, actual));
                        }
                    }
                }
            }
        }
    }

    public int getCorrectBlocks() {
        return this.correctBlocks;
    }

    public List<Mismatch> getMismatches(@NotNull VerifierCategory category) {
        if (this.ignoredCategories.contains(category)) {
            return List.of();
        }
        return Collections.unmodifiableList(this.mismatches.get(category));
    }

    public int getCount(@NotNull VerifierCategory category) {
        return this.mismatches.get(category).size();
    }

    public boolean isHighlighted(@NotNull VerifierCategory category) {
        return this.highlightedCategories.contains(category) && !this.ignoredCategories.contains(category);
    }

    public void toggleHighlight(@NotNull VerifierCategory category) {
        if (!this.highlightedCategories.remove(category)) {
            this.highlightedCategories.add(category);
        }
    }

    public boolean isIgnored(@NotNull VerifierCategory category) {
        return this.ignoredCategories.contains(category);
    }

    public void toggleIgnore(@NotNull VerifierCategory category) {
        if (!this.ignoredCategories.remove(category)) {
            this.ignoredCategories.add(category);
        }
    }

    public record Mismatch(@NotNull BlockPos pos, @Nullable BlockState expected, @NotNull BlockState actual) {
    }
}
