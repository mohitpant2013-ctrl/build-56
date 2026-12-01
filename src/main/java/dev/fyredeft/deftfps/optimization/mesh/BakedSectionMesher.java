package dev.fyredeft.deftfps.optimization.mesh;

import java.util.List;

/** Decodes immutable baked-model snapshots into section-local indexed geometry. */
public final class BakedSectionMesher {
    public BakedSectionMeshData build(BakedSectionSnapshot snapshot) {
        FloatArray positions = new FloatArray();
        FloatArray uv = new FloatArray();
        IntArray colors = new IntArray();
        IntArray light = new IntArray();
        IntArray normals = new IntArray();
        IntArray tintIndices = new IntArray();
        IntArray tintColors = new IntArray();
        IntArray renderLayers = new IntArray();
        IntArray faceOrdinals = new IntArray();
        IntArray shadeFlags = new IntArray();
        IntArray colorFlags = new IntArray();
        IntArray indices = new IntArray();
        int quads = 0;

        for (BakedSectionSnapshot.BlockEntry block : snapshot.blocks()) {
            List<BakedQuadSnapshot> blockQuads = block.model().quads();
            for (BakedQuadSnapshot quad : blockQuads) {
                int[] words = quad.copyVertexData();
                if (words.length != 32) continue;
                int first = colors.size();
                for (int vertex = 0; vertex < 4; vertex++) {
                    int offset = vertex * 8;
                    positions.add(Float.intBitsToFloat(words[offset]) + block.x);
                    positions.add(Float.intBitsToFloat(words[offset + 1]) + block.y);
                    positions.add(Float.intBitsToFloat(words[offset + 2]) + block.z);
                    colors.add(words[offset + 3]);
                    uv.add(Float.intBitsToFloat(words[offset + 4]));
                    uv.add(Float.intBitsToFloat(words[offset + 5]));
                    light.add(words[offset + 6]);
                    normals.add(words[offset + 7]);
                }
                tintIndices.add(quad.tintIndex());
                tintColors.add(quad.tintColor());
                renderLayers.add(block.renderLayer);
                faceOrdinals.add(quad.faceOrdinal());
                shadeFlags.add(quad.hasShade() ? 1 : 0);
                colorFlags.add(quad.hasColor() ? 1 : 0);
                indices.add(first); indices.add(first + 1); indices.add(first + 2);
                indices.add(first); indices.add(first + 2); indices.add(first + 3);
                quads++;
            }
        }
        return new BakedSectionMeshData(positions.toArray(), uv.toArray(), colors.toArray(),
                light.toArray(), normals.toArray(), tintIndices.toArray(), tintColors.toArray(),
                renderLayers.toArray(), faceOrdinals.toArray(), shadeFlags.toArray(),
                colorFlags.toArray(), indices.toArray(), quads);
    }

    private static final class FloatArray {
        private float[] values = new float[256];
        private int size;
        void add(float value) {
            if (size == values.length) {
                float[] next = new float[values.length << 1];
                System.arraycopy(values, 0, next, 0, size);
                values = next;
            }
            values[size++] = value;
        }
        float[] toArray() {
            float[] result = new float[size];
            System.arraycopy(values, 0, result, 0, size);
            return result;
        }
    }

    private static final class IntArray {
        private int[] values = new int[256];
        private int size;
        int size() { return size; }
        void add(int value) {
            if (size == values.length) {
                int[] next = new int[values.length << 1];
                System.arraycopy(values, 0, next, 0, size);
                values = next;
            }
            values[size++] = value;
        }
        int[] toArray() {
            int[] result = new int[size];
            System.arraycopy(values, 0, result, 0, size);
            return result;
        }
    }
}
