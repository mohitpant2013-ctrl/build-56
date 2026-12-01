package dev.fyredeft.deftfps.optimization.mesh;

import net.minecraft.util.math.Direction;

/** Immutable copy of one vanilla baked quad and its block tint result. */
public final class BakedQuadSnapshot {
    private final int[] vertexData;
    private final int tintIndex;
    private final int tintColor;
    private final int face;
    private final boolean shade;
    private final boolean hasColor;

    BakedQuadSnapshot(int[] vertexData, int tintIndex, int tintColor, Direction face,
            boolean shade, boolean hasColor) {
        if (vertexData == null || vertexData.length == 0 || (vertexData.length & 3) != 0) {
            throw new IllegalArgumentException("Baked quad vertex data must contain complete vertex records");
        }
        this.vertexData = vertexData.clone();
        this.tintIndex = tintIndex;
        this.tintColor = tintColor;
        this.face = face == null ? -1 : face.ordinal();
        this.shade = shade;
        this.hasColor = hasColor;
    }

    public int vertexWordCount() { return vertexData.length; }
    public int vertexCount() { return vertexData.length / 8; }
    public int tintIndex() { return tintIndex; }
    /** ARGB biome/block tint, or -1 when the quad has no registered tint. */
    public int tintColor() { return tintColor; }
    public int faceOrdinal() { return face; }
    public boolean hasShade() { return shade; }
    public boolean hasColor() { return hasColor; }
    public int[] copyVertexData() { return vertexData.clone(); }
    public int byteSize() { return vertexData.length * 4 + 12; }
}
