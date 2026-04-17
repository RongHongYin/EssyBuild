package dev.easybuild.network;

import dev.easybuild.server.ServerQuickBuildState;

import net.minecraft.server.level.ServerPlayer;

public final class EasyBuildStateSyncHandler {
    private EasyBuildStateSyncHandler() {
    }

    public static void handle(EasyBuildStateSyncPayload payload, ServerPlayer player) {
        ServerQuickBuildState.applySync(player, payload);
    }
}
