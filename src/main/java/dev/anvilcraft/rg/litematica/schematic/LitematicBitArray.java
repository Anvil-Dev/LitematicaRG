package dev.anvilcraft.rg.litematica.schematic;

/**
 * Authentic Litematica bit-packed {@code long[]} array where entries of variable bit width
 * ({@code >= 2}) may span across 64-bit word boundaries.
 */
public final class LitematicBitArray {
    private final long[] array;
    private final int bitsPerEntry;
    private final long maxEntryValue;
    private final long arraySize;

    public LitematicBitArray(int bitsPerEntry, long arraySize) {
        this(bitsPerEntry, arraySize, new long[(int) ((arraySize * bitsPerEntry + 63L) / 64L)]);
    }

    public LitematicBitArray(int bitsPerEntry, long arraySize, long[] backingArray) {
        if (bitsPerEntry < 1 || bitsPerEntry > 32) {
            throw new IllegalArgumentException("bitsPerEntry out of range: " + bitsPerEntry);
        }
        this.bitsPerEntry = bitsPerEntry;
        this.arraySize = arraySize;
        this.maxEntryValue = (1L << bitsPerEntry) - 1L;
        int expectedLength = (int) ((arraySize * bitsPerEntry + 63L) / 64L);
        if (backingArray.length < expectedLength) {
            this.array = new long[expectedLength];
            System.arraycopy(backingArray, 0, this.array, 0, backingArray.length);
        } else {
            this.array = backingArray;
        }
    }

    public static int bitsForPaletteSize(int paletteSize) {
        int bits = 32 - Integer.numberOfLeadingZeros(Math.max(1, paletteSize - 1));
        return Math.max(2, bits);
    }

    public int getAt(long index) {
        long startOffset = index * (long) this.bitsPerEntry;
        int startArrIndex = (int) (startOffset >>> 6);
        int endArrIndex = (int) (((index + 1L) * (long) this.bitsPerEntry - 1L) >>> 6);
        int startBitOffset = (int) (startOffset & 63L);
        if (startArrIndex == endArrIndex) {
            return (int) ((this.array[startArrIndex] >>> startBitOffset) & this.maxEntryValue);
        }
        int endOffset = 64 - startBitOffset;
        return (int) (((this.array[startArrIndex] >>> startBitOffset) | (this.array[endArrIndex] << endOffset)) & this.maxEntryValue);
    }

    public void setAt(long index, int value) {
        long startOffset = index * (long) this.bitsPerEntry;
        int startArrIndex = (int) (startOffset >>> 6);
        int endArrIndex = (int) (((index + 1L) * (long) this.bitsPerEntry - 1L) >>> 6);
        int startBitOffset = (int) (startOffset & 63L);
        long masked = value & this.maxEntryValue;

        this.array[startArrIndex] = (this.array[startArrIndex] & ~(this.maxEntryValue << startBitOffset)) | (masked << startBitOffset);
        if (startArrIndex != endArrIndex) {
            int endOffset = 64 - startBitOffset;
            int j1 = this.bitsPerEntry - endOffset;
            this.array[endArrIndex] = (this.array[endArrIndex] >>> j1 << j1) | (masked >>> endOffset);
        }
    }

    public long[] getBackingLongArray() {
        return this.array;
    }

    public long size() {
        return this.arraySize;
    }
}
