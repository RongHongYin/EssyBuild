package dev.easybuild.client;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import dev.easybuild.ShapeMode;
import dev.easybuild.ShapePlanner;
import dev.easybuild.ShapePlanner.BlockBounds;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;

public final class ShapePreviewHelper {
    /** Beyond this, draw one AABB instead of per-block wireframes. */
    public static final int WIRE_DETAIL_LIMIT = 256;
    /** Beyond this, draw one AABB instead of per-block ghost models. */
    public static final int GHOST_DETAIL_LIMIT = 256;

    private ShapePreviewHelper() {
    }

    public static List<BlockPos> previewBlocks(Minecraft mc) {
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesQuickBuild() || mode == ShapeMode.SINGLE) {
            return List.of();
        }
        BlockPos start = ShapeBuildState.placementStart();
        Optional<BlockPos> targetOpt;
        if (!ShapeBuildState.hasPlacementStart()) {
            return PlacementRayHelper.pickPlacementStart(mc).map(p -> List.of(p.target())).orElse(List.of());
        }
        if (ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.BREAK_BLOCK) {
            targetOpt = PlacementRayHelper.pickDestroySecondCorner(mc, start, mode);
        } else {
            targetOpt = PlacementRayHelper.pickQuickBuildSecond(mc, start, mode).map(PlacementPick::target);
        }

        if (targetOpt.isEmpty()) {
            return List.of(start);
        }
        BlockPos target = targetOpt.get();
        List<BlockPos> shape = ShapePlanner.compute(mode, start, target);
        LinkedHashSet<BlockPos> merged = new LinkedHashSet<>();
        merged.add(start);
        merged.addAll(shape);
        return List.copyOf(merged);
    }

    /**
     * Full-shape bounds for coarse wireframe (avoids deriving bounds from a block list when the region is very large).
     */
    public static Optional<BlockBounds> previewInclusiveBounds(Minecraft mc) {
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesQuickBuild() || mode == ShapeMode.SINGLE) {
            return Optional.empty();
        }
        if (!ShapeBuildState.hasPlacementStart()) {
            return Optional.empty();
        }
        BlockPos start = ShapeBuildState.placementStart();
        Optional<BlockPos> targetOpt =
                ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.BREAK_BLOCK
                        ? PlacementRayHelper.pickDestroySecondCorner(mc, start, mode)
                        : PlacementRayHelper.pickQuickBuildSecond(mc, start, mode).map(PlacementPick::target);
        if (targetOpt.isEmpty()) {
            return Optional.of(ShapePlanner.inclusiveShapeBounds(ShapeMode.SINGLE, start, start));
        }
        return Optional.of(ShapePlanner.inclusiveShapeBounds(mode, start, targetOpt.get()));
    }

    public static BlockState previewBlockState(Minecraft mc) {
        if (mc.player == null) {
            return null;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            var stack = mc.player.getItemInHand(hand);
            if (stack.getItem() instanceof BlockItem blockItem) {
                return blockItem.getBlock().defaultBlockState();
            }
        }
        return null;
    }
}
