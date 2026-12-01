package dev.fyredeft.deftfps.mixin;

import dev.fyredeft.deftfps.DeFtfpsClient;
import dev.fyredeft.deftfps.optimization.mesh.ChunkMeshPipeline;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Invalidates the affected immutable section snapshot after client block edits. */
@Mixin(WorldChunk.class)
public abstract class WorldChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void deftfps$invalidateSectionSnapshot(BlockPos pos, BlockState state, boolean moved,
            CallbackInfoReturnable<BlockState> cir) {
        if (cir.getReturnValue() != null) {
            ChunkMeshPipeline pipeline = DeFtfpsClient.chunkMeshPipeline();
            if (pipeline != null) pipeline.onBlockChanged((WorldChunk) (Object) this, pos);
        }
    }
}
