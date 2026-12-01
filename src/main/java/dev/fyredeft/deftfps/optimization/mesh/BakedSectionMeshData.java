package dev.fyredeft.deftfps.optimization.mesh;

/** Immutable indexed section geometry plus per-quad vanilla material metadata. */
public final class BakedSectionMeshData {
    private final float[] positions;
    private final float[] uv;
    private final int[] colors;
    private final int[] light;
    private final int[] normals;
    private final int[] tintIndices;
    private final int[] tintColors;
    private final int[] renderLayers;
    private final int[] faceOrdinals;
    private final int[] shadeFlags;
    private final int[] colorFlags;
    private final int[] indices;
    private final int quadCount;

    BakedSectionMeshData(float[] positions, float[] uv, int[] colors, int[] light,
            int[] normals, int[] tintIndices, int[] tintColors, int[] renderLayers,
            int[] faceOrdinals, int[] shadeFlags, int[] colorFlags, int[] indices,
            int quadCount) {
        this.positions = positions;
        this.uv = uv;
        this.colors = colors;
        this.light = light;
        this.normals = normals;
        this.tintIndices = tintIndices;
        this.tintColors = tintColors;
        this.renderLayers = renderLayers;
        this.faceOrdinals = faceOrdinals;
        this.shadeFlags = shadeFlags;
        this.colorFlags = colorFlags;
        this.indices = indices;
        this.quadCount = quadCount;
    }

    public int vertexCount() { return colors.length; }
    public int quadCount() { return quadCount; }
    public int byteSize() {
        return (positions.length + uv.length + colors.length + light.length + normals.length
                + tintIndices.length + tintColors.length + renderLayers.length + faceOrdinals.length
                + shadeFlags.length + colorFlags.length + indices.length) * 4;
    }
    public float[] copyPositions() { return positions.clone(); }
    public float[] copyUv() { return uv.clone(); }
    public int[] copyColors() { return colors.clone(); }
    public int[] copyLight() { return light.clone(); }
    public int[] copyNormals() { return normals.clone(); }
    public int[] copyTintIndices() { return tintIndices.clone(); }
    /** One ARGB tint per quad; -1 means the quad is not tinted. */
    public int[] copyTintColors() { return tintColors.clone(); }
    public int[] copyRenderLayers() { return renderLayers.clone(); }
    public int[] copyFaceOrdinals() { return faceOrdinals.clone(); }
    public int[] copyShadeFlags() { return shadeFlags.clone(); }
    public int[] copyColorFlags() { return colorFlags.clone(); }
    public int[] copyIndices() { return indices.clone(); }
}
