package dev.fyredeft.deftfps.optimization.mesh;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable baked-model result for one block position.
 * Contains no BlockState, BakedModel, BakedQuad, Sprite, or world references.
 */
public final class BakedModelSnapshot {
    private final List<BakedQuadSnapshot> quads;
    private final boolean ambientOcclusion;
    private final boolean sideLit;
    private final long sourceSeed;
    private final int byteSize;

    BakedModelSnapshot(List<BakedQuadSnapshot> source, boolean ambientOcclusion,
            boolean sideLit, long sourceSeed) {
        List<BakedQuadSnapshot> copy = new ArrayList<BakedQuadSnapshot>(source);
        this.quads = Collections.unmodifiableList(copy);
        this.ambientOcclusion = ambientOcclusion;
        this.sideLit = sideLit;
        this.sourceSeed = sourceSeed;
        int bytes = 24;
        for (BakedQuadSnapshot quad : copy) bytes += quad.byteSize();
        this.byteSize = bytes;
    }

    public List<BakedQuadSnapshot> quads() { return quads; }
    public int quadCount() { return quads.size(); }
    public boolean usesAmbientOcclusion() { return ambientOcclusion; }
    public boolean isSideLit() { return sideLit; }
    public long sourceSeed() { return sourceSeed; }
    public int byteSize() { return byteSize; }
}
