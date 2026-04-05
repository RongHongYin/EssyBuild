package dev.easybuild.building;

import java.util.List;

import dev.easybuild.ShapeMode;
import dev.easybuild.ShapePlanner;
import dev.easybuild.network.ShapeDestroyPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Server-side placement (Effortless {@code StructureBuilder#onContextReceived} analogue).
 *
 * <p>Bulk placement must avoid {@link BlockPlaceContext}’s {@code replaceClicked} trap: if the chosen neighbor is
 * <em>air</em> or a {@linkplain BlockState#canBeReplaced replaceable} plant, {@link BlockPlaceContext#getClickedPos()}
 * becomes that neighbor instead of the intended cell — {@link BlockItem#place} then writes the wrong coordinates and
 * leaves gaps in floors/walls. We only accept hits where {@code getClickedPos().equals(placePos)}.
 */
public final class EasyBuildStructureBuilder {
    private static final Direction[] SOLID_NEIGHBOR_ORDER = {
        Direction.DOWN,
        Direction.NORTH,
        Direction.SOUTH,
        Direction.EAST,
        Direction.WEST,
        Direction.UP
    };

    private EasyBuildStructureBuilder() {
    }

    /**
     * Build a {@link BlockPlaceContext} whose {@link BlockPlaceContext#getClickedPos()} is exactly {@code placePos}.
     * Tries neighbors in order (below first — best for floors); skips air and skips hits where the clicked face would
     * “replace” grass/snow ({@code replaceClicked}) so placement stays on {@code placePos}.
     */
    private static @Nullable BlockPlaceContext validatedPlaceContext(
            ServerPlayer player, InteractionHand hand, ItemStack stack, Level level, BlockPos placePos) {
        for (Direction towardPlace : SOLID_NEIGHBOR_ORDER) {
            BlockPos neighbor = placePos.relative(towardPlace.getOpposite());
            if (level.isOutsideBuildHeight(neighbor)) {
                continue;
            }
            if (level.getBlockState(neighbor).isAir()) {
                continue;
            }
            Vec3 hitVec = Vec3.atCenterOf(neighbor)
                    .add(
                            new Vec3(
                                    towardPlace.getStepX() * 0.501,
                                    towardPlace.getStepY() * 0.501,
                                    towardPlace.getStepZ() * 0.501));
            BlockHitResult hit = new BlockHitResult(hitVec, towardPlace, neighbor, false);
            BlockPlaceContext ctx = new BlockPlaceContext(player, hand, stack, hit);
            if (ctx.getClickedPos().equals(placePos) && ctx.canPlace()) {
                return ctx;
            }
        }
        return null;
    }

    public static void onContextReceived(ServerPlayer player, PlacementContext context) {
        InteractionHand hand = context.hand();
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return;
        }
        BlockPos anchor = context.anchor();
        BlockPos target = context.target();
        List<BlockPos> positions = ShapePlanner.compute(context.mode(), anchor, target);
        int budget = player.getAbilities().instabuild ? Integer.MAX_VALUE : stack.getCount();
        int placed = 0;
        Level level = player.level();
        Block block = blockItem.getBlock();
        for (BlockPos placePos : positions) {
            if (placed >= budget) {
                break;
            }
            BlockPlaceContext placeContext = validatedPlaceContext(player, hand, stack, level, placePos);
            if (placeContext != null) {
                InteractionResult result = blockItem.place(placeContext);
                if (result.consumesAction()) {
                    placed++;
                    continue;
                }
            }
            Direction dir = Direction.UP;
            BlockState state = block.defaultBlockState();
            if (!player.mayUseItemAt(placePos, dir, stack)) {
                continue;
            }
            if (!level.getBlockState(placePos).canBeReplaced()) {
                continue;
            }
            if (level.setBlock(placePos, state, Block.UPDATE_ALL)) {
                SoundType soundtype = state.getSoundType();
                level.playSound(null, placePos, soundtype.getPlaceSound(), player.getSoundSource(), (soundtype.getVolume() + 1.0F) / 2.0F, soundtype.getPitch() * 0.8F);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                placed++;
            }
        }
    }

    public static void onDestroyReceived(ServerPlayer player, ShapeDestroyPayload payload) {
        ShapeMode mode = ShapeMode.fromNetworkId(payload.modeId());
        if (!mode.usesMultiPointShape()) {
            return;
        }
        BlockPos anchor = payload.anchor();
        BlockPos target = payload.target();
        List<BlockPos> positions = ShapePlanner.compute(mode, anchor, target);
        ServerLevel level = (ServerLevel) player.level();
        for (BlockPos pos : positions) {
            if (!level.isInWorldBounds(pos)) {
                continue;
            }
            if (level.getBlockState(pos).isAir()) {
                continue;
            }
            player.gameMode.destroyBlock(pos);
        }
    }
}
