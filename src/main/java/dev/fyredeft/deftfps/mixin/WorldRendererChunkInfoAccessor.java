package dev.fyredeft.deftfps.mixin;

import net.minecraft.client.render.chunk.ChunkBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.render.WorldRenderer$ChunkInfo")
public interface WorldRendererChunkInfoAccessor {
    @Accessor("chunk")
    ChunkBuilder.BuiltChunk deftfps$getChunk();
}
