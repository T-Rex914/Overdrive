package com.drxstudios.overdrive.culling;

import java.util.Arrays;

/**
 * Small open-addressing cache of "is this block opaque?" answers, owned by the culling worker.
 * Clearing is O(1): bumping the generation invalidates every slot at once.
 */
final class OpacityCache {
    static final byte UNKNOWN = 0;
    static final byte CLEAR = 1;
    static final byte OPAQUE = 2;

    private static final int CAPACITY = 1 << 17; // 131072 slots, ~1.7 MB
    private static final int MASK = CAPACITY - 1;
    private static final int MAX_FILL = (int) (CAPACITY * 0.6);

    private final long[] keys = new long[CAPACITY];
    private final byte[] values = new byte[CAPACITY];
    private final int[] generations = new int[CAPACITY];
    private int generation = 1;
    private int size;

    static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    private static int slot(long key) {
        long h = key * 0x9E3779B97F4A7C15L;
        return (int) (h ^ (h >>> 32)) & MASK;
    }

    byte get(long key) {
        int i = slot(key);
        while (true) {
            if (this.generations[i] != this.generation) {
                return UNKNOWN;
            }
            if (this.keys[i] == key) {
                return this.values[i];
            }
            i = (i + 1) & MASK;
        }
    }

    void put(long key, byte value) {
        if (this.size >= MAX_FILL) {
            this.clear();
        }
        int i = slot(key);
        while (this.generations[i] == this.generation) {
            if (this.keys[i] == key) {
                this.values[i] = value;
                return;
            }
            i = (i + 1) & MASK;
        }
        this.generations[i] = this.generation;
        this.keys[i] = key;
        this.values[i] = value;
        this.size++;
    }

    void clear() {
        this.size = 0;
        if (++this.generation == Integer.MAX_VALUE) {
            Arrays.fill(this.generations, 0);
            this.generation = 1;
        }
    }
}
