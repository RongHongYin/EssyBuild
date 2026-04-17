package dev.easybuild;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.easybuild.network.EasyBuildNetworking;
import dev.easybuild.server.QuickBuildServerEvents;
import net.fabricmc.api.ModInitializer;

public final class EasyBuildMod implements ModInitializer {
    public static final String MOD_ID = "easybuild";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        EasyBuildNetworking.registerServerReceivers();
        QuickBuildServerEvents.register();
    }
}
