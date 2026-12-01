package dev.fyredeft.deftfps.mixin;

import it.unimi.dsi.fastutil.objects.ObjectList;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldRenderer.class)
public interface WorldRendererAccessor {
    @Accessor("visibleChunks")
    ObjectList<?> deftfps$getVisibleChunks();
}
