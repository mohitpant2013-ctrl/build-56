package dev.fyredeft.deftfps.optimization.mesh;

import dev.fyredeft.deftfps.optimization.math.FastMath;

/**
 * Reusable primitive-array mesh accumulator. Avoids allocating a vertex object
 * for every emitted corner. Instances are worker-confined, never shared.
 */
public final class MeshBuilder {
    private float[] positions = new float[384];
    private float[] uv = new float[256];
    private int[] colors = new int[128];
    private int[] light = new int[128];
    private int[] normals = new int[128];
    private int vertexCount;

    public void clear() { vertexCount = 0; }

    public void vertex(float x, float y, float z, float u, float v, int rgba, int packedLight, int packedNormal) {
        ensureCapacity(vertexCount + 1);
        int p = vertexCount * 3;
        positions[p] = x; positions[p + 1] = y; positions[p + 2] = z;
        int t = vertexCount * 2;
        uv[t] = u; uv[t + 1] = v;
        colors[vertexCount] = rgba;
        light[vertexCount] = packedLight;
        normals[vertexCount] = packedNormal;
        vertexCount++;
    }

    private void ensureCapacity(int requiredVertices) {
        if (requiredVertices <= colors.length) return;
        int capacity = FastMath.nextPowerOfTwo(requiredVertices);
        float[] newPositions = new float[capacity * 3];
        float[] newUv = new float[capacity * 2];
        int[] newColors = new int[capacity];
        int[] newLight = new int[capacity];
        int[] newNormals = new int[capacity];
        System.arraycopy(positions, 0, newPositions, 0, vertexCount * 3);
        System.arraycopy(uv, 0, newUv, 0, vertexCount * 2);
        System.arraycopy(colors, 0, newColors, 0, vertexCount);
        System.arraycopy(light, 0, newLight, 0, vertexCount);
        System.arraycopy(normals, 0, newNormals, 0, vertexCount);
        positions = newPositions; uv = newUv; colors = newColors; light = newLight; normals = newNormals;
    }

    public int vertexCount() { return vertexCount; }

    public MeshData build() {
        float[] p = new float[vertexCount * 3];
        float[] t = new float[vertexCount * 2];
        int[] c = new int[vertexCount], l = new int[vertexCount], n = new int[vertexCount];
        System.arraycopy(positions, 0, p, 0, p.length);
        System.arraycopy(uv, 0, t, 0, t.length);
        System.arraycopy(colors, 0, c, 0, c.length);
        System.arraycopy(light, 0, l, 0, l.length);
        System.arraycopy(normals, 0, n, 0, n.length);
        return new MeshData(p, t, c, l, n, vertexCount);
    }
}
