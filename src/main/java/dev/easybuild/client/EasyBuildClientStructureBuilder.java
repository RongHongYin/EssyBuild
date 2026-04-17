package dev.easybuild.client;

import java.util.Optional;

import dev.easybuild.ShapeMode;
import dev.easybuild.building.PlacementContext;
import dev.easybuild.network.ShapeDestroyPayload;
import dev.easybuild.network.ShapePlacementPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import org.jspecify.annotations.Nullable;

/**
 * Multipoint place (right + block) is handled from client key callbacks so vanilla never opens
 * {@code useItemOn} / prediction packets. First press = anchor only (release before second press is allowed);
 * holding after anchor only updates preview.
 */
public final class EasyBuildClientStructureBuilder {
    private static int interactCooldownTicks = 0;

    private enum RightPlaceCornerPhase {
        IDLE,
        ANCHOR_PENDING_USE_BUTTON_UP,
        AWAITING_SECOND_USE_PRESS
    }

    private static RightPlaceCornerPhase rightPlaceCornerPhase = RightPlaceCornerPhase.IDLE;
    private static boolean prevClientUseButtonDown;
    private static boolean useButtonRisingEdgeThisTick;

    private EasyBuildClientStructureBuilder() {
    }

    public static void beginClientTickForPlaceInput(Minecraft mc) {
        boolean down = mc.options.keyUse.isDown();
        useButtonRisingEdgeThisTick = down && !prevClientUseButtonDown;
        if (!down && prevClientUseButtonDown
                && rightPlaceCornerPhase == RightPlaceCornerPhase.ANCHOR_PENDING_USE_BUTTON_UP) {
            rightPlaceCornerPhase = RightPlaceCornerPhase.AWAITING_SECOND_USE_PRESS;
        }
        prevClientUseButtonDown = down;
    }

    /**
     * Handle right-click placement-chain input from key clicks, not only UseBlock callbacks.
     * This allows long-distance (raycast) corner picks beyond vanilla interact range.
     */
    public static void handleUseKeyClicks(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return;
        }
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesMultiPointShape()) {
            return;
        }
        InteractionHand hand = preferredPlacementHand(mc);
        if (hand == null) {
            return;
        }
        while (mc.options.keyUse.consumeClick()) {
            onMultipointUseInput(mc, hand);
        }
    }

    private static @Nullable InteractionHand preferredPlacementHand(Minecraft mc) {
        if (mc.player == null) {
            return null;
        }
        ItemStack main = mc.player.getMainHandItem();
        if (main.getItem() instanceof BlockItem) {
            return InteractionHand.MAIN_HAND;
        }
        ItemStack off = mc.player.getOffhandItem();
        if (off.getItem() instanceof BlockItem) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }

    public static void resetPlaceInputGate() {
        rightPlaceCornerPhase = RightPlaceCornerPhase.IDLE;
        Minecraft mc = Minecraft.getInstance();
        prevClientUseButtonDown = mc.player != null && mc.options.keyUse.isDown();
    }

    private static void onRightAnchorCommitted() {
        rightPlaceCornerPhase = RightPlaceCornerPhase.ANCHOR_PENDING_USE_BUTTON_UP;
    }

    public static void tickInputCooldown(Minecraft mc) {
        if (interactCooldownTicks > 0) {
            interactCooldownTicks--;
        }
    }

    private static boolean onCooldown() {
        return interactCooldownTicks > 0;
    }

    private static void armCooldown() {
        interactCooldownTicks = 1;
    }

    private static void actionBar(Component message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(message, true);
        }
    }

    private static void cancelSessionForMismatchedInput(boolean playerUsedAttack) {
        ShapeBuildState.clearPlacementStart();
        if (playerUsedAttack) {
            actionBar(Component.translatable("easybuild.message.session_canceled_place_chain"));
        } else {
            actionBar(Component.translatable("easybuild.message.session_canceled_break_chain"));
        }
    }

    private static Optional<PlacementPick> resolveSecondPlacePick(Minecraft mc, BlockPos start, ShapeMode mode) {
        return PlacementRayHelper.pickQuickBuildSecond(mc, start, mode);
    }

    private static Optional<PlacementPick> firstPlacePick(Minecraft mc, @Nullable BlockHitResult blockHitOverride) {
        Optional<PlacementPick> opt = PlacementRayHelper.pickPlacementStart(mc);
        if (opt.isPresent()) {
            return opt;
        }
        BlockHitResult bhr = blockHitOverride;
        if (bhr == null && mc.hitResult instanceof BlockHitResult bb && bb.getType() == HitResult.Type.BLOCK) {
            bhr = bb;
        }
        if (bhr == null || bhr.getType() != HitResult.Type.BLOCK || mc.level == null) {
            return Optional.empty();
        }
        BlockPos clicked = bhr.getBlockPos();
        if (mc.level.getBlockState(clicked).isAir()) {
            return Optional.empty();
        }
        return Optional.of(
                new PlacementPick(clicked.relative(bhr.getDirection()), clicked, bhr.getDirection()));
    }

    private static boolean mayFinishSecondPlaceCornerNow() {
        return rightPlaceCornerPhase == RightPlaceCornerPhase.AWAITING_SECOND_USE_PRESS && useButtonRisingEdgeThisTick;
    }

    private static void sendPlacePayload(Minecraft mc, ShapeMode mode, BlockPos start, PlacementPick pick, InteractionHand hand) {
        var conn = mc.getConnection();
        PlacementContext context =
                new PlacementContext(mode, start, pick.target(), pick.clickedBlock(), pick.direction(), hand);
        if (conn != null) {
            var payload = context.toPayload();
            ClientPlayNetworking.send(payload);
        }
        ShapeBuildState.clearPlacementStart();
        armCooldown();
    }

    public static void onMultipointUseInput(Minecraft mc, InteractionHand hand) {
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesMultiPointShape()) {
            return;
        }
        ItemStack stack = mc.player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BlockItem)) {
            return;
        }

        @Nullable BlockHitResult blockHit = null;
        if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            blockHit = bhr;
        }

        if (ShapeBuildState.hasPlacementStart()
                && ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.PLACE_BLOCK) {
            if (!mayFinishSecondPlaceCornerNow()) {
                return;
            }
            BlockPos start = ShapeBuildState.placementStart();
            Optional<PlacementPick> pickOpt = resolveSecondPlacePick(mc, start, mode);
            if (pickOpt.isEmpty()) {
                return;
            }
            sendPlacePayload(mc, mode, start, pickOpt.get(), hand);
            return;
        }

        if (ShapeBuildState.hasPlacementStart()
                && ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.BREAK_BLOCK) {
            cancelSessionForMismatchedInput(false);
            armCooldown();
            return;
        }

        if (!ShapeBuildState.hasPlacementStart()) {
            if (!useButtonRisingEdgeThisTick) {
                return;
            }
            Optional<PlacementPick> longPick = firstPlacePick(mc, blockHit);
            if (longPick.isPresent()) {
                ShapeBuildState.setPlacementStart(longPick.get().target(), ShapeBuildState.BuildChainKind.PLACE_BLOCK);
                onRightAnchorCommitted();
            } else {
                if (blockHit == null || mc.level == null || mc.level.getBlockState(blockHit.getBlockPos()).isAir()) {
                    return;
                }
                BlockPos clicked = blockHit.getBlockPos();
                BlockPos target = clicked.relative(blockHit.getDirection());
                ShapeBuildState.setPlacementStart(target, ShapeBuildState.BuildChainKind.PLACE_BLOCK);
                onRightAnchorCommitted();
            }
            armCooldown();
        }
    }

    public static InteractionResult onLeftClickBlock(BlockPos pos) {
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesQuickBuild() || mode == ShapeMode.SINGLE) {
            return InteractionResult.PASS;
        }
        Minecraft mc = Minecraft.getInstance();

        if (ShapeBuildState.hasPlacementStart()) {
            if (ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.PLACE_BLOCK) {
                cancelSessionForMismatchedInput(true);
                armCooldown();
                return InteractionResult.FAIL;
            }
        }

        if (onCooldown()) {
            return InteractionResult.PASS;
        }

        if (ShapeBuildState.hasPlacementStart()
                && ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.BREAK_BLOCK) {
            BlockPos start = ShapeBuildState.placementStart();
            Optional<BlockPos> endOpt = PlacementRayHelper.pickDestroySecondCorner(mc, start, mode);
            if (endOpt.isEmpty()) {
                return InteractionResult.PASS;
            }
            var conn = mc.getConnection();
            if (conn != null) {
                var payload = new ShapeDestroyPayload(mode.ordinal(), start, endOpt.get());
                ClientPlayNetworking.send(payload);
            }
            ShapeBuildState.clearPlacementStart();
            armCooldown();
            return InteractionResult.FAIL;
        }

        Optional<BlockPos> solidStart = PlacementRayHelper.pickSolidUnderCrosshair(mc);
        BlockPos anchor = solidStart.orElse(pos);
        ShapeBuildState.setPlacementStart(anchor, ShapeBuildState.BuildChainKind.BREAK_BLOCK);
        armCooldown();
        return InteractionResult.FAIL;
    }
}
