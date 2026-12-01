package dev.fyredeft.deftfps.optimization.mesh;

/**
 * CPU-side section build result. The opaque proxy is retained for diagnostics;
 * bakedModels contains the decoded block-model geometry used by the real renderer path.
 */
public final class SectionMeshData {
    public final SectionKey key;
    public final int generation;
    private final float[] positions;
    private final int[] indices;
    private final BakedSectionMeshData bakedModels;
    public final int faceCount;

    SectionMeshData(SectionKey key, int generation, float[] positions, int[] indices,
            int faceCount, BakedSectionMeshData bakedModels) {
        this.key = key;
        this.generation = generation;
        this.positions = positions;
        this.indices = indices;
        this.faceCount = faceCount;
        this.bakedModels = bakedModels;
    }

    public int vertexCount() { return positions.length / 3; }
    public int indexCount() { return indices.length; }
    public int byteSize() { return positions.length * 4 + indices.length * 4 + bakedModels.byteSize(); }
    public float[] copyPositions() { return positions.clone(); }
    public int[] copyIndices() { return indices.clone(); }
    public BakedSectionMeshData bakedModels() { return bakedModels; }
}
