package dev.easybuild.server;

import dev.easybuild.ShapeMode;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class QuickBuildServerEvents {
    private QuickBuildServerEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ServerQuickBuildState.remove(sp);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }
        ShapeMode mode = ServerQuickBuildState.get(player).mode();
        if (!mode.usesMultiPointShape()) {
            return;
        }
        ServerQuickBuildState.Snapshot snap = ServerQuickBuildState.get(player);
        if (!snap.hasStart()) {
            event.setCanceled(true);
            event.setUseBlock(TriState.FALSE);
            return;
        }
        if (snap.placeSelecting()) {
            ServerQuickBuildState.clearPlacementStart(player);
            event.setCanceled(true);
            event.setUseBlock(TriState.FALSE);
            return;
        }
        if (snap.breakSelecting()) {
            event.setCanceled(true);
            event.setUseBlock(TriState.FALSE);
        }
    }
}
