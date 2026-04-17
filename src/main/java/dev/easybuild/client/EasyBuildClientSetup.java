package dev.easybuild.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class EasyBuildClientSetup {
    public static final KeyMapping OPEN_MODE_WHEEL = new KeyMapping(
            "key.easybuild.open_mode_wheel",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT,
            KeyMapping.Category.MISC);

    private EasyBuildClientSetup() {
    }

    public static void registerKeys() {
        KeyBindingHelper.registerKeyBinding(OPEN_MODE_WHEEL);
    }
}
