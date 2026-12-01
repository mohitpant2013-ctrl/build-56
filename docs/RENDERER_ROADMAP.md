# Renderer roadmap

## Implemented
- Client-thread immutable 18x18x18 opacity snapshots with a one-block halo.
- Bounded background CPU meshing of opaque full-cube visible faces, with greedy rectangle merging on each face plane to reduce proxy vertex/index counts. Worker count is CPU-aware (one worker on up to four logical processors, max two on larger CPUs), workers run below normal priority, and the bounded queue is capped at 24 tasks.
- Background-job diagnostics: completed/failed/rejected counts and average task duration; worker exceptions are surfaced in the log.
- Worker-queue backpressure pauses new section captures when the bounded worker queue reaches two tasks per worker.
- GPU upload queue is capped at 64 entries; stale uploads are dropped under pressure, and failed VBO uploads are counted instead of crashing the world-render event.
- Section generation counters, block-change invalidation, stale-result rejection, unload cleanup, and bounded CPU cache.
- Render-thread OpenGL 2.1 VBO/IBO allocation and upload for the CPU proxy mesh, with per-frame upload limits and bounded GPU cache.
- Client-thread baked-model extraction is wired into section capture and background CPU decoding. Directional and unculled `BakedQuad` lists are copied into immutable snapshots, preserving packed vertex words (baked UV/light/color/normal), tint index, face and shade metadata. Built-in block-entity models remain on their dedicated render path.
- Render-thread upload now stores the decoded baked-model attributes in separate OpenGL 2.1 VBOs (position, UV, packed color, light, normal) plus an index buffer. These buffers are bounded and deleted on section invalidation/unload and client shutdown.
- Vanilla chunk-model meshing integration: adjacent leaf faces and shared faces between opaque block states can be omitted before vertex emission. The leaf and opaque culling switches are independent; Potato/Balanced enable both and Quality disables both.

## Renderer boundary
Vanilla remains responsible for drawing the world. The culling mixin affects the actual vanilla block-model chunk rebuild path; it is not a custom replacement renderer. The uploaded proxy buffers and baked-model attribute buffers are not yet drawn in-world. The baked data has atlas-space UV and packed light/color payload, but the current pipeline still lacks render-layer grouping, resolved biome tint, a compatible lightmap/shader path, fluid meshes, and a guarded replacement of vanilla chunk draws. No FPS gain is claimed until correctness and performance are benchmarked in-game.

## Additional safety work
The proxy pipeline now applies worker-queue backpressure, bounds pending GPU uploads, records failed mesh jobs and GPU uploads, and skips a failed proxy upload without aborting the world-render callback. These safeguards do not turn the proxy geometry into a textured renderer.

## Current limitation
Greedy merging reduces CPU proxy geometry for large flat opaque surfaces, but those proxy buffers are still not drawn in-world. The background worker adjustment reduces contention risk on legacy CPUs; it is not a substitute for an in-game before/after benchmark. The experimental proxy VBOs remain position-only. The new baked VBO set stores the original vertex attributes, but it is GPU-resident data only and is not yet submitted as world geometry.

## Next milestones
1. Validate opaque-face culling across vanilla blocks and popular Forge/Fabric-style content; add targeted exclusions where a block's render shape requires them.
2. Add per-layer classification, tint resolution, and neighbour visibility to immutable baked-model capture.
3. Build separate opaque, cutout, translucent, and fluid mesh layers while preserving safe fallback for unsupported/modded models.
4. Replace vanilla section draws only for sections whose complete supported layer set is ready; retain vanilla rendering for all other sections.
5. Validate camera-relative transforms, atlas binding, lightmap/shader state, translucent ordering, OptiFine compatibility, and OpenGL 2.1 behaviour.
6. Compare visual correctness and performance against vanilla on the target hardware before enabling any replacement path by default.
