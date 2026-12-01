package dev.fyredeft.deftfps.optimization.mesh;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Compact render-region membership index. A region contains exactly 4*4*4
 * section slots, so a long is sufficient to represent every occupied slot.
 * Mutated only by the client/render thread.
 */
public final class RenderRegionIndex {
    private final Map<RenderRegionKey, Long> occupied =
            new HashMap<RenderRegionKey, Long>();
    private final Map<SectionKey, RenderRegionKey> membership =
            new HashMap<SectionKey, RenderRegionKey>();

    public void add(SectionKey section) {
        RenderRegionKey region = RenderRegionKey.fromSection(section);
        RenderRegionKey previous = membership.put(section, region);
        if (previous != null) clearSlot(previous, section);
        long bit = bitFor(section);
        Long bits = occupied.get(region);
        occupied.put(region, (bits == null ? 0L : bits.longValue()) | bit);
    }

    public void remove(SectionKey section) {
        RenderRegionKey region = membership.remove(section);
        if (region != null) clearSlot(region, section);
    }

    private void clearSlot(RenderRegionKey region, SectionKey section) {
        Long current = occupied.get(region);
        if (current == null) return;
        long remaining = current.longValue() & ~bitFor(section);
        if (remaining == 0L) occupied.remove(region);
        else occupied.put(region, remaining);
    }

    private static long bitFor(SectionKey section) {
        int localX = Math.floorMod(section.chunkX, RenderRegionKey.CHUNKS_PER_AXIS);
        int localZ = Math.floorMod(section.chunkZ, RenderRegionKey.CHUNKS_PER_AXIS);
        int localY = Math.floorMod(section.sectionY, RenderRegionKey.SECTIONS_HIGH);
        int slot = (localY * RenderRegionKey.CHUNKS_PER_AXIS + localZ)
                * RenderRegionKey.CHUNKS_PER_AXIS + localX;
        return 1L << slot;
    }

    public int regionCount() { return occupied.size(); }
    public int sectionCount() { return membership.size(); }

    /**
     * Returns a detached immutable snapshot. Callers cannot mutate the index,
     * and later index updates do not change a previously returned set.
     */
    public Set<SectionKey> sectionsIn(RenderRegionKey region) {
        Long bitsValue = occupied.get(region);
        if (bitsValue == null) return Collections.emptySet();
        long bits = bitsValue.longValue();
        Set<SectionKey> result = new HashSet<SectionKey>(Long.bitCount(bits));
        for (int slot = 0; slot < 64; slot++) {
            if ((bits & (1L << slot)) == 0L) continue;
            int localX = slot % 4;
            int localZ = (slot / 4) % 4;
            int localY = slot / 16;
            result.add(new SectionKey(
                    region.regionX * 4 + localX,
                    region.regionZ * 4 + localZ,
                    region.regionY * 4 + localY));
        }
        return Collections.unmodifiableSet(result);
    }

    /** Returns a detached immutable snapshot of currently occupied regions. */
    public Set<RenderRegionKey> regions() {
        return Collections.unmodifiableSet(new HashSet<RenderRegionKey>(occupied.keySet()));
    }

    public void clear() {
        occupied.clear();
        membership.clear();
    }
}
