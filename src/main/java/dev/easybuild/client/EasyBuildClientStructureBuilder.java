package dev.easybuild.client;

import java.util.Optional;

import dev.easybuild.ShapeMode;
import dev.easybuild.building.PlacementContext;
import dev.easybuild.network.ShapeDestroyPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import org.jspecify.annotations.Nullable;

/**
 * Multipoint place (right + block) is handled from
 * {@link net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered} so vanilla never opens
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
            conn.send(context.toPayload().toVanillaServerbound());
        }
        ShapeBuildState.clearPlacementStart();
        armCooldown();
    }

    /**
     * Full multipoint place flow; called after {@link InputEvent.InteractionKeyMappingTriggered} is canceled so no
     * vanilla use packet is sent.
     */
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

    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesQuickBuild() || mode == ShapeMode.SINGLE) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        BlockPos pos = event.getPos();

        if (ShapeBuildState.hasPlacementStart()) {
            if (ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.PLACE_BLOCK) {
                cancelSessionForMismatchedInput(true);
                event.setCanceled(true);
                event.setUseBlock(TriState.FALSE);
                armCooldown();
                return;
            }
        }

        if (onCooldown()) {
            return;
        }

        if (ShapeBuildState.hasPlacementStart()
                && ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.BREAK_BLOCK) {
            BlockPos start = ShapeBuildState.placementStart();
            Optional<BlockPos> endOpt = PlacementRayHelper.pickDestroySecondCorner(mc, start, mode);
            if (endOpt.isEmpty()) {
                return;
            }
            var conn = mc.getConnection();
            event.setCanceled(true);
            event.setUseBlock(TriState.FALSE);
            if (conn != null) {
                conn.send(new ShapeDestroyPayload(mode.ordinal(), start, endOpt.get()).toVanillaServerbound());
            }
            ShapeBuildState.clearPlacementStart();
            armCooldown();
            return;
        }

        Optional<BlockPos> solidStart = PlacementRayHelper.pickSolidUnderCrosshair(mc);
        BlockPos anchor = solidStart.orElse(pos);
        ShapeBuildState.setPlacementStart(anchor, ShapeBuildState.BuildChainKind.BREAK_BLOCK);
        event.setCanceled(true);
        event.setUseBlock(TriState.FALSE);
        armCooldown();
    }
}
