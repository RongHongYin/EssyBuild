package dev.easybuild;

import dev.easybuild.client.ClientGameEvents;
import dev.easybuild.client.ClientInputEvents;
import dev.easybuild.client.EasyBuildClientSetup;
import dev.easybuild.client.ShapePreviewRenderer;
import net.fabricmc.api.ClientModInitializer;

public final class EasyBuildModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EasyBuildClientSetup.registerKeys();
        ClientGameEvents.register();
        ClientInputEvents.register();
        ShapePreviewRenderer.register();
    }
}
