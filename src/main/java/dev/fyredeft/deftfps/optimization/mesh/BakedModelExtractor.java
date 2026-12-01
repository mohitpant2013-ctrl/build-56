package dev.fyredeft.deftfps.optimization.mesh;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Client-thread adapter from baked models to immutable, visibility/tint-aware snapshots. */
public final class BakedModelExtractor {
    private BakedModelExtractor() { }

    public static BakedModelSnapshot extract(BlockRenderManager renderer, BlockColors blockColors,
            BlockRenderView world, BlockState state, BlockPos pos) {
        if (renderer == null || blockColors == null || world == null || state == null || pos == null) {
            throw new IllegalArgumentException("Renderer, colors, world, block state and position are required");
        }

        BakedModel model = renderer.getModel(state);
        if (model == null || model.isBuiltin()) {
            return new BakedModelSnapshot(new ArrayList<BakedQuadSnapshot>(), false, false, pos.asLong());
        }

        long seed = pos.asLong();
        Random random = new Random(seed);
        List<BakedQuadSnapshot> output = new ArrayList<BakedQuadSnapshot>(12);

        // Quads returned for a null face are explicitly unculled by the model.
        random.setSeed(seed);
        append(output, model.getQuads(state, null, random), blockColors, world, state, pos);

        // Match vanilla's deterministic face selection and neighbour visibility test.
        for (Direction direction : Direction.values()) {
            if (!Block.shouldDrawSide(state, world, pos, direction)) continue;
            random.setSeed(seed);
            append(output, model.getQuads(state, direction, random), blockColors, world, state, pos);
        }

        return new BakedModelSnapshot(output, model.useAmbientOcclusion(),
                model.isSideLit(), seed);
    }

    private static void append(List<BakedQuadSnapshot> output, List<BakedQuad> quads,
            BlockColors blockColors, BlockRenderView world, BlockState state, BlockPos pos) {
        if (quads == null || quads.isEmpty()) return;
        for (BakedQuad quad : quads) {
            if (quad == null) continue;
            int[] packed = quad.getVertexData();
            if (packed == null || packed.length != 32) continue;
            int tintIndex = quad.getColorIndex();
            int tintColor = tintIndex < 0 ? -1
                    : blockColors.getColor(state, world, pos, tintIndex);
            output.add(new BakedQuadSnapshot(packed, tintIndex, tintColor,
                    quad.getFace(), quad.hasShade(), quad.hasColor()));
        }
    }
}
