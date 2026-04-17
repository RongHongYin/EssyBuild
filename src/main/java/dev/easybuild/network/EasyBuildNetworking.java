package dev.easybuild.network;

import dev.easybuild.server.ServerQuickBuildState;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class EasyBuildNetworking {
    private EasyBuildNetworking() {
    }

    public static void registerServerReceivers() {
        PayloadTypeRegistry.playC2S().register(ShapePlacementPayload.TYPE, ShapePlacementPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ShapeDestroyPayload.TYPE, ShapeDestroyPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(EasyBuildStateSyncPayload.TYPE, EasyBuildStateSyncPayload.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ShapePlacementPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> ShapePlacementHandler.handle(payload, player));
        });
        ServerPlayNetworking.registerGlobalReceiver(ShapeDestroyPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> ShapeDestroyHandler.handle(payload, player));
        });
        ServerPlayNetworking.registerGlobalReceiver(EasyBuildStateSyncPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> EasyBuildStateSyncHandler.handle(payload, player));
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            server.execute(() -> ServerQuickBuildState.remove(handler.player));
        });
    }
}
