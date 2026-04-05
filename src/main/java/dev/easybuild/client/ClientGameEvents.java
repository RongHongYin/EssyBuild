package dev.easybuild.client;

import dev.easybuild.ShapeMode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class ClientGameEvents {
    private static boolean pauseWasOpen;
    private static boolean sentJoinStateSync;

    private ClientGameEvents() {
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        EasyBuildClientStructureBuilder.onLeftClickBlock(event);
    }

    /**
     * Run before vanilla handles attack so {@link net.minecraft.client.KeyMapping#consumeClick} still sees the swing
     * when clearing a place-chain session on air (no {@code LeftClickBlock}).
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            EasyBuildClientStructureBuilder.beginClientTickForPlaceInput(mc);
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

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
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
