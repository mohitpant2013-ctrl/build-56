package dev.fyredeft.deftfps.optimization.mesh;

import dev.fyredeft.deftfps.scheduler.BackgroundWorkScheduler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Main-thread snapshot capture -> bounded worker meshing -> render-thread GPU upload.
 * Workers never access mutable Minecraft world/chunk objects or OpenGL.
 */
public final class ChunkMeshPipeline {
    private static final int MAX_CAPTURE_QUEUE = 2048;
    private static final int MAX_CAPTURE_PER_TICK = 1;
    private static final int MAX_COMPLETIONS_PER_TICK = 8;
    private static final int MAX_GPU_UPLOADS_PER_FRAME = 4;
    private static final int MAX_PENDING_GPU_UPLOADS = 64;
    private static final int MAX_STORED_MESHES = 32;
    private static final int MAX_STORED_MESH_BYTES = 16 * 1024 * 1024;

    private final ArrayDeque<CaptureJob> captures = new ArrayDeque<CaptureJob>();
    private final Set<SectionKey> pendingKeys = new HashSet<SectionKey>();
    private final RenderRegionIndex renderRegions = new RenderRegionIndex();
    private final Map<SectionKey, Integer> generations = new HashMap<SectionKey, Integer>();
    private final ConcurrentLinkedQueue<Completed> completed = new ConcurrentLinkedQueue<Completed>();
    // Only the client/render thread accesses this queue; cap it to prevent stale upload buildup.
    private final ArrayDeque<SectionMeshData> pendingUploads = new ArrayDeque<SectionMeshData>();
    private final Set<SectionKey> pendingGpuDeletes = new HashSet<SectionKey>();
    private final LinkedHashMap<SectionKey, SectionMeshData> meshes =
            new LinkedHashMap<SectionKey, SectionMeshData>(32, 0.75F, true);
    private final LinkedHashMap<SectionKey, GpuSectionMesh> gpuMeshes =
            new LinkedHashMap<SectionKey, GpuSectionMesh>(32, 0.75F, true);
    private final LinkedHashMap<SectionKey, GpuBakedSectionMesh> bakedGpuMeshes =
            new LinkedHashMap<SectionKey, GpuBakedSectionMesh>(32, 0.75F, true);
    private long capturedSections;
    private long meshedSections;
    private long discardedResults;
    private long generatedFaces;
    private long droppedCaptures;
    private long gpuUploads;
    private long gpuUploadBytes;
    private long failedGpuUploads;
    private long droppedPendingUploads;
    private final AtomicLong failedMeshJobs = new AtomicLong();
    private int storedMeshBytes;
    private int storedGpuBytes;
    private int storedBakedGpuBytes;
    private int captureThrottle;

    public void onChunkLoad(ClientWorld world, WorldChunk chunk) {
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i] != null && !sections[i].isEmpty()) enqueue(chunk, i, sections[i].getYOffset());
        }
    }

    public void onChunkUnload(ClientWorld world, WorldChunk chunk) {
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        Iterator<CaptureJob> iterator = captures.iterator();
        while (iterator.hasNext()) {
            CaptureJob job = iterator.next();
            if (job.key.chunkX == chunkX && job.key.chunkZ == chunkZ) {
                iterator.remove();
                pendingKeys.remove(job.key);
            }
        }
        for (ChunkSection section : chunk.getSectionArray()) {
            if (section != null) invalidate(new SectionKey(chunkX, chunkZ, section.getYOffset() >> 4));
        }
    }

    public void onBlockChanged(WorldChunk chunk, BlockPos pos) {
        if (chunk == null || !chunk.getWorld().isClient) return;
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            if (section != null && pos.getY() >= section.getYOffset() && pos.getY() < section.getYOffset() + 16) {
                SectionKey key = new SectionKey(chunk.getPos().x, chunk.getPos().z, section.getYOffset() >> 4);
                invalidate(key);
                enqueue(chunk, i, section.getYOffset());
                return;
            }
        }
    }

    private void invalidate(SectionKey key) {
        generations.put(key, generation(key) + 1);
        renderRegions.remove(key);
        Iterator<CaptureJob> iterator = captures.iterator();
        while (iterator.hasNext()) if (iterator.next().key.equals(key)) iterator.remove();
        pendingKeys.remove(key);
        SectionMeshData old = meshes.remove(key);
        if (old != null) storedMeshBytes -= old.byteSize();
        pendingGpuDeletes.add(key);
    }

    private int generation(SectionKey key) {
        Integer value = generations.get(key);
        return value == null ? 0 : value;
    }

    private void enqueue(WorldChunk chunk, int sectionIndex, int sectionY) {
        SectionKey key = new SectionKey(chunk.getPos().x, chunk.getPos().z, sectionY >> 4);
        if (!pendingKeys.add(key)) return;
        if (captures.size() >= MAX_CAPTURE_QUEUE) {
            pendingKeys.remove(key);
            droppedCaptures++;
            return;
        }
        captures.addLast(new CaptureJob(chunk, sectionIndex, key, generation(key)));
    }

    public void tick(MinecraftClient client, BackgroundWorkScheduler scheduler) {
        publishCompleted();
        if (client.world == null || scheduler == null) return;
        if ((captureThrottle++ & 3) != 0) return;
        // Keep the worker queue short so chunk preparation cannot monopolize a legacy CPU.
        if (scheduler.queuedTaskCount() >= Math.max(1, scheduler.workerCount() * 2)) return;

        for (int i = 0; i < MAX_CAPTURE_PER_TICK; i++) {
            CaptureJob job = captures.pollFirst();
            if (job == null) break;
            pendingKeys.remove(job.key);
            if (generation(job.key) != job.generation || job.chunk.getWorld() != client.world) continue;
            ChunkSection[] sections = job.chunk.getSectionArray();
            if (job.sectionIndex < 0 || job.sectionIndex >= sections.length) continue;
            ChunkSection section = sections[job.sectionIndex];
            if (section == null || section.isEmpty()) {
                SectionMeshData old = meshes.remove(job.key);
                if (old != null) storedMeshBytes -= old.byteSize();
                pendingGpuDeletes.add(job.key);
                continue;
            }
            final SectionSnapshot snapshot = SectionSnapshot.capture(client.world, job.chunk, section, job.generation);
            capturedSections++;
            boolean accepted = scheduler.submit(() -> {
                try {
                    SectionMeshData mesh = new SectionMesher().build(job.key, snapshot);
                    completed.add(new Completed(mesh));
                } catch (RuntimeException failure) {
                    failedMeshJobs.incrementAndGet();
                    throw failure;
                }
            });
            if (!accepted) {
                pendingKeys.add(job.key);
                captures.addFirst(job);
                break;
            }
        }
        publishCompleted();
    }

    private void publishCompleted() {
        for (int i = 0; i < MAX_COMPLETIONS_PER_TICK; i++) {
            Completed result = completed.poll();
            if (result == null) break;
            SectionMeshData mesh = result.mesh;
            if (generation(mesh.key) != mesh.generation) {
                discardedResults++;
                continue;
            }
            SectionMeshData previous = meshes.put(mesh.key, mesh);
            renderRegions.add(mesh.key);
            if (previous != null) storedMeshBytes -= previous.byteSize();
            storedMeshBytes += mesh.byteSize();
            if (pendingUploads.size() >= MAX_PENDING_GPU_UPLOADS) {
                pendingUploads.removeFirst();
                droppedPendingUploads++;
            }
            pendingUploads.addLast(mesh);
            meshedSections++;
            generatedFaces += mesh.faceCount;
            while (meshes.size() > MAX_STORED_MESHES || storedMeshBytes > MAX_STORED_MESH_BYTES) {
                SectionKey eldest = meshes.keySet().iterator().next();
                SectionMeshData removed = meshes.remove(eldest);
                if (removed != null) storedMeshBytes -= removed.byteSize();
                renderRegions.remove(eldest);
                pendingGpuDeletes.add(eldest);
            }
        }
    }

    /** Called from WorldRenderEvents.START while the OpenGL context is current. */
    public void uploadPendingOnRenderThread() {
        Iterator<SectionKey> deletes = pendingGpuDeletes.iterator();
        while (deletes.hasNext()) {
            SectionKey key = deletes.next();
            GpuSectionMesh old = gpuMeshes.remove(key);
            if (old != null) {
                storedGpuBytes -= old.byteSize();
                old.destroy();
            }
            GpuBakedSectionMesh bakedOld = bakedGpuMeshes.remove(key);
            if (bakedOld != null) {
                storedBakedGpuBytes -= bakedOld.byteSize();
                bakedOld.destroy();
            }
            deletes.remove();
        }

        for (int i = 0; i < MAX_GPU_UPLOADS_PER_FRAME; i++) {
            SectionMeshData mesh = pendingUploads.pollFirst();
            if (mesh == null) break;
            if (generation(mesh.key) != mesh.generation || meshes.get(mesh.key) != mesh) continue;
            final GpuSectionMesh uploaded;
            try {
                uploaded = GpuSectionMesh.upload(mesh);
            } catch (RuntimeException failure) {
                failedGpuUploads++;
                System.err.println("[DEFTFPS] Skipped failed proxy VBO upload for " + mesh.key + ": " + failure.getMessage());
                continue;
            }
            GpuSectionMesh previous = gpuMeshes.put(mesh.key, uploaded);
            if (previous != null) {
                storedGpuBytes -= previous.byteSize();
                previous.destroy();
            }
            storedGpuBytes += uploaded.byteSize();
            gpuUploads++;
            gpuUploadBytes += uploaded.byteSize();

            // Upload the full baked vertex payload as separate OpenGL 2.1 buffers.
            // It is not drawn yet; the guarded replacement renderer must be added
            // before these buffers can safely replace vanilla chunk layer draws.
            BakedSectionMeshData baked = mesh.bakedModels();
            if (baked != null && baked.quadCount() > 0) {
                try {
                    GpuBakedSectionMesh bakedUploaded = GpuBakedSectionMesh.upload(baked);
                    if (bakedUploaded != null) {
                        GpuBakedSectionMesh bakedPrevious = bakedGpuMeshes.put(mesh.key, bakedUploaded);
                        if (bakedPrevious != null) {
                            storedBakedGpuBytes -= bakedPrevious.byteSize();
                            bakedPrevious.destroy();
                        }
                        storedBakedGpuBytes += bakedUploaded.byteSize();
                    }
                } catch (RuntimeException failure) {
                    failedGpuUploads++;
                    System.err.println("[DEFTFPS] Skipped baked-geometry VBO upload for " + mesh.key + ": " + failure.getMessage());
                }
            }
            while (bakedGpuMeshes.size() > MAX_STORED_MESHES || storedBakedGpuBytes > MAX_STORED_MESH_BYTES) {
                SectionKey eldest = bakedGpuMeshes.keySet().iterator().next();
                GpuBakedSectionMesh removed = bakedGpuMeshes.remove(eldest);
                if (removed != null) {
                    storedBakedGpuBytes -= removed.byteSize();
                    removed.destroy();
                }
            }
            while (gpuMeshes.size() > MAX_STORED_MESHES || storedGpuBytes > MAX_STORED_MESH_BYTES) {
                SectionKey eldest = gpuMeshes.keySet().iterator().next();
                GpuSectionMesh removed = gpuMeshes.remove(eldest);
                if (removed != null) {
                    storedGpuBytes -= removed.byteSize();
                    removed.destroy();
                }
            }
        }
    }

    /** Called during client shutdown while the context is still available. */
    public void destroyGpuResources() {
        for (GpuSectionMesh mesh : gpuMeshes.values()) mesh.destroy();
        gpuMeshes.clear();
        for (GpuBakedSectionMesh mesh : bakedGpuMeshes.values()) mesh.destroy();
        bakedGpuMeshes.clear();
        storedGpuBytes = 0;
        storedBakedGpuBytes = 0;
        pendingUploads.clear();
        pendingGpuDeletes.clear();
    }

    public int queuedCaptures() { return captures.size(); }
    public int storedMeshCount() { return meshes.size(); }
    public int renderRegionCount() { return renderRegions.regionCount(); }
    public int renderRegionSectionCount() { return renderRegions.sectionCount(); }
    public int storedGpuMeshCount() { return gpuMeshes.size(); }
    public int storedGpuBytes() { return storedGpuBytes; }
    public int storedBakedGpuMeshCount() { return bakedGpuMeshes.size(); }
    public int storedBakedGpuBytes() { return storedBakedGpuBytes; }
    public long gpuUploadCount() { return gpuUploads; }
    public long gpuUploadByteCount() { return gpuUploadBytes; }
    public long failedGpuUploadCount() { return failedGpuUploads; }
    public long droppedPendingUploadCount() { return droppedPendingUploads; }
    public long failedMeshJobCount() { return failedMeshJobs.get(); }
    public int pendingGpuUploadCount() { return pendingUploads.size(); }
    public long capturedSectionCount() { return capturedSections; }
    public long meshedSectionCount() { return meshedSections; }
    public long discardedResultCount() { return discardedResults; }
    public long generatedFaceCount() { return generatedFaces; }
    public long droppedCaptureCount() { return droppedCaptures; }

    public void clear() {
        captures.clear();
        pendingKeys.clear();
        generations.clear();
        completed.clear();
        pendingUploads.clear();
        pendingGpuDeletes.clear();
        meshes.clear();
        renderRegions.clear();
        storedMeshBytes = 0;
        captureThrottle = 0;
    }

    private static final class CaptureJob {
        final WorldChunk chunk;
        final int sectionIndex;
        final SectionKey key;
        final int generation;
        CaptureJob(WorldChunk chunk, int sectionIndex, SectionKey key, int generation) {
            this.chunk = chunk;
            this.sectionIndex = sectionIndex;
            this.key = key;
            this.generation = generation;
        }
    }

    private static final class Completed {
        final SectionMeshData mesh;
        Completed(SectionMeshData mesh) { this.mesh = mesh; }
    }
}
