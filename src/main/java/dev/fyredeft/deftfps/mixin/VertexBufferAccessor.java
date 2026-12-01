package dev.fyredeft.deftfps.mixin;

import net.minecraft.client.gl.VertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VertexBuffer.class)
public interface VertexBufferAccessor {
    @Accessor("vertexBufferId")
    int deftfps$getId();

    @Accessor("vertexCount")
    int deftfps$getVertexCount();

    @Accessor("vertexCount")
    void deftfps$setVertexCount(int vertexCount);
}
