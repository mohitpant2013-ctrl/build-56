package dev.fyredeft.deftfps.optimization.culling;

import dev.fyredeft.deftfps.optimization.geometry.Aabb;

/**
 * Six-plane clip-space frustum test. Matrix input is OpenGL column-major
 * projection * view. The positive-vertex test rejects boxes without allocating.
 */
public final class FrustumCuller {
    private final float[][] planes = new float[6][4];
    private boolean initialized;

    public void update(float[] matrix) {
        if (matrix == null || matrix.length < 16) {
            throw new IllegalArgumentException("A 4x4 matrix is required");
        }
        // Rows of a column-major matrix.
        setPlane(0, matrix[3] + matrix[0], matrix[7] + matrix[4], matrix[11] + matrix[8], matrix[15] + matrix[12]);
        setPlane(1, matrix[3] - matrix[0], matrix[7] - matrix[4], matrix[11] - matrix[8], matrix[15] - matrix[12]);
        setPlane(2, matrix[3] + matrix[1], matrix[7] + matrix[5], matrix[11] + matrix[9], matrix[15] + matrix[13]);
        setPlane(3, matrix[3] - matrix[1], matrix[7] - matrix[5], matrix[11] - matrix[9], matrix[15] - matrix[13]);
        setPlane(4, matrix[3] + matrix[2], matrix[7] + matrix[6], matrix[11] + matrix[10], matrix[15] + matrix[14]);
        setPlane(5, matrix[3] - matrix[2], matrix[7] - matrix[6], matrix[11] - matrix[10], matrix[15] - matrix[14]);
        initialized = true;
    }

    private void setPlane(int index, float a, float b, float c, float d) {
        float length = (float) Math.sqrt(a * a + b * b + c * c);
        if (length == 0.0F) {
            planes[index][0] = planes[index][1] = planes[index][2] = planes[index][3] = 0.0F;
            return;
        }
        float inverse = 1.0F / length;
        planes[index][0] = a * inverse;
        planes[index][1] = b * inverse;
        planes[index][2] = c * inverse;
        planes[index][3] = d * inverse;
    }

    public boolean isVisible(Aabb box) {
        if (!initialized) return true;
        for (int i = 0; i < 6; i++) {
            float[] p = planes[i];
            float x = p[0] >= 0.0F ? box.maxX : box.minX;
            float y = p[1] >= 0.0F ? box.maxY : box.minY;
            float z = p[2] >= 0.0F ? box.maxZ : box.minZ;
            if (p[0] * x + p[1] * y + p[2] * z + p[3] < 0.0F) return false;
        }
        return true;
    }
}
