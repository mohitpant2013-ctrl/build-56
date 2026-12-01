package dev.fyredeft.deftfps.mixin;

import dev.fyredeft.deftfps.DeFtfpsClient;
import dev.fyredeft.deftfps.optimization.mesh.RegionBatchRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "renderLayer", at = @At("HEAD"), cancellable = true)
    private void deftfps$batchOpaqueRegions(RenderLayer layer, MatrixStack matrices,
            double cameraX, double cameraY, double cameraZ, CallbackInfo ci) {
        RegionBatchRenderer renderer = DeFtfpsClient.regionBatchRenderer();
        if (renderer != null && renderer.render((WorldRenderer) (Object) this,
                layer, matrices, cameraX, cameraY, cameraZ)) {
            ci.cancel();
        }
    }

    @Inject(method = "setWorld", at = @At("HEAD"))
    private void deftfps$clearBatchesOnWorldChange(net.minecraft.client.world.ClientWorld world,
            CallbackInfo ci) {
        RegionBatchRenderer renderer = DeFtfpsClient.regionBatchRenderer();
        if (renderer != null) renderer.clear();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void deftfps$releaseRegionBuffers(CallbackInfo ci) {
        RegionBatchRenderer renderer = DeFtfpsClient.regionBatchRenderer();
        if (renderer != null) renderer.clear();
    }
}
