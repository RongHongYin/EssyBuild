package dev.easybuild;

import dev.easybuild.client.ClientGameEvents;
import dev.easybuild.client.ClientInputEvents;
import dev.easybuild.client.EasyBuildClientSetup;
import dev.easybuild.client.ShapePreviewRenderer;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = EasyBuildMod.MOD_ID, dist = Dist.CLIENT)
public final class EasyBuildModClient {
    public EasyBuildModClient(ModContainer container) {
        container.getEventBus().addListener(EasyBuildClientSetup::registerKeys);
        NeoForge.EVENT_BUS.register(ClientGameEvents.class);
        NeoForge.EVENT_BUS.register(ClientInputEvents.class);
        NeoForge.EVENT_BUS.register(ShapePreviewRenderer.class);
    }
}
