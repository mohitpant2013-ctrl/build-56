package dev.fyredeft.deftfps.mixin;

import dev.fyredeft.deftfps.config.DeftFpsConfig;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/**
 * Conservatively removes shared internal faces between adjacent leaf blocks.
 * Vanilla remains responsible for all other block-shape and opaque-face decisions.
 */
@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class LeafCullingMixin {
    @Inject(method = "isSideInvisible", at = @At("RETURN"), cancellable = true)
    private void deftfps$cullAdjacentLeafFaces(net.minecraft.block.BlockState neighbour,
            net.minecraft.util.math.Direction direction,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (!DeftFpsConfig.leafCullingEnabled() || neighbour == null) return;
        AbstractBlock.AbstractBlockState self = (AbstractBlock.AbstractBlockState) (Object) this;
        if (self.getBlock() instanceof LeavesBlock && neighbour.getBlock() instanceof LeavesBlock) {
            cir.setReturnValue(true);
        }
    }
}
