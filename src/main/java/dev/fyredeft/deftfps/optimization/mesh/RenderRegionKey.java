package dev.fyredeft.deftfps.optimization.mesh;

/** Spatial key for a 4x4-chunk by 4-section render region. */
public final class RenderRegionKey {
    public static final int CHUNKS_PER_AXIS = 4;
    public static final int SECTIONS_HIGH = 4;

    public final int regionX;
    public final int regionY;
    public final int regionZ;

    public RenderRegionKey(int regionX, int regionY, int regionZ) {
        this.regionX = regionX;
        this.regionY = regionY;
        this.regionZ = regionZ;
    }

    public static RenderRegionKey fromSection(SectionKey section) {
        return new RenderRegionKey(
                Math.floorDiv(section.chunkX, CHUNKS_PER_AXIS),
                Math.floorDiv(section.sectionY, SECTIONS_HIGH),
                Math.floorDiv(section.chunkZ, CHUNKS_PER_AXIS));
    }

    @Override public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof RenderRegionKey)) return false;
        RenderRegionKey key = (RenderRegionKey) other;
        return regionX == key.regionX && regionY == key.regionY && regionZ == key.regionZ;
    }

    @Override public int hashCode() {
        int result = regionX;
        result = 31 * result + regionY;
        result = 31 * result + regionZ;
        return result;
    }
}
