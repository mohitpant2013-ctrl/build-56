package dev.fyredeft.deftfps.performance;

import dev.fyredeft.deftfps.config.DeftFpsConfig;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;

/** Lightweight, allocation-small on-screen diagnostics overlay. */
public final class PerformanceHud {
    private static int refreshCounter;
    private static String fpsLine = "DEFTFPS";
    private static String timingLine = "";
    private static String rangeLine = "";
    private static String meshLine = "";

    private PerformanceHud() { }

    public static void register(WorldRenderMonitor monitor) {
        HudRenderCallback.EVENT.register((MatrixStack matrices, float tickDelta) -> {
            if (!DeftFpsConfig.showPerformanceHud()) return;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.options.hudHidden) return;

            if ((refreshCounter++ % 10) == 0) {
                String fps = client.fpsDebugString == null ? "FPS: --" : client.fpsDebugString;
                fpsLine = "DEFTFPS  |  " + fps;
                if (monitor != null && monitor.getSampleCount() > 0) {
                    timingLine = String.format(java.util.Locale.ROOT,
                            "World render avg %.2f ms  |  last %.2f ms",
                            monitor.getAverageMillis(), monitor.getLastMillis());
                    rangeLine = String.format(java.util.Locale.ROOT,
                            "World render min %.2f ms  |  max %.2f ms  |  %d samples",
                            monitor.getMinMillis(), monitor.getMaxMillis(), monitor.getSampleCount());
                } else {
                    timingLine = "World render: collecting samples...";
                    rangeLine = "";
                }
                dev.fyredeft.deftfps.optimization.mesh.RegionBatchRenderer batcher =
                        dev.fyredeft.deftfps.DeFtfpsClient.regionBatchRenderer();
                meshLine = batcher == null ? "" : batcher.statusLine();
            }
            client.textRenderer.drawWithShadow(matrices, fpsLine, 6.0F, 6.0F, 0xFFFFFFFF);
            client.textRenderer.drawWithShadow(matrices, timingLine, 6.0F, 18.0F, 0xFFB9E6FF);
            if (!rangeLine.isEmpty()) client.textRenderer.drawWithShadow(matrices, rangeLine, 6.0F, 30.0F, 0xFFB9E6FF);
            if (!meshLine.isEmpty()) client.textRenderer.drawWithShadow(matrices, meshLine, 6.0F, 42.0F, 0xFFB9E6FF);
        });
    }
}
