package dev.fyredeft.deftfps.optimization.mesh;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable, client-thread capture of every model-rendered block in one section.
 * Captures a compact render-layer class alongside primitive model data so worker
 * meshing can partition geometry without retaining Minecraft objects.
 */
public final class BakedSectionSnapshot {
    public static final int LAYER_SOLID = 0;
    public static final int LAYER_CUTOUT = 1;
    public static final int LAYER_CUTOUT_MIPPED = 2;
    public static final int LAYER_TRANSLUCENT = 3;
    public static final int LAYER_OTHER = 4;

    private final List<BlockEntry> blocks;
    private final int byteSize;
    public final int originX;
    public final int originY;
    public final int originZ;
    public final int generation;

    private BakedSectionSnapshot(List<BlockEntry> blocks, int byteSize,
            int originX, int originY, int originZ, int generation) {
        this.blocks = Collections.unmodifiableList(new ArrayList<BlockEntry>(blocks));
        this.byteSize = byteSize;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.generation = generation;
    }

    public static BakedSectionSnapshot capture(MinecraftClient client, ChunkSection section,
            int originX, int originZ, int generation) {
        if (client == null || client.world == null || section == null) {
            throw new IllegalArgumentException("Client world and section are required");
        }
        BlockRenderManager renderer = client.getBlockRenderManager();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        List<BlockEntry> entries = new ArrayList<BlockEntry>();
        int bytes = 32;

        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = section.getBlockState(x, y, z);
                    if (state.isAir() || state.getRenderType() != BlockRenderType.MODEL) continue;

                    pos.set(originX + x, section.getYOffset() + y, originZ + z);
                    BakedModelSnapshot model = BakedModelExtractor.extract(renderer, client.getBlockColors(), client.world, state, pos);
                    if (model.quadCount() == 0) continue;

                    int layer = classifyLayer(RenderLayers.getBlockLayer(state));
                    BlockEntry entry = new BlockEntry(x, y, z, layer, model);
                    entries.add(entry);
                    bytes += entry.byteSize();
                }
            }
        }
        return new BakedSectionSnapshot(entries, bytes, originX,
                section.getYOffset(), originZ, generation);
    }

    private static int classifyLayer(RenderLayer layer) {
        if (layer == RenderLayer.getSolid()) return LAYER_SOLID;
        if (layer == RenderLayer.getCutout()) return LAYER_CUTOUT;
        if (layer == RenderLayer.getCutoutMipped()) return LAYER_CUTOUT_MIPPED;
        if (layer == RenderLayer.getTranslucent()) return LAYER_TRANSLUCENT;
        return LAYER_OTHER;
    }

    public List<BlockEntry> blocks() { return blocks; }
    public int blockCount() { return blocks.size(); }
    public int byteSize() { return byteSize; }

    public static final class BlockEntry {
        public final int x;
        public final int y;
        public final int z;
        public final int renderLayer;
        private final BakedModelSnapshot model;

        private BlockEntry(int x, int y, int z, int renderLayer, BakedModelSnapshot model) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.renderLayer = renderLayer;
            this.model = model;
        }

        public BakedModelSnapshot model() { return model; }
        public int byteSize() { return 16 + model.byteSize(); }
    }
}
