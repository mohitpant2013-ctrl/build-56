package dev.fyredeft.deftfps;

import dev.fyredeft.deftfps.config.DeftFpsConfig;
import dev.fyredeft.deftfps.gui.DeftFpsScreen;
import dev.fyredeft.deftfps.optimization.mesh.ChunkMeshPipeline;
import dev.fyredeft.deftfps.optimization.mesh.RegionBatchRenderer;
import dev.fyredeft.deftfps.performance.PerformanceHud;
import dev.fyredeft.deftfps.performance.WorldRenderMonitor;
import dev.fyredeft.deftfps.scheduler.BackgroundWorkScheduler;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Client entry point for DEFTFPS and its guarded vanilla-layer batch renderer. */
public final class DeFtfpsClient implements ClientModInitializer {
    public static final String MOD_ID = "deftfps";
    private static WorldRenderMonitor renderMonitor;
    private static final RegionBatchRenderer regionBatchRenderer = new RegionBatchRenderer();
    private static KeyBinding openSettings;

    @Override
    public void onInitializeClient() {
        DeftFpsConfig.load();
        renderMonitor = new WorldRenderMonitor();
        PerformanceHud.register(renderMonitor);

        openSettings = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.deftfps.open_settings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, "category.deftfps"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openSettings.wasPressed()) {
                MinecraftClient.getInstance().openScreen(new DeftFpsScreen());
            }
        });

        WorldRenderEvents.START.register(context -> renderMonitor.begin());
        WorldRenderEvents.END.register(context -> renderMonitor.end());

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> regionBatchRenderer.clear());
    }

    /** Retained for the experimental CPU snapshot pipeline's invalidation mixin. */
    public static ChunkMeshPipeline chunkMeshPipeline() { return null; }
    public static BackgroundWorkScheduler scheduler() { return null; }
    public static WorldRenderMonitor renderMonitor() { return renderMonitor; }
    public static RegionBatchRenderer regionBatchRenderer() { return regionBatchRenderer; }
}
