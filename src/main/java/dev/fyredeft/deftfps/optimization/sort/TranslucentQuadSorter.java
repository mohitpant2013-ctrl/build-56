package dev.fyredeft.deftfps.optimization.sort;

/** Back-to-front sorter for translucent quad centers, with a reusable-buffer path. */
public final class TranslucentQuadSorter {
    private TranslucentQuadSorter() { }

    /** Convenience method; allocates output and scratch arrays. */
    public static int[] sort(float[] centersXYZ, int quadCount, float cameraX, float cameraY, float cameraZ) {
        validateCenters(centersXYZ, quadCount);
        int[] order = new int[quadCount];
        float[] distances = new float[quadCount];
        sortInto(centersXYZ, quadCount, cameraX, cameraY, cameraZ, order, distances);
        return order;
    }

    /**
     * Sorts into caller-owned arrays without allocating. Both buffers must have
     * at least quadCount entries and must not be shared across concurrent calls.
     */
    public static void sortInto(float[] centersXYZ, int quadCount, float cameraX, float cameraY, float cameraZ,
                                int[] order, float[] distances) {
        validateCenters(centersXYZ, quadCount);
        if (order == null || distances == null || order.length < quadCount || distances.length < quadCount) {
            throw new IllegalArgumentException("Output and scratch buffers must fit quadCount");
        }
        for (int i = 0; i < quadCount; i++) {
            int p = i * 3;
            float dx = centersXYZ[p] - cameraX;
            float dy = centersXYZ[p + 1] - cameraY;
            float dz = centersXYZ[p + 2] - cameraZ;
            distances[i] = dx * dx + dy * dy + dz * dz;
            order[i] = i;
        }
        if (quadCount > 1) {
            quickSort(order, distances, 0, quadCount - 1);
        }
    }

    private static void validateCenters(float[] centersXYZ, int quadCount) {
        if (quadCount < 0 || centersXYZ == null || (long) centersXYZ.length < (long) quadCount * 3L) {
            throw new IllegalArgumentException("Invalid quad center array");
        }
    }

    private static void quickSort(int[] order, float[] distance, int low, int high) {
        int i = low, j = high;
        float pivot = distance[order[(low + high) >>> 1]];
        while (i <= j) {
            while (distance[order[i]] > pivot) i++;
            while (distance[order[j]] < pivot) j--;
            if (i <= j) {
                int swap = order[i];
                order[i] = order[j];
                order[j] = swap;
                i++;
                j--;
            }
        }
        if (low < j) quickSort(order, distance, low, j);
        if (i < high) quickSort(order, distance, i, high);
    }
}
