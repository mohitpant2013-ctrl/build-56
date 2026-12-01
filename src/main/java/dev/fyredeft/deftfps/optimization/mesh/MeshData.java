package dev.fyredeft.deftfps.optimization.mesh;

/** Immutable, tightly packed CPU mesh arrays ready for render-thread upload. */
public final class MeshData {
    private final float[] positions;
    private final float[] textureCoordinates;
    private final int[] colors;
    private final int[] light;
    private final int[] normals;
    private final int vertexCount;

    MeshData(float[] positions, float[] textureCoordinates, int[] colors, int[] light, int[] normals, int vertexCount) {
        this.positions = positions;
        this.textureCoordinates = textureCoordinates;
        this.colors = colors;
        this.light = light;
        this.normals = normals;
        this.vertexCount = vertexCount;
    }

    public int vertexCount() { return vertexCount; }
    public int[] indicesForQuads() {
        if (vertexCount % 4 != 0) throw new IllegalStateException("Mesh is not quad-aligned");
        int[] indices = new int[(vertexCount / 4) * 6];
        for (int q = 0, p = 0; q < vertexCount; q += 4) {
            indices[p++] = q; indices[p++] = q + 1; indices[p++] = q + 2;
            indices[p++] = q; indices[p++] = q + 2; indices[p++] = q + 3;
        }
        return indices;
    }
    public float[] copyPositions() { return positions.clone(); }
    public float[] copyTextureCoordinates() { return textureCoordinates.clone(); }
    public int[] copyColors() { return colors.clone(); }
    public int[] copyLight() { return light.clone(); }
    public int[] copyNormals() { return normals.clone(); }
}
