package dev.fyredeft.deftfps.optimization.culling;

/**
 * Computes face-to-face connectivity through a 16x16x16 section.
 * opaque[] is indexed as (y << 8) | (z << 4) | x; true means movement is blocked.
 * The flood fill is deliberately pure Java and can run on a worker snapshot.
 */
public final class SectionVisibility {
    public static final int EDGE = 16;
    public static final int CELLS = EDGE * EDGE * EDGE;
    private final boolean[] visited = new boolean[CELLS];
    private final int[] queue = new int[CELLS];
    private final int[] masks = new int[6];

    public int[] compute(boolean[] opaque) {
        if (opaque == null || opaque.length != CELLS) {
            throw new IllegalArgumentException("Expected exactly 4096 opacity cells");
        }
        for (int i = 0; i < 6; i++) masks[i] = 0;
        for (Direction source : Direction.values()) {
            floodFromFace(opaque, source);
        }
        return masks.clone();
    }

    private void floodFromFace(boolean[] opaque, Direction source) {
        for (int i = 0; i < CELLS; i++) visited[i] = false;
        int read = 0, write = 0;

        for (int a = 0; a < EDGE; a++) {
            for (int b = 0; b < EDGE; b++) {
                int x, y, z;
                switch (source) {
                    case DOWN: x = a; y = 0; z = b; break;
                    case UP: x = a; y = 15; z = b; break;
                    case NORTH: x = a; y = b; z = 0; break;
                    case SOUTH: x = a; y = b; z = 15; break;
                    case WEST: x = 0; y = b; z = a; break;
                    default: x = 15; y = b; z = a; break;
                }
                int index = index(x, y, z);
                if (!opaque[index] && !visited[index]) {
                    visited[index] = true;
                    queue[write++] = index;
                }
            }
        }

        while (read < write) {
            int index = queue[read++];
            int x = index & 15;
            int z = (index >>> 4) & 15;
            int y = (index >>> 8) & 15;
            if (y == 0) masks[source.index()] |= Direction.DOWN.bit();
            if (y == 15) masks[source.index()] |= Direction.UP.bit();
            if (z == 0) masks[source.index()] |= Direction.NORTH.bit();
            if (z == 15) masks[source.index()] |= Direction.SOUTH.bit();
            if (x == 0) masks[source.index()] |= Direction.WEST.bit();
            if (x == 15) masks[source.index()] |= Direction.EAST.bit();

            if (x > 0) write = visit(index - 1, opaque, write);
            if (x < 15) write = visit(index + 1, opaque, write);
            if (z > 0) write = visit(index - 16, opaque, write);
            if (z < 15) write = visit(index + 16, opaque, write);
            if (y > 0) write = visit(index - 256, opaque, write);
            if (y < 15) write = visit(index + 256, opaque, write);
        }
    }

    private int visit(int index, boolean[] opaque, int write) {
        if (!opaque[index] && !visited[index]) {
            visited[index] = true;
            queue[write++] = index;
        }
        return write;
    }

    private static int index(int x, int y, int z) {
        return (y << 8) | (z << 4) | x;
    }
}
