package dev.easybuild.client;

import dev.easybuild.ShapeMode;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;

/**
 * Intercepts right-click block use for multipoint mode so vanilla use-item packet flow is suppressed.
 */
public final class ClientInputEvents {
    private ClientInputEvents() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!world.isClientSide()) {
                return InteractionResult.PASS;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null) {
                return InteractionResult.PASS;
            }
            ShapeMode mode = ShapeBuildState.mode();
            if (!mode.usesMultiPointShape()) {
                return InteractionResult.PASS;
            }
            if (!(mc.player.getItemInHand(hand).getItem() instanceof BlockItem)) {
                return InteractionResult.PASS;
            }
            // Actual two-corner placement input is handled from key clicks in client tick pre.
            // Keep this callback only as a vanilla-use suppressor in multipoint mode.
            return InteractionResult.FAIL;
        });
    }
}
