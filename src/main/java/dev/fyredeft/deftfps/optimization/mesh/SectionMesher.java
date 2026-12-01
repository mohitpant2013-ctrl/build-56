package dev.fyredeft.deftfps.optimization.mesh;

import java.util.Arrays;

/**
 * Greedy CPU mesher for opaque full cubes.
 *
 * Each 16x16 face plane is reduced to a binary visibility mask. Adjacent
 * coplanar faces are merged into rectangles before vertex/index generation.
 * This keeps worker code independent from Minecraft objects and OpenGL.
 */
public final class SectionMesher {
    private static final int EDGE = 16;

    public SectionMeshData build(SectionKey key, SectionSnapshot snapshot) {
        FloatBuilder vertices = new FloatBuilder(4096);
        IntBuilder indices = new IntBuilder(4096);
        boolean[] mask = new boolean[EDGE * EDGE];
        int faces = 0;

        // X-normal planes: mask U=Z, V=Y.
        for (int side = 0; side < 2; side++) {
            for (int slice = 0; slice < EDGE; slice++) {
                for (int v = 0; v < EDGE; v++) {
                    for (int u = 0; u < EDGE; u++) {
                        int x = slice, y = v, z = u;
                        mask[v * EDGE + u] = snapshot.isOpaque(x, y, z)
                                && !snapshot.isOpaque(x + (side == 0 ? -1 : 1), y, z);
                    }
                }
                faces += emitGreedyPlane(vertices, indices, mask, side, slice);
            }
        }

        // Y-normal planes: mask U=X, V=Z.
        for (int side = 2; side < 4; side++) {
            for (int slice = 0; slice < EDGE; slice++) {
                for (int v = 0; v < EDGE; v++) {
                    for (int u = 0; u < EDGE; u++) {
                        int x = u, y = slice, z = v;
                        mask[v * EDGE + u] = snapshot.isOpaque(x, y, z)
                                && !snapshot.isOpaque(x, y + (side == 2 ? -1 : 1), z);
                    }
                }
                faces += emitGreedyPlane(vertices, indices, mask, side, slice);
            }
        }

        // Z-normal planes: mask U=X, V=Y.
        for (int side = 4; side < 6; side++) {
            for (int slice = 0; slice < EDGE; slice++) {
                for (int v = 0; v < EDGE; v++) {
                    for (int u = 0; u < EDGE; u++) {
                        int x = u, y = v, z = slice;
                        mask[v * EDGE + u] = snapshot.isOpaque(x, y, z)
                                && !snapshot.isOpaque(x, y, z + (side == 4 ? -1 : 1));
                    }
                }
                faces += emitGreedyPlane(vertices, indices, mask, side, slice);
            }
        }

         BakedSectionMeshData bakedGeometry = new BakedSectionMesher().build(snapshot.bakedModels());
        return new SectionMeshData(key, snapshot.generation, vertices.toArray(), indices.toArray(), faces, bakedGeometry);
    }

    /** Greedily merges each maximal same-plane rectangle; mask is consumed. */
    private static int emitGreedyPlane(FloatBuilder vertices, IntBuilder indices,
            boolean[] mask, int side, int slice) {
        int rectangles = 0;
        for (int v = 0; v < EDGE; v++) {
            for (int u = 0; u < EDGE; ) {
                int index = v * EDGE + u;
                if (!mask[index]) {
                    u++;
                    continue;
                }

                int width = 1;
                while (u + width < EDGE && mask[index + width]) width++;

                int height = 1;
                boolean extend = true;
                while (v + height < EDGE && extend) {
                    int row = (v + height) * EDGE + u;
                    for (int offset = 0; offset < width; offset++) {
                        if (!mask[row + offset]) {
                            extend = false;
                            break;
                        }
                    }
                    if (extend) height++;
                }

                emitRectangle(vertices, indices, side, slice, u, v, width, height);
                for (int row = 0; row < height; row++) {
                    int start = (v + row) * EDGE + u;
                    Arrays.fill(mask, start, start + width, false);
                }
                rectangles++;
                u += width;
            }
        }
        return rectangles;
    }

    private static void emitRectangle(FloatBuilder v, IntBuilder i, int side, int slice,
            int u, int row, int width, int height) {
        int x, y, z;
        switch (side) {
            case 0: // West
                x = slice; y = row; z = u;
                quad(v, x,y,z, x,y,z+width, x,y+height,z+width, x,y+height,z);
                break;
            case 1: // East
                x = slice + 1; y = row; z = u;
                quad(v, x,y,z+width, x,y,z, x,y+height,z, x,y+height,z+width);
                break;
            case 2: // Down
                x = u; y = slice; z = row;
                quad(v, x,y,z+height, x,y,z, x+width,y,z, x+width,y,z+height);
                break;
            case 3: // Up
                x = u; y = slice + 1; z = row;
                quad(v, x,y,z, x,y,z+height, x+width,y,z+height, x+width,y,z);
                break;
            case 4: // North
                x = u; y = row; z = slice;
                quad(v, x+width,y,z, x,y,z, x,y+height,z, x+width,y+height,z);
                break;
            default: // South
                x = u; y = row; z = slice + 1;
                quad(v, x,y,z, x+width,y,z, x+width,y+height,z, x,y+height,z);
                break;
        }
        int first = v.size() / 3;
        // The four vertices were appended by quad; indices preserve vanilla-facing winding.
        i.add(first); i.add(first + 1); i.add(first + 2);
        i.add(first); i.add(first + 2); i.add(first + 3);
    }

    private static void quad(FloatBuilder v, float... p) {
        for (float value : p) v.add(value);
    }

    private static final class FloatBuilder {
        private float[] data;
        private int size;
        FloatBuilder(int initial) { data = new float[initial]; }
        int size() { return size; }
        void add(float value) {
            if (size == data.length) data = Arrays.copyOf(data, data.length << 1);
            data[size++] = value;
        }
        float[] toArray() { return Arrays.copyOf(data, size); }
    }

    private static final class IntBuilder {
        private int[] data;
        private int size;
        IntBuilder(int initial) { data = new int[initial]; }
        void add(int value) {
            if (size == data.length) data = Arrays.copyOf(data, data.length << 1);
            data[size++] = value;
        }
        int[] toArray() { return Arrays.copyOf(data, size); }
    }
}
