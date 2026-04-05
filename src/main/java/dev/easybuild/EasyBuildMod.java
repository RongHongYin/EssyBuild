package dev.easybuild;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.easybuild.network.EasyBuildStateSyncHandler;
import dev.easybuild.network.EasyBuildStateSyncPayload;
import dev.easybuild.network.ShapeDestroyHandler;
import dev.easybuild.network.ShapeDestroyPayload;
import dev.easybuild.network.ShapePlacementHandler;
import dev.easybuild.network.ShapePlacementPayload;
import dev.easybuild.server.QuickBuildServerEvents;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(EasyBuildMod.MOD_ID)
public final class EasyBuildMod {
    public static final String MOD_ID = "easybuild";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EasyBuildMod(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(EasyBuildMod::registerPayloads);
        NeoForge.EVENT_BUS.register(QuickBuildServerEvents.class);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var reg = event.registrar("1");
        reg.playToServer(ShapePlacementPayload.TYPE, ShapePlacementPayload.STREAM_CODEC, ShapePlacementHandler::handle);
        reg.playToServer(ShapeDestroyPayload.TYPE, ShapeDestroyPayload.STREAM_CODEC, ShapeDestroyHandler::handle);
        reg.playToServer(
                EasyBuildStateSyncPayload.TYPE,
                EasyBuildStateSyncPayload.STREAM_CODEC,
                EasyBuildStateSyncHandler::handle);
    }
}
