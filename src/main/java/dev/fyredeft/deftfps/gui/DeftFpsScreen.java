package dev.fyredeft.deftfps.gui;

import dev.fyredeft.deftfps.DeFtfpsClient;
import dev.fyredeft.deftfps.config.DeftFpsConfig;
import dev.fyredeft.deftfps.scheduler.BackgroundWorkScheduler;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.AoMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;

import java.util.Locale;

/** Multi-page DEFTFPS control center. Controls mutate real client/config settings. */
public final class DeftFpsScreen extends Screen {
    private enum Page {
        DASHBOARD("Dashboard"), VISUALS("Visuals"), PROFILES("Profiles"),
        DIAGNOSTICS("Diagnostics"), INTEGRATIONS("Integrations");
        final String title;
        Page(String title) { this.title = title; }
    }

    private final Page page;
    private String activeProfile = DeftFpsConfig.activeProfile();

    public DeftFpsScreen() { this(Page.DASHBOARD); }

    private DeftFpsScreen(Page page) {
        super(new LiteralText("DEFTFPS Control Center"));
        this.page = page;
    }

    @Override
    protected void init() {
        int navWidth = Math.min(82, Math.max(58, (width - 48) / 5));
        int total = navWidth * Page.values().length + 4 * 4;
        int x = (width - total) / 2;
        for (Page item : Page.values()) {
            addButton(new ButtonWidget(x, 58, navWidth, 20,
                    new LiteralText((page == item ? "> " : "") + item.title),
                    button -> MinecraftClient.getInstance().openScreen(new DeftFpsScreen(item))));
            x += navWidth + 4;
        }

        int left = width / 2 - 204;
        int right = width / 2 + 4;
        int top = 112;
        MinecraftClient client = MinecraftClient.getInstance();

        if (page == Page.VISUALS) {
            addButton(new ButtonWidget(left, top, 200, 20, animationLabel(), button -> {
                DeftFpsConfig.setDisableTextureAnimations(!DeftFpsConfig.disableTextureAnimations());
                button.setMessage(animationLabel()); markCustom();
            }));
            addButton(new ButtonWidget(right, top, 200, 20, hudLabel(), button -> {
                DeftFpsConfig.setShowPerformanceHud(!DeftFpsConfig.showPerformanceHud());
                button.setMessage(hudLabel()); markCustom();
            }));
            addButton(new ButtonWidget(left, top + 28, 200, 20, shadowsLabel(client.options.entityShadows), button -> {
                client.options.entityShadows = !client.options.entityShadows;
                client.options.write(); button.setMessage(shadowsLabel(client.options.entityShadows)); markCustom();
            }));
            addButton(new ButtonWidget(right, top + 28, 200, 20, bobbingLabel(client.options.bobView), button -> {
                client.options.bobView = !client.options.bobView;
                client.options.write(); button.setMessage(bobbingLabel(client.options.bobView)); markCustom();
            }));
            addButton(new ButtonWidget(left, top + 56, 404, 20, particleLabel(client.options.particles), button -> {
                ParticlesMode[] modes = ParticlesMode.values();
                client.options.particles = modes[(client.options.particles.ordinal() + 1) % modes.length];
                client.options.write(); button.setMessage(particleLabel(client.options.particles)); markCustom();
            }));
            addButton(new ButtonWidget(left, top + 84, 200, 20, entityLodLabel(), button -> {
                DeftFpsConfig.setEntityLodEnabled(!DeftFpsConfig.entityLodEnabled());
                button.setMessage(entityLodLabel()); markCustom();
            }));
            addButton(new ButtonWidget(left, top + 112, 200, 20, leafCullingLabel(), button -> {
                DeftFpsConfig.setLeafCullingEnabled(!DeftFpsConfig.leafCullingEnabled());
                button.setMessage(leafCullingLabel()); markCustom();
            }));
            addButton(new ButtonWidget(right, top + 84, 200, 20, entityLodDistanceLabel(), button -> {
                int[] distances = {24, 32, 48, 64};
                int current = DeftFpsConfig.entityLodDistance();
                int next = distances[(java.util.Arrays.binarySearch(distances, current) + 1) % distances.length];
                DeftFpsConfig.setEntityLodDistance(next);
                button.setMessage(entityLodDistanceLabel()); markCustom();
            }));
            addButton(new ButtonWidget(left, top + 140, 200, 20, cloudLabel(client.options.cloudRenderMode), button -> {
                CloudRenderMode[] modes = CloudRenderMode.values();
                client.options.cloudRenderMode = modes[(client.options.cloudRenderMode.ordinal() + 1) % modes.length];
                client.options.write(); button.setMessage(cloudLabel(client.options.cloudRenderMode)); markCustom();
            }));
            addButton(new ButtonWidget(right, top + 140, 200, 20, biomeBlendLabel(client.options.biomeBlendRadius), button -> {
                int[] radii = {0, 1, 2, 3, 5, 7};
                int current = client.options.biomeBlendRadius;
                int index = 0;
                while (index < radii.length - 1 && radii[index] < current) index++;
                client.options.biomeBlendRadius = radii[(index + 1) % radii.length];
                client.options.write(); button.setMessage(biomeBlendLabel(client.options.biomeBlendRadius)); markCustom();
            }));
            addButton(new ButtonWidget(left, top + 168, 404, 20, aoLabel(client.options.ao), button -> {
                AoMode[] modes = AoMode.values();
                client.options.ao = modes[(client.options.ao.ordinal() + 1) % modes.length];
                client.options.write(); button.setMessage(aoLabel(client.options.ao)); markCustom();
            }));
            addButton(new ButtonWidget(left, top + 196, 404, 20,
                    new LiteralText("Open Minecraft Video Settings"),
                    button -> client.openScreen(new VideoOptionsScreen(this, client.options))));
        } else if (page == Page.PROFILES) {
            addButton(new ButtonWidget(left, top, 130, 22, new LiteralText("Potato"), button -> applyProfile("Potato")));
            addButton(new ButtonWidget(left + 137, top, 130, 22, new LiteralText("Balanced"), button -> applyProfile("Balanced")));
            addButton(new ButtonWidget(left + 274, top, 130, 22, new LiteralText("Quality"), button -> applyProfile("Quality")));
        }
        addButton(new ButtonWidget(width / 2 - 100, height - 30, 200, 20,
                new LiteralText("Done"), button -> onClose()));
    }

    private void markCustom() {
        activeProfile = "Custom";
        DeftFpsConfig.setActiveProfile("Custom");
    }

    private static ParticlesMode particleMode(int ordinal) {
        ParticlesMode[] modes = ParticlesMode.values();
        return modes[Math.max(0, Math.min(ordinal, modes.length - 1))];
    }

    private void applyProfile(String profile) {
        MinecraftClient client = MinecraftClient.getInstance();
        DeftFpsConfig.beginBatch();
        try {
            if ("Potato".equals(profile)) {
                DeftFpsConfig.setDisableTextureAnimations(true);
                DeftFpsConfig.setShowPerformanceHud(true);
                DeftFpsConfig.setEntityLodEnabled(true);
                DeftFpsConfig.setEntityLodDistance(32);
                DeftFpsConfig.setLeafCullingEnabled(true);
                client.options.entityShadows = false;
                client.options.bobView = false;
                client.options.particles = particleMode(2);
                client.options.viewDistance = Math.min(client.options.viewDistance, 4);
                client.options.cloudRenderMode = CloudRenderMode.OFF;
                client.options.biomeBlendRadius = 0;
                client.options.ao = AoMode.OFF;
            } else if ("Balanced".equals(profile)) {
                DeftFpsConfig.setDisableTextureAnimations(false);
                DeftFpsConfig.setShowPerformanceHud(true);
                DeftFpsConfig.setEntityLodEnabled(true);
                DeftFpsConfig.setEntityLodDistance(48);
                DeftFpsConfig.setLeafCullingEnabled(true);
                client.options.entityShadows = false;
                client.options.bobView = true;
                client.options.particles = particleMode(1);
                client.options.viewDistance = Math.min(client.options.viewDistance, 6);
                client.options.cloudRenderMode = CloudRenderMode.FAST;
                client.options.biomeBlendRadius = Math.min(client.options.biomeBlendRadius, 1);
                client.options.ao = AoMode.MIN;
            } else if ("Quality".equals(profile)) {
                DeftFpsConfig.setDisableTextureAnimations(false);
                DeftFpsConfig.setShowPerformanceHud(false);
                DeftFpsConfig.setEntityLodEnabled(false);
                DeftFpsConfig.setEntityLodDistance(64);
                DeftFpsConfig.setLeafCullingEnabled(false);
                client.options.entityShadows = true;
                client.options.bobView = true;
                client.options.particles = particleMode(0);
                client.options.viewDistance = Math.max(client.options.viewDistance, 8);
                client.options.cloudRenderMode = CloudRenderMode.FANCY;
                client.options.biomeBlendRadius = Math.max(client.options.biomeBlendRadius, 2);
                client.options.ao = AoMode.MAX;
            }
            client.options.write();
            activeProfile = profile;
            DeftFpsConfig.setActiveProfile(profile);
        } finally {
            DeftFpsConfig.endBatch();
        }
    }

    private static LiteralText particleLabel(ParticlesMode mode) {
        return new LiteralText("Particles: " + mode.name() + "  [cycle]");
    }
    private static LiteralText animationLabel() {
        return new LiteralText("Texture animations: " + (DeftFpsConfig.disableTextureAnimations() ? "OFF" : "ON"));
    }
    private static LiteralText hudLabel() {
        return new LiteralText("Performance HUD: " + (DeftFpsConfig.showPerformanceHud() ? "ON" : "OFF"));
    }
    private static LiteralText shadowsLabel(boolean enabled) {
        return new LiteralText("Entity shadows: " + (enabled ? "ON" : "OFF"));
    }
    private static LiteralText cloudLabel(CloudRenderMode mode) {
        return new LiteralText("Clouds: " + mode.name() + "  [cycle]");
    }
    private static LiteralText biomeBlendLabel(int radius) {
        return new LiteralText("Biome blend: " + radius + " blocks  [cycle]");
    }
    private static LiteralText aoLabel(AoMode mode) {
        return new LiteralText("Ambient occlusion: " + mode.name() + "  [cycle]");
    }
    private static LiteralText bobbingLabel(boolean enabled) {
        return new LiteralText("View bobbing: " + (enabled ? "ON" : "OFF"));
    }
    private static LiteralText leafCullingLabel() {
        return new LiteralText("Leaf internal-face culling: " + (DeftFpsConfig.leafCullingEnabled() ? "ON" : "OFF"));
    }
    private static LiteralText entityLodLabel() {
        return new LiteralText("Dropped-item / XP LOD: " + (DeftFpsConfig.entityLodEnabled() ? "ON" : "OFF"));
    }
    private static LiteralText entityLodDistanceLabel() {
        return new LiteralText("Item / XP distance: " + DeftFpsConfig.entityLodDistance() + " blocks");
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        renderBackground(matrices);
        int panelLeft = Math.max(8, width / 2 - 220);
        int panelRight = Math.min(width - 8, width / 2 + 220);
        int panelBottom = height - 12;
        fill(matrices, panelLeft, 12, panelRight, panelBottom, 0xE8101724);
        fill(matrices, panelLeft, 12, panelRight, 15, 0xFF38BDF8);
        drawCenteredText(matrices, textRenderer, title, width / 2, 22, 0xFFFFFFFF);
        drawCenteredText(matrices, textRenderer, new LiteralText("MINECRAFT 1.16.5  /  FABRIC  /  OPENGL 2.1"),
                width / 2, 40, 0xFF8CCFEA);

        if (page == Page.DASHBOARD) renderDashboard(matrices, panelBottom);
        else if (page == Page.VISUALS) {
            drawCenteredText(matrices, textRenderer, new LiteralText("VISUAL CONTROLS"), width / 2, 91, 0xFFFFFFFF);
            drawCenteredText(matrices, textRenderer, new LiteralText("Every control changes a real Minecraft or DEFTFPS setting."),
                    width / 2, 98, 0xFFB8C5D6);
            drawCenteredText(matrices, textRenderer, new LiteralText("Minecraft's native Video Settings screen is available below."),
                    width / 2, 340, 0xFF9CA3AF);
        } else if (page == Page.PROFILES) renderProfiles(matrices);
        else if (page == Page.INTEGRATIONS) renderIntegrations(matrices);
        else renderDiagnostics(matrices, panelBottom);

        super.render(matrices, mouseX, mouseY, delta);
    }

    private void renderDashboard(MatrixStack matrices, int bottom) {
        MinecraftClient client = MinecraftClient.getInstance();
        drawCenteredText(matrices, textRenderer, new LiteralText("LIVE OVERVIEW"), width / 2, 91, 0xFFFFFFFF);
        String fps = client.fpsDebugString == null ? "FPS: --" : client.fpsDebugString;
        drawCenteredText(matrices, textRenderer, new LiteralText(fps), width / 2, 124, 0xFF38BDF8);
        drawCenteredText(matrices, textRenderer, new LiteralText("Render distance: " + client.options.viewDistance + " chunks"), width / 2, 139, 0xFFB9E6FF);
        drawCenteredText(matrices, textRenderer, new LiteralText("Clouds: " + client.options.cloudRenderMode.name()
                + "    Biome blend: " + client.options.biomeBlendRadius), width / 2, 169, 0xFFB9E6FF);
        drawCenteredText(matrices, textRenderer, new LiteralText("Profile: " + activeProfile
                + "    Animations: " + (DeftFpsConfig.disableTextureAnimations() ? "OFF" : "ON")
                + "    HUD: " + (DeftFpsConfig.showPerformanceHud() ? "ON" : "OFF")),
                width / 2, 151, 0xFFE5E7EB);
        BackgroundWorkScheduler scheduler = DeFtfpsClient.scheduler();
        if (scheduler != null) drawCenteredText(matrices, textRenderer, new LiteralText("Workers " + scheduler.workerCount()
                + "    Active " + scheduler.activeCount() + "    Queue " + scheduler.queuedTaskCount()),
                width / 2, 190, 0xFFE5E7EB);
        drawCenteredText(matrices, textRenderer, new LiteralText("Press O anytime to reopen DEFTFPS"),
                width / 2, bottom - 55, 0xFF9CA3AF);
    }

    private void renderProfiles(MatrixStack matrices) {
        drawCenteredText(matrices, textRenderer, new LiteralText("PERFORMANCE PROFILES"), width / 2, 91, 0xFFFFFFFF);
        drawCenteredText(matrices, textRenderer, new LiteralText("Active profile: " + activeProfile), width / 2, 150, 0xFF38BDF8);
        drawCenteredText(matrices, textRenderer, new LiteralText("Potato: 4 chunks max, clouds OFF, biome blend 0, AO OFF, animations OFF, shadows OFF"),
                width / 2, 184, 0xFFE5E7EB);
        drawCenteredText(matrices, textRenderer, new LiteralText("Balanced: 6 chunks max, clouds FAST, biome blend <=1, AO MIN, animations ON, shadows OFF"),
                width / 2, 202, 0xFFE5E7EB);
        drawCenteredText(matrices, textRenderer, new LiteralText("Quality: at least 8 chunks, clouds FANCY, biome blend >=2, AO MAX, animations ON, shadows ON"),
                width / 2, 220, 0xFFE5E7EB);
        drawCenteredText(matrices, textRenderer, new LiteralText("Potato/ Balanced enable conservative dropped-item and XP distance LOD."),
                width / 2, 244, 0xFFE5E7EB);
        drawCenteredText(matrices, textRenderer, new LiteralText("LOD never hides players, mobs, or projectiles. No FPS percentage is guaranteed."),
                width / 2, 262, 0xFF9CA3AF);
    }

    private void renderDiagnostics(MatrixStack matrices, int bottom) {
        BackgroundWorkScheduler scheduler = DeFtfpsClient.scheduler();
        drawCenteredText(matrices, textRenderer, new LiteralText("RUNTIME DIAGNOSTICS"), width / 2, 91, 0xFFFFFFFF);
        if (scheduler != null) {
            drawCenteredText(matrices, textRenderer, new LiteralText("Workers: " + scheduler.workerCount()
                    + "   Active: " + scheduler.activeCount() + "   Queue: " + scheduler.queuedTaskCount()),
                    width / 2, 132, 0xFFE5E7EB);
            drawCenteredText(matrices, textRenderer, new LiteralText("Accepted: " + scheduler.acceptedTaskCount()
                    + "   Rejected: " + scheduler.rejectedTaskCount()
                    + "   Failed: " + scheduler.failedTaskCount()),
                    width / 2, 153, 0xFFE5E7EB);
            drawCenteredText(matrices, textRenderer, new LiteralText(String.format(Locale.ROOT,
                    "Background jobs: %d completed   /   %.2f ms average",
                    scheduler.completedTaskCount(), scheduler.averageTaskMillis())),
                    width / 2, 174, 0xFFB9E6FF);
        }
        if (DeFtfpsClient.renderMonitor() != null) {
            double last = DeFtfpsClient.renderMonitor().getLastMillis();
            double average = DeFtfpsClient.renderMonitor().getAverageMillis();
            drawCenteredText(matrices, textRenderer, new LiteralText(String.format(Locale.ROOT,
                    "World render: %.2f ms last  /  %.2f ms average", last, average)),
                    width / 2, 190, 0xFFB9E6FF);
            drawCenteredText(matrices, textRenderer, new LiteralText("Samples: " + DeFtfpsClient.renderMonitor().getSampleCount()),
                    width / 2, 211, 0xFFE5E7EB);
        }
        dev.fyredeft.deftfps.optimization.mesh.ChunkMeshPipeline pipeline = DeFtfpsClient.chunkMeshPipeline();
        if (pipeline != null) {
            drawCenteredText(matrices, textRenderer, new LiteralText("Section snapshots: " + pipeline.capturedSectionCount()
                    + " captured / " + pipeline.meshedSectionCount() + " meshed / " + pipeline.storedMeshCount() + " cached"),
                    width / 2, 244, 0xFFB9E6FF);
            drawCenteredText(matrices, textRenderer, new LiteralText("GPU buffers: " + pipeline.storedGpuMeshCount()
                    + "   Uploads: " + pipeline.gpuUploadCount() + "   GPU bytes: " + pipeline.storedGpuBytes()),
                    width / 2, 263, 0xFFE5E7EB);
            drawCenteredText(matrices, textRenderer, new LiteralText("Exposed faces: " + pipeline.generatedFaceCount()
                    + "   Discarded stale: " + pipeline.discardedResultCount()
                    + "   Dropped captures: " + pipeline.droppedCaptureCount()),
                    width / 2, 282, 0xFFE5E7EB);
            drawCenteredText(matrices, textRenderer, new LiteralText("Pending uploads: " + pipeline.pendingGpuUploadCount()
                    + "   Dropped uploads: " + pipeline.droppedPendingUploadCount()
                    + "   Failed mesh/GPU: " + pipeline.failedMeshJobCount() + "/" + pipeline.failedGpuUploadCount()),
                    width / 2, 301, 0xFFB9E6FF);
        }
        drawCenteredText(matrices, textRenderer, new LiteralText("CPU-side world-render event timing; not GPU or total frame time."),
                width / 2, bottom - 55, 0xFF9CA3AF);
    }

    private void renderIntegrations(MatrixStack matrices) {
        boolean c2me = FabricLoader.getInstance().isModLoaded("c2me");
        drawCenteredText(matrices, textRenderer, new LiteralText("MOD INTEGRATIONS"), width / 2, 94, 0xFFFFFFFF);
        drawCenteredText(matrices, textRenderer, new LiteralText("C2ME: " + (c2me ? "DETECTED" : "NOT INSTALLED")),
                width / 2, 132, c2me ? 0xFF86EFAC : 0xFFFCA5A5);
        drawCenteredText(matrices, textRenderer, new LiteralText(c2me
                ? "C2ME is present. DEFTFPS leaves chunk scheduling ownership to the installed mod."
                : "No C2ME instance detected. DEFTFPS runs without a C2ME dependency."),
                width / 2, 158, 0xFFE5E7EB);
        drawCenteredText(matrices, textRenderer, new LiteralText("C2ME 1.16.5 support is legacy/inactive; check its Java runtime requirement."),
                width / 2, 188, 0xFFB9E6FF);
        drawCenteredText(matrices, textRenderer, new LiteralText("Upscaling: no shader upscaler is enabled in this build."),
                width / 2, 222, 0xFF9CA3AF);
        drawCenteredText(matrices, textRenderer, new LiteralText("No external DLLs are bundled or loaded."),
                width / 2, 240, 0xFF9CA3AF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
