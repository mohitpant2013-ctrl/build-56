package dev.fyredeft.deftfps.optimization.geometry;

/** Immutable axis-aligned bounds. */
public final class Aabb {
    public final float minX, minY, minZ, maxX, maxY, maxZ;

    public Aabb(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IllegalArgumentException("Minimum bounds must not exceed maximum bounds");
        }
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
    }

    public float centerX() { return (minX + maxX) * 0.5F; }
    public float centerY() { return (minY + maxY) * 0.5F; }
    public float centerZ() { return (minZ + maxZ) * 0.5F; }

    public boolean intersects(Aabb other) {
        return maxX >= other.minX && minX <= other.maxX
                && maxY >= other.minY && minY <= other.maxY
                && maxZ >= other.minZ && minZ <= other.maxZ;
    }
}
