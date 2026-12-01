package dev.fyredeft.deftfps.optimization.mesh;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Immutable 18-cubed opacity snapshot (one-cell halo around a 16-cubed section).
 * Capture is performed on the client thread. Workers only see primitive bytes.
 */
public final class SectionSnapshot {
    private static final int EDGE = 18;
    private final byte[] opaque;
    private final BakedSectionSnapshot bakedModels;
    public final int originX;
    public final int originY;
    public final int originZ;
    public final int generation;

    private SectionSnapshot(byte[] opaque, BakedSectionSnapshot bakedModels, int originX, int originY, int originZ, int generation) {
        this.opaque = opaque;
        this.bakedModels = bakedModels;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.generation = generation;
    }

    public static SectionSnapshot capture(ClientWorld world, WorldChunk chunk,
            ChunkSection section, int generation) {
        byte[] cells = new byte[EDGE * EDGE * EDGE];
        int originX = chunk.getPos().x << 4;
        int originY = section.getYOffset();
        int originZ = chunk.getPos().z << 4;
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int y = -1; y <= 16; y++) {
            for (int z = -1; z <= 16; z++) {
                for (int x = -1; x <= 16; x++) {
                    pos.set(originX + x, originY + y, originZ + z);
                    BlockState state = world.getBlockState(pos);
                    if (state.isOpaqueFullCube(world, pos)) {
                        cells[index(x, y, z)] = 1;
                    }
                }
            }
        }
        BakedSectionSnapshot baked = BakedSectionSnapshot.capture(MinecraftClient.getInstance(), section,
                originX, originZ, generation);
        return new SectionSnapshot(cells, baked, originX, originY, originZ, generation);
    }

    public BakedSectionSnapshot bakedModels() { return bakedModels; }

    public boolean isOpaque(int x, int y, int z) {
        if (x < -1 || x > 16 || y < -1 || y > 16 || z < -1 || z > 16) return false;
        return opaque[index(x, y, z)] != 0;
    }

    private static int index(int x, int y, int z) {
        return ((y + 1) * EDGE + (z + 1)) * EDGE + (x + 1);
    }
}
