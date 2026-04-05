package dev.easybuild.network;

import dev.easybuild.building.EasyBuildStructureBuilder;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ShapeDestroyHandler {
    private ShapeDestroyHandler() {
    }

    public static void handle(ShapeDestroyPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(
                () -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        EasyBuildStructureBuilder.onDestroyReceived(player, payload);
                    }
                });
    }
}
