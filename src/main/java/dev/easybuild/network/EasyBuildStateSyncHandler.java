package dev.easybuild.network;

import dev.easybuild.server.ServerQuickBuildState;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class EasyBuildStateSyncHandler {
    private EasyBuildStateSyncHandler() {
    }

    public static void handle(EasyBuildStateSyncPayload payload, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) {
            ServerQuickBuildState.applySync(player, payload);
        }
    }
}
