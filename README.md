# DEFTFPS

A Minecraft 1.16.5 Fabric performance project targeting legacy OpenGL 2.1 hardware.

Current work includes a vanilla chunk-model culling hook for adjacent leaves and shared opaque block faces, plus an experimental client snapshot → worker proxy mesher → render-thread OpenGL 2.1 VBO/IBO upload pipeline. Background meshing uses a CPU-aware low-priority worker pool (one worker on up to four logical processors) with job timing/failure diagnostics, worker-queue backpressure, a bounded pending-upload queue, and guarded VBO upload failures. Vanilla still draws the world; uploaded proxy buffers are not yet used as a replacement draw path. Textures, lighting, fluids, transparency, baked-model fidelity, and measured FPS uplift remain future work.

See [RENDERER_ROADMAP.md](docs/RENDERER_ROADMAP.md) for implementation status.

## 0.1.1 changes (region batcher)
- Falls back to vanilla rendering on any error; after 3 failures in a row (or 20 total) batching switches itself off for the session and logs why.
- Skips batching below `batchMinViewDistance` (default 5 chunks, in `config/deftfps.properties`), where merging cannot pay for its own overhead.
- GPU read-back is limited to 4 MB per layer pass; if a pass cannot finish, vanilla draws it and the cache fills over the next frames instead of stalling one frame.
- The cache fingerprint no longer depends on the order of the visible-chunk list, so reordering while the camera turns does not trigger rebuilds.
- Native buffers are reused instead of allocated per rebuild; GL errors during a rebuild trigger the vanilla fallback.
- Regions are drawn nearest-first to keep early depth rejection effective.
- Mixin config is no longer `required` and injectors use `defaultRequire: 0`, so a hook that cannot apply (for example because of another renderer mod) no longer crashes the game.
- The HUD's last line now shows live batching state (ON / OFF below the distance / DISABLED after errors).
