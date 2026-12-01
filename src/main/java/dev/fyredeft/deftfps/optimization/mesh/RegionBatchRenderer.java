package dev.fyredeft.deftfps.optimization.mesh;

import dev.fyredeft.deftfps.config.DeftFpsConfig;
import dev.fyredeft.deftfps.mixin.WorldRendererAccessor;
import dev.fyredeft.deftfps.mixin.WorldRendererChunkInfoAccessor;
import dev.fyredeft.deftfps.mixin.VertexBufferAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormatElement;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Cached region-level aggregation of vanilla chunk-layer VBOs.
 *
 * The source vertex payload is copied only when a region's set of visible chunks
 * (or one of their built meshes) changes. Each copied vertex is translated from
 * chunk-local to region-local coordinates, allowing one VertexBuffer.draw call
 * per visible region/layer.
 *
 * Safety and overhead rules (v2):
 *  - Anything unexpected returns false, so vanilla draws the layer instead. After
 *    repeated failures batching switches itself off for the session.
 *  - Batching is skipped entirely below a configurable render distance, where
 *    there is nothing to save and the bookkeeping only costs frame time.
 *  - GPU read-back is limited to MAX_REBUILD_BYTES_PER_PASS per layer pass. If a
 *    pass cannot finish all rebuilds, vanilla draws that pass and the cache keeps
 *    filling on the following frames, so there are no single-frame stalls.
 *  - The fingerprint ignores visible-chunk ORDER (only membership and mesh
 *    versions matter), so a camera turn that reorders chunks does not rebuild.
 *  - Direct buffers are reused instead of allocated per rebuild.
 *  - Regions are drawn nearest-first to keep early depth rejection effective.
 *
 * Translucent and modded render layers deliberately stay on the vanilla path:
 * their sorting/custom state cannot safely be collapsed into a spatial batch.
 */
public final class RegionBatchRenderer {
    private static final int REGION_BLOCKS = 64;
    private static final long MAX_REGION_BYTES = 16L * 1024L * 1024L;
    private static final long MAX_CACHE_BYTES = 64L * 1024L * 1024L;
    private static final int MAX_CACHE_ENTRIES = 512;
    private static final long PRUNE_INTERVAL = 180L;
    /** Source bytes read back from the GPU per layer pass before deferring to vanilla. */
    private static final long MAX_REBUILD_BYTES_PER_PASS = 4L * 1024L * 1024L;
    private static final int MAX_CONSECUTIVE_FAILURES = 3;
    private static final int MAX_TOTAL_FAILURES = 20;
    private static final int KEEP_SCRATCH_BYTES = 8 * 1024 * 1024;
    private static final int BUFFER_ROUNDING = 256 * 1024;
    private static final long STATS_WINDOW = 600L;

    private final LinkedHashMap<BatchKey, Batch> batches =
            new LinkedHashMap<BatchKey, Batch>(32, 0.75F, true);
    private long cachedBytes;
    private long renderPasses;

    // Reusable native buffers (render thread only).
    private ByteBuffer scratchBuffer;
    private ByteBuffer mergedBuffer;

    // Failure circuit breaker.
    private int consecutiveFailures;
    private int totalFailures;
    private boolean disabled;
    private String lastFailure = "";

    // Diagnostics for the HUD.
    private long windowBatched;
    private long windowVanilla;
    private long lastRebuildBytes;
    private boolean belowMinimumDistance;
    private int lastViewDistance;

    /**
     * Returns true only when the requested layer was fully handled by this
     * renderer. False means the caller must run vanilla's original method.
     */
    public boolean render(WorldRenderer renderer, RenderLayer layer, MatrixStack matrices,
            double cameraX, double cameraY, double cameraZ) {
        if (disabled || !isSupportedLayer(layer)) return false;

        if (isBelowMinimumViewDistance()) {
            belowMinimumDistance = true;
            if (!batches.isEmpty()) clear();
            return false;
        }
        belowMinimumDistance = false;

        boolean handled;
        try {
            handled = renderBatched(renderer, layer, matrices, cameraX, cameraY, cameraZ);
        } catch (RuntimeException | LinkageError | OutOfMemoryError failure) {
            recordFailure(failure);
            countPass(false);
            return false;
        }
        consecutiveFailures = 0;
        countPass(handled);
        return handled;
    }

    private boolean isBelowMinimumViewDistance() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null) return false;
        lastViewDistance = client.options.viewDistance;
        return lastViewDistance < DeftFpsConfig.batchMinViewDistance();
    }

    private void countPass(boolean batched) {
        if (batched) windowBatched++; else windowVanilla++;
        if (windowBatched + windowVanilla >= STATS_WINDOW) {
            windowBatched /= 2L;
            windowVanilla /= 2L;
        }
    }

    private boolean renderBatched(WorldRenderer renderer, RenderLayer layer, MatrixStack matrices,
            double cameraX, double cameraY, double cameraZ) {
        VertexFormat format = layer.getVertexFormat();
        if (!hasStandardBlockPosition(format)) return false;
        int stride = format.getVertexSize();

        List<VisibleChunk> visible = collectVisibleChunks(renderer, layer);
        if (visible == null) return false; // some visible chunk is not ready: leave the layer to vanilla

        Map<RegionKey, List<VisibleChunk>> regions =
                new HashMap<RegionKey, List<VisibleChunk>>();
        for (VisibleChunk chunk : visible) {
            List<VisibleChunk> list = regions.get(chunk.region);
            if (list == null) {
                list = new ArrayList<VisibleChunk>();
                regions.put(chunk.region, list);
            }
            list.add(chunk);
        }

        // Split regions into "cache is current" and "needs a rebuild".
        Map<RegionKey, Batch> ready = new HashMap<RegionKey, Batch>();
        List<Pending> pending = new ArrayList<Pending>();
        for (Map.Entry<RegionKey, List<VisibleChunk>> entry : regions.entrySet()) {
            RegionKey region = entry.getKey();
            BatchKey key = new BatchKey(region, layer);
            long fingerprint = fingerprint(entry.getValue());
            Batch batch = batches.get(key);
            if (batch != null && batch.fingerprint == fingerprint) {
                batch.lastSeen = renderPasses;
                ready.put(region, batch);
            } else {
                pending.add(new Pending(region, entry.getValue(), fingerprint, key, batch,
                        distanceSquared(region, cameraX, cameraY, cameraZ)));
            }
        }

        boolean complete = true;
        long rebuilt = 0L;
        if (!pending.isEmpty()) {
            // Nearest regions first, so the part of the world you look at fills in first.
            Collections.sort(pending, new Comparator<Pending>() {
                @Override public int compare(Pending a, Pending b) {
                    return Double.compare(a.distance, b.distance);
                }
            });
            drainGlErrors();
            try {
                for (Pending item : pending) {
                    long estimate = estimateBatchBytes(stride, item.chunks);
                    if (estimate < 0L) {
                        complete = false; // region too large to batch safely: vanilla draws it
                        break;
                    }
                    if (rebuilt > 0L && rebuilt + estimate > MAX_REBUILD_BYTES_PER_PASS) {
                        complete = false; // budget spent: finish on a later frame
                        break;
                    }
                    Batch replacement = buildBatch(format, item.region, item.chunks,
                            item.fingerprint, estimate);
                    if (item.old != null) removeBatch(item.key, item.old);
                    batches.put(item.key, replacement);
                    cachedBytes += replacement.byteSize;
                    replacement.lastSeen = renderPasses;
                    ready.put(item.region, replacement);
                    rebuilt += estimate;
                }
            } finally {
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            }
            checkGlError();
            trimScratchBuffers();
        }
        lastRebuildBytes = rebuilt;

        renderPasses++;
        enforceCacheBudget(ready.keySet(), layer);
        if (renderPasses % PRUNE_INTERVAL == 0L) pruneOldEntries();

        if (!complete) return false;

        List<DrawItem> drawList = new ArrayList<DrawItem>(ready.size());
        for (Map.Entry<RegionKey, Batch> entry : ready.entrySet()) {
            Batch batch = entry.getValue();
            if (batch.buffer == null || batch.vertexCount == 0) continue;
            drawList.add(new DrawItem(entry.getKey(), batch,
                    distanceSquared(entry.getKey(), cameraX, cameraY, cameraZ)));
        }
        Collections.sort(drawList, new Comparator<DrawItem>() {
            @Override public int compare(DrawItem a, DrawItem b) {
                return Double.compare(a.distance, b.distance);
            }
        });

        layer.startDrawing();
        try {
            for (DrawItem item : drawList) {
                RegionKey region = item.region;
                matrices.push();
                try {
                    matrices.translate(
                            (double) region.x * REGION_BLOCKS - cameraX,
                            (double) region.y * REGION_BLOCKS - cameraY,
                            (double) region.z * REGION_BLOCKS - cameraZ
                    );
                    item.batch.buffer.draw(matrices.peek().getModel(), layer.getDrawMode());
                } finally {
                    matrices.pop();
                }
            }
        } finally {
            VertexBuffer.unbind();
            layer.endDrawing();
        }
        return true;
    }

    private static double distanceSquared(RegionKey region, double cx, double cy, double cz) {
        double dx = (double) region.x * REGION_BLOCKS + REGION_BLOCKS / 2.0D - cx;
        double dy = (double) region.y * REGION_BLOCKS + REGION_BLOCKS / 2.0D - cy;
        double dz = (double) region.z * REGION_BLOCKS + REGION_BLOCKS / 2.0D - cz;
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean isSupportedLayer(RenderLayer layer) {
        return layer == RenderLayer.getSolid()
                || layer == RenderLayer.getCutout()
                || layer == RenderLayer.getCutoutMipped();
    }

    private static boolean hasStandardBlockPosition(VertexFormat format) {
        if (format == null || format.getVertexSize() < 12 || format.getElements().isEmpty()) return false;
        VertexFormatElement position = format.getElements().get(0);
        return position.getType() == VertexFormatElement.Type.POSITION
                && position.getDataType() == VertexFormatElement.Format.FLOAT
                && position.getByteLength() == 12;
    }

    /** Returns null when any visible chunk is not ready, so vanilla must draw the layer. */
    private static List<VisibleChunk> collectVisibleChunks(WorldRenderer renderer, RenderLayer layer) {
        List<VisibleChunk> result = new ArrayList<VisibleChunk>();
        Set<ChunkBuilder.BuiltChunk> seen = new HashSet<ChunkBuilder.BuiltChunk>();
        for (Object info : ((WorldRendererAccessor) renderer).deftfps$getVisibleChunks()) {
            ChunkBuilder.BuiltChunk chunk =
                    ((WorldRendererChunkInfoAccessor) info).deftfps$getChunk();
            if (chunk == null || !seen.add(chunk)) continue;

            VertexBuffer source = chunk.getBuffer(layer);
            // Never swallow a visible vanilla chunk when its layer VBO is not ready.
            if (source == null) return null;
            VertexBufferAccessor accessor = (VertexBufferAccessor) source;
            if (accessor.deftfps$getId() == 0) return null;
            int vertexCount = accessor.deftfps$getVertexCount();
            if (vertexCount < 0) return null;
            BlockPos origin = chunk.getOrigin();
            RegionKey region = RegionKey.fromBlock(origin.getX(), origin.getY(), origin.getZ());
            result.add(new VisibleChunk(chunk, source, vertexCount, origin.getX(), origin.getY(),
                    origin.getZ(), region));
        }
        return result;
    }

    /**
     * Order-independent hash of the region's visible chunks and their mesh versions.
     * Vanilla reorders its visible list as the camera moves; that must not look like a change.
     */
    private static long fingerprint(List<VisibleChunk> chunks) {
        long sum = 0L;
        long xor = 0L;
        for (VisibleChunk chunk : chunks) {
            long hash = 0xcbf29ce484222325L;
            hash = (hash ^ System.identityHashCode(chunk.chunk)) * 0x100000001b3L;
            hash = (hash ^ System.identityHashCode(chunk.chunk.getData())) * 0x100000001b3L;
            hash = (hash ^ (chunk.source == null ? 0 : ((VertexBufferAccessor) chunk.source).deftfps$getId())) * 0x100000001b3L;
            hash = (hash ^ chunk.vertexCount) * 0x100000001b3L;
            hash = (hash ^ chunk.originX) * 0x100000001b3L;
            hash = (hash ^ chunk.originY) * 0x100000001b3L;
            hash = (hash ^ chunk.originZ) * 0x100000001b3L;
            hash ^= (hash >>> 29);
            hash *= 0xbf58476d1ce4e5b9L;
            hash ^= (hash >>> 32);
            sum += hash;
            xor ^= hash;
        }
        return sum * 31L + xor + chunks.size();
    }

    /** Bytes that would be read back and merged, or -1 when the region is too large to batch. */
    private static long estimateBatchBytes(int stride, List<VisibleChunk> chunks) {
        long total = 0L;
        for (VisibleChunk chunk : chunks) {
            if (chunk.vertexCount <= 0) continue;
            total += (long) chunk.vertexCount * (long) stride;
            if (total > MAX_REGION_BYTES || total > Integer.MAX_VALUE) return -1L;
        }
        return total;
    }

    private Batch buildBatch(VertexFormat format, RegionKey region,
            List<VisibleChunk> chunks, long fingerprint, long totalBytesLong) {
        int stride = format.getVertexSize();
        int totalVertices = 0;
        int largestChunkBytes = 0;
        for (VisibleChunk chunk : chunks) {
            if (chunk.vertexCount <= 0) continue;
            totalVertices += chunk.vertexCount;
            largestChunkBytes = Math.max(largestChunkBytes, chunk.vertexCount * stride);
        }
        if (totalVertices == 0) return new Batch(fingerprint, null, 0, 0L);

        int totalBytes = (int) totalBytesLong;
        ByteBuffer merged = mergedBuffer = allocate(mergedBuffer, totalBytes);
        ByteBuffer chunkData = scratchBuffer = allocate(scratchBuffer, largestChunkBytes);
        int regionX = region.x * REGION_BLOCKS;
        int regionY = region.y * REGION_BLOCKS;
        int regionZ = region.z * REGION_BLOCKS;

        for (VisibleChunk chunk : chunks) {
            if (chunk.vertexCount <= 0 || chunk.source == null) continue;
            int sourceBytes = chunk.vertexCount * stride;
            ((Buffer) chunkData).clear();
            ((Buffer) chunkData).limit(sourceBytes);
            int sourceId = ((VertexBufferAccessor) chunk.source).deftfps$getId();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, sourceId);
            GL15.glGetBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, chunkData);
            ((Buffer) chunkData).position(0);

            int dx = chunk.originX - regionX;
            int dy = chunk.originY - regionY;
            int dz = chunk.originZ - regionZ;
            for (int vertex = 0; vertex < chunk.vertexCount; vertex++) {
                int offset = vertex * stride;
                chunkData.putFloat(offset, chunkData.getFloat(offset) + (float) dx);
                chunkData.putFloat(offset + 4, chunkData.getFloat(offset + 4) + (float) dy);
                chunkData.putFloat(offset + 8, chunkData.getFloat(offset + 8) + (float) dz);
            }
            merged.put(chunkData);
        }

        ((Buffer) merged).flip();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        VertexBuffer batchBuffer = new VertexBuffer(format);
        boolean uploaded = false;
        try {
            int targetId = ((VertexBufferAccessor) batchBuffer).deftfps$getId();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, targetId);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, merged, GL15.GL_STATIC_DRAW);
            ((VertexBufferAccessor) batchBuffer).deftfps$setVertexCount(totalVertices);
            uploaded = true;
            return new Batch(fingerprint, batchBuffer, totalVertices, totalBytesLong);
        } finally {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            if (!uploaded) batchBuffer.close();
        }
    }

    /** Reuses an existing direct buffer when it is large enough; limit is set to {@code bytes}. */
    private static ByteBuffer allocate(ByteBuffer existing, int bytes) {
        if (existing != null && existing.capacity() >= bytes) {
            ((Buffer) existing).clear();
            ((Buffer) existing).limit(bytes);
            return existing;
        }
        int capacity = Math.max(bytes, BUFFER_ROUNDING);
        capacity = (int) Math.min((long) Integer.MAX_VALUE,
                ((long) capacity + BUFFER_ROUNDING - 1L) / BUFFER_ROUNDING * BUFFER_ROUNDING);
        ByteBuffer fresh = BufferUtils.createByteBuffer(capacity).order(ByteOrder.nativeOrder());
        ((Buffer) fresh).limit(bytes);
        return fresh;
    }

    /** Large one-off buffers are released instead of being pinned for the whole session. */
    private void trimScratchBuffers() {
        if (scratchBuffer != null && scratchBuffer.capacity() > KEEP_SCRATCH_BYTES) scratchBuffer = null;
        if (mergedBuffer != null && mergedBuffer.capacity() > KEEP_SCRATCH_BYTES) mergedBuffer = null;
    }

    private static void drainGlErrors() {
        for (int i = 0; i < 8 && GL11.glGetError() != GL11.GL_NO_ERROR; i++) {
            // Clear errors raised by other code so they are not blamed on this renderer.
        }
    }

    private static void checkGlError() {
        int error = GL11.glGetError();
        if (error != GL11.GL_NO_ERROR) {
            throw new IllegalStateException("OpenGL error 0x" + Integer.toHexString(error)
                    + " while rebuilding region batches");
        }
    }

    private void recordFailure(Throwable failure) {
        consecutiveFailures++;
        totalFailures++;
        lastFailure = failure.getClass().getSimpleName()
                + (failure.getMessage() == null ? "" : ": " + failure.getMessage());
        scratchBuffer = null;
        mergedBuffer = null;
        try {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            VertexBuffer.unbind();
        } catch (RuntimeException ignored) {
            // Best effort: state restore must never throw out of the render hook.
        }
        if (totalFailures == 1) {
            System.err.println("[DEFTFPS] Region batching failed (" + lastFailure
                    + "); vanilla rendering is used for this pass.");
        }
        if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES || totalFailures >= MAX_TOTAL_FAILURES) {
            disabled = true;
            System.err.println("[DEFTFPS] Region batching disabled for this session after repeated failures. Last: "
                    + lastFailure);
            try {
                clear();
            } catch (RuntimeException | LinkageError ignored) {
                // Vanilla keeps rendering; leaked buffers are reclaimed on exit.
            }
        }
    }

    private void removeBatch(BatchKey key, Batch batch) {
        batches.remove(key);
        cachedBytes -= batch.byteSize;
        if (batch.buffer != null) batch.buffer.close();
    }

    private void enforceCacheBudget(Set<RegionKey> activeRegions, RenderLayer activeLayer) {
        Iterator<Map.Entry<BatchKey, Batch>> iterator = batches.entrySet().iterator();
        while ((cachedBytes > MAX_CACHE_BYTES || batches.size() > MAX_CACHE_ENTRIES) && iterator.hasNext()) {
            Map.Entry<BatchKey, Batch> eldest = iterator.next();
            BatchKey key = eldest.getKey();
            if (key.layer == activeLayer && activeRegions.contains(key.region)) continue;
            Batch batch = eldest.getValue();
            iterator.remove();
            cachedBytes -= batch.byteSize;
            if (batch.buffer != null) batch.buffer.close();
        }
    }

    private void pruneOldEntries() {
        Iterator<Map.Entry<BatchKey, Batch>> iterator = batches.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BatchKey, Batch> entry = iterator.next();
            if (renderPasses - entry.getValue().lastSeen <= PRUNE_INTERVAL * 2L) continue;
            Batch batch = entry.getValue();
            iterator.remove();
            cachedBytes -= batch.byteSize;
            if (batch.buffer != null) batch.buffer.close();
        }
    }

    /** Must be called on the render thread while the GL context is current. */
    public void clear() {
        for (Batch batch : batches.values()) {
            if (batch.buffer != null) batch.buffer.close();
        }
        batches.clear();
        cachedBytes = 0L;
        renderPasses = 0L;
        scratchBuffer = null;
        mergedBuffer = null;
    }

    public int cachedRegionLayerCount() { return batches.size(); }
    public long cachedGpuBytes() { return cachedBytes; }
    public boolean isDisabled() { return disabled; }

    /** One-line state for the on-screen HUD. Safe to call every frame. */
    public String statusLine() {
        if (disabled) {
            return "Batching: DISABLED after errors (" + lastFailure + ")";
        }
        if (belowMinimumDistance) {
            return "Batching: OFF (render distance " + lastViewDistance + " < "
                    + DeftFpsConfig.batchMinViewDistance() + ", vanilla path)";
        }
        long total = windowBatched + windowVanilla;
        long vanillaPercent = total == 0L ? 0L : windowVanilla * 100L / total;
        return String.format(Locale.ROOT,
                "Batching: ON  |  regions %d  |  cache %.1f MB  |  rebuild %.2f MB  |  vanilla passes %d%%",
                batches.size(), cachedBytes / 1048576.0D, lastRebuildBytes / 1048576.0D, vanillaPercent);
    }

    private static final class Pending {
        final RegionKey region;
        final List<VisibleChunk> chunks;
        final long fingerprint;
        final BatchKey key;
        final Batch old;
        final double distance;

        Pending(RegionKey region, List<VisibleChunk> chunks, long fingerprint, BatchKey key,
                Batch old, double distance) {
            this.region = region;
            this.chunks = chunks;
            this.fingerprint = fingerprint;
            this.key = key;
            this.old = old;
            this.distance = distance;
        }
    }

    private static final class DrawItem {
        final RegionKey region;
        final Batch batch;
        final double distance;

        DrawItem(RegionKey region, Batch batch, double distance) {
            this.region = region;
            this.batch = batch;
            this.distance = distance;
        }
    }

    private static final class VisibleChunk {
        final ChunkBuilder.BuiltChunk chunk;
        final VertexBuffer source;
        final int vertexCount;
        final int originX, originY, originZ;
        final RegionKey region;

        VisibleChunk(ChunkBuilder.BuiltChunk chunk, VertexBuffer source, int vertexCount,
                int originX, int originY, int originZ, RegionKey region) {
            this.chunk = chunk;
            this.source = source;
            this.vertexCount = vertexCount;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
            this.region = region;
        }
    }

    private static final class Batch {
        final long fingerprint;
        final VertexBuffer buffer;
        final int vertexCount;
        final long byteSize;
        long lastSeen;

        Batch(long fingerprint, VertexBuffer buffer, int vertexCount, long byteSize) {
            this.fingerprint = fingerprint;
            this.buffer = buffer;
            this.vertexCount = vertexCount;
            this.byteSize = byteSize;
        }
    }

    private static final class BatchKey {
        final RegionKey region;
        final RenderLayer layer;

        BatchKey(RegionKey region, RenderLayer layer) {
            this.region = region;
            this.layer = layer;
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof BatchKey)) return false;
            BatchKey key = (BatchKey) other;
            return region.equals(key.region) && layer == key.layer;
        }

        @Override public int hashCode() {
            return 31 * region.hashCode() + System.identityHashCode(layer);
        }
    }

    private static final class RegionKey {
        final int x, y, z;

        RegionKey(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        static RegionKey fromBlock(int x, int y, int z) {
            return new RegionKey(Math.floorDiv(x, REGION_BLOCKS),
                    Math.floorDiv(y, REGION_BLOCKS), Math.floorDiv(z, REGION_BLOCKS));
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof RegionKey)) return false;
            RegionKey key = (RegionKey) other;
            return x == key.x && y == key.y && z == key.z;
        }

        @Override public int hashCode() {
            int result = x;
            result = 31 * result + y;
            result = 31 * result + z;
            return result;
        }
    }
}
