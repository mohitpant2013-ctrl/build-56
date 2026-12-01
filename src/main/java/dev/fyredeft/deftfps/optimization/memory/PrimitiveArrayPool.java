package dev.fyredeft.deftfps.optimization.memory;

import java.util.ArrayDeque;

/**
 * Small bounded pool for temporary primitive arrays. Oversized arrays are
 * intentionally not retained, preventing a single huge chunk from pinning RAM.
 */
public final class PrimitiveArrayPool {
    private static final int MAX_ARRAYS_PER_TYPE = 8;
    private static final int MAX_RETAINED_LENGTH = 262144;
    private static final ArrayDeque<float[]> FLOATS = new ArrayDeque<float[]>();
    private static final ArrayDeque<int[]> INTS = new ArrayDeque<int[]>();

    private PrimitiveArrayPool() { }

    public static synchronized float[] acquireFloats(int minimumLength) {
        if (minimumLength < 0) throw new IllegalArgumentException("minimumLength must be non-negative");
        if (minimumLength > MAX_RETAINED_LENGTH) return new float[minimumLength];
        float[] best = null;
        for (float[] candidate : FLOATS) {
            if (candidate.length >= minimumLength && (best == null || candidate.length < best.length)) best = candidate;
        }
        if (best != null) {
            FLOATS.remove(best);
            return best;
        }
        return new float[minimumLength];
    }

    public static synchronized int[] acquireInts(int minimumLength) {
        if (minimumLength < 0) throw new IllegalArgumentException("minimumLength must be non-negative");
        if (minimumLength > MAX_RETAINED_LENGTH) return new int[minimumLength];
        int[] best = null;
        for (int[] candidate : INTS) {
            if (candidate.length >= minimumLength && (best == null || candidate.length < best.length)) best = candidate;
        }
        if (best != null) {
            INTS.remove(best);
            return best;
        }
        return new int[minimumLength];
    }

    public static synchronized void release(float[] array) {
        if (array != null && array.length <= MAX_RETAINED_LENGTH && FLOATS.size() < MAX_ARRAYS_PER_TYPE) FLOATS.addFirst(array);
    }

    public static synchronized void release(int[] array) {
        if (array != null && array.length <= MAX_RETAINED_LENGTH && INTS.size() < MAX_ARRAYS_PER_TYPE) INTS.addFirst(array);
    }

    public static synchronized void clear() {
        FLOATS.clear();
        INTS.clear();
    }
}
