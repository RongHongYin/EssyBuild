package dev.easybuild.client;

import dev.easybuild.network.EasyBuildStateSyncPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class ClientQuickBuildSync {
    private ClientQuickBuildSync() {
    }

    public static void sendIfInGame() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        BlockPos start = ShapeBuildState.placementStart();
        boolean has = start != null;
        int src = has ? ShapeBuildState.chainKind().ordinal() : 0;
        mc.getConnection()
                .send(
                        new EasyBuildStateSyncPayload(
                                        ShapeBuildState.mode().ordinal(),
                                        has,
                                        has ? start : BlockPos.ZERO,
                                        src)
                                .toVanillaServerbound());
    }
}
