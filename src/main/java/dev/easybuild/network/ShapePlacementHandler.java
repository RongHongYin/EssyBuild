package dev.easybuild.network;

import dev.easybuild.building.EasyBuildStructureBuilder;
import dev.easybuild.building.PlacementContext;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ShapePlacementHandler {
    private ShapePlacementHandler() {
    }

    public static void handle(ShapePlacementPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player) || !player.isAlive()) {
                return;
            }
            PlacementContext.fromPayload(payload).ifPresent(context -> EasyBuildStructureBuilder.onContextReceived(player, context));
        });
    }
}
