package dev.fyredeft.deftfps.optimization.mesh;

/** Stable key for one 16x16x16 world section. */
public final class SectionKey {
    public final int chunkX;
    public final int chunkZ;
    public final int sectionY;

    public SectionKey(int chunkX, int chunkZ, int sectionY) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.sectionY = sectionY;
    }

    @Override public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof SectionKey)) return false;
        SectionKey key = (SectionKey) other;
        return chunkX == key.chunkX && chunkZ == key.chunkZ && sectionY == key.sectionY;
    }

    @Override public int hashCode() {
        int result = chunkX;
        result = 31 * result + chunkZ;
        result = 31 * result + sectionY;
        return result;
    }
}
