package dev.easybuild.network;

import dev.easybuild.building.EasyBuildStructureBuilder;
import dev.easybuild.building.PlacementContext;

import net.minecraft.server.level.ServerPlayer;

public final class ShapePlacementHandler {
    private ShapePlacementHandler() {
    }

    public static void handle(ShapePlacementPayload payload, ServerPlayer player) {
        if (!player.isAlive()) {
            return;
        }
        PlacementContext.fromPayload(payload).ifPresent(context -> EasyBuildStructureBuilder.onContextReceived(player, context));
    }
}
