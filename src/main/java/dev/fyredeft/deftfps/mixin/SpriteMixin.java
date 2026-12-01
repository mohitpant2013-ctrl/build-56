package dev.fyredeft.deftfps.mixin;

import dev.fyredeft.deftfps.config.DeftFpsConfig;
import net.minecraft.client.texture.Sprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Sprite.class)
public abstract class SpriteMixin {
    @Inject(method = "tickAnimation", at = @At("HEAD"), cancellable = true)
    private void deftfps$pauseAnimatedTextures(CallbackInfo callbackInfo) {
        if (DeftFpsConfig.disableTextureAnimations()) {
            callbackInfo.cancel();
        }
    }
}
