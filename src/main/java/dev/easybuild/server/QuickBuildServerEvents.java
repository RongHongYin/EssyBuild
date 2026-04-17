package dev.easybuild.server;

import dev.easybuild.ShapeMode;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

public final class QuickBuildServerEvents {
    private QuickBuildServerEvents() {
    }

    public static void register() {
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (world.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.PASS;
            }
            return onLeftClickBlock(serverPlayer);
        });
    }

    private static InteractionResult onLeftClickBlock(ServerPlayer player) {
        ShapeMode mode = ServerQuickBuildState.get(player).mode();
        if (!mode.usesMultiPointShape()) {
            return InteractionResult.PASS;
        }
        ServerQuickBuildState.Snapshot snap = ServerQuickBuildState.get(player);
        if (!snap.hasStart()) {
            return InteractionResult.FAIL;
        }
        if (snap.placeSelecting()) {
            ServerQuickBuildState.clearPlacementStart(player);
            return InteractionResult.FAIL;
        }
        if (snap.breakSelecting()) {
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }
}
