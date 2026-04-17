package dev.easybuild.client;

import dev.easybuild.ShapeMode;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.HitResult;

public final class ClientGameEvents {
    private static boolean pauseWasOpen;
    private static boolean sentJoinStateSync;

    private ClientGameEvents() {
    }

    public static void register() {
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (!world.isClientSide()) {
                return InteractionResult.PASS;
            }
            return EasyBuildClientStructureBuilder.onLeftClickBlock(pos);
        });
        ClientTickEvents.START_CLIENT_TICK.register(ClientGameEvents::onClientTickPre);
        ClientTickEvents.END_CLIENT_TICK.register(ClientGameEvents::onClientTick);
    }

    /**
     * Run before vanilla handles attack so {@link net.minecraft.client.KeyMapping#consumeClick} still sees the swing
     * when clearing a place-chain session on air (no {@code LeftClickBlock}).
     */
    public static void onClientTickPre(Minecraft mc) {
        if (mc.player != null) {
            EasyBuildClientStructureBuilder.beginClientTickForPlaceInput(mc);
            EasyBuildClientStructureBuilder.handleUseKeyClicks(mc);
        }
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return;
        }
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesMultiPointShape()
                || !ShapeBuildState.hasPlacementStart()
                || ShapeBuildState.chainKind() != ShapeBuildState.BuildChainKind.PLACE_BLOCK) {
            return;
        }
        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            return;
        }
        if (mc.options.keyAttack.consumeClick()) {
            ShapeBuildState.clearPlacementStart();
        }
    }

    public static void onClientTick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            sentJoinStateSync = false;
            return;
        }

        if (mc.getConnection() != null && !sentJoinStateSync) {
            ClientQuickBuildSync.sendIfInGame();
            sentJoinStateSync = true;
        }

        ShapeMode mode = ShapeBuildState.mode();

        EasyBuildClientStructureBuilder.tickInputCooldown(mc);

        boolean pauseOpen = mc.screen instanceof PauseScreen;
        if (pauseOpen) {
            if (!pauseWasOpen) {
                ShapeBuildState.clearPlacementStart();
            }
            pauseWasOpen = true;
        } else {
            pauseWasOpen = false;
        }

        // Hold mode key (default Left Alt): panel opens while down; release closes via screen tick.
        if (mc.screen == null && ShapeMenuKeyHelper.shouldOpenShapeMenu(EasyBuildClientSetup.OPEN_MODE_WHEEL)) {
            mc.setScreen(new ShapeModeWheelScreen(EasyBuildClientSetup.OPEN_MODE_WHEEL));
        }

        if (mode == ShapeMode.DISABLED) {
            return;
        }
        mc.player.displayClientMessage(ShapePlacementHudLine.fromPreview(mc), true);
    }
}
