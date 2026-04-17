package dev.easybuild.network;

import dev.easybuild.building.EasyBuildStructureBuilder;

import net.minecraft.server.level.ServerPlayer;

public final class ShapeDestroyHandler {
    private ShapeDestroyHandler() {
    }

    public static void handle(ShapeDestroyPayload payload, ServerPlayer player) {
        EasyBuildStructureBuilder.onDestroyReceived(player, payload);
    }
}
