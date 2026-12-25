package dev.anvilcraft.rg.litematica.analysis;

/**
 * Schematic Verifier mismatch categories.
 */
public enum VerifierCategory {
    MISSING(0xFF38BDF8),
    EXTRA(0xFFA855F7),
    WRONG_BLOCK(0xFFEF4444),
    WRONG_STATE(0xFFFACC15);

    private final int color;

    VerifierCategory(int color) {
        this.color = color;
    }

    public int color() {
        return this.color;
    }
}
