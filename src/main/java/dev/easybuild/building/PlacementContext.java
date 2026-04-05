package dev.easybuild.building;

import java.util.Optional;

import dev.easybuild.ShapeMode;
import dev.easybuild.network.ShapePlacementPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;

/**
 * Immutable snapshot of one shape placement attempt (Effortless-style {@code Context} slice).
 * Client builds this when the placement is fulfilled; server validates and applies.
 */
public record PlacementContext(
        ShapeMode mode,
        BlockPos anchor,
        BlockPos target,
        BlockPos clickedBlock,
        Direction direction,
        InteractionHand hand) {

    public ShapePlacementPayload toPayload() {
        return new ShapePlacementPayload(
                mode.ordinal(),
                anchor,
                target,
                clickedBlock,
                direction.ordinal(),
                hand.ordinal());
    }

    public static Optional<PlacementContext> fromPayload(ShapePlacementPayload payload) {
        ShapeMode mode = ShapeMode.fromNetworkId(payload.modeId());
        if (!mode.usesQuickBuild()) {
            return Optional.empty();
        }
        Direction dir = directionFromId(payload.directionId());
        if (dir == null) {
            return Optional.empty();
        }
        BlockPos target = payload.target();
        BlockPos clicked = payload.clickedBlock();
        if (!target.equals(clicked.relative(dir))) {
            return Optional.empty();
        }
        return Optional.of(
                new PlacementContext(
                        mode,
                        payload.anchor(),
                        target,
                        clicked,
                        dir,
                        handFromId(payload.handId())));
    }

    private static Direction directionFromId(int id) {
        Direction[] dirs = Direction.values();
        if (id < 0 || id >= dirs.length) {
            return null;
        }
        return dirs[id];
    }

    private static InteractionHand handFromId(int id) {
        InteractionHand[] h = InteractionHand.values();
        if (id < 0 || id >= h.length) {
            return InteractionHand.MAIN_HAND;
        }
        return h[id];
    }
}
