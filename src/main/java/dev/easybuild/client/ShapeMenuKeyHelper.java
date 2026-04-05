package dev.easybuild.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import org.lwjgl.glfw.GLFW;

/**
 * While a {@link net.minecraft.client.gui.screens.Screen} is open, vanilla does not refresh {@link KeyMapping} hold
 * state for that binding after {@link Minecraft#setScreen} runs {@link KeyMapping#releaseAll()}. Use GLFW for the
 * real key / mouse button instead; {@link InputConstants.Type#SCANCODE} bindings fall back to {@link KeyMapping#isDown()}
 * on the open tick only (see {@link ShapeModeWheelScreen} latch).
 */
public final class ShapeMenuKeyHelper {
    private ShapeMenuKeyHelper() {
    }

    /** True if the bound key or mouse button is physically held (ignores {@link KeyMapping} state). */
    public static boolean isPhysicallyDown(KeyMapping mapping) {
        if (mapping == null) {
            return true;
        }
        long win = Minecraft.getInstance().getWindow().handle();
        InputConstants.Key key = mapping.getKey();
        return switch (key.getType()) {
            case KEYSYM -> GLFW.glfwGetKey(win, key.getValue()) == GLFW.GLFW_PRESS;
            case MOUSE -> GLFW.glfwGetMouseButton(win, key.getValue()) == GLFW.GLFW_PRESS;
            case SCANCODE -> false;
        };
    }

    /**
     * Open the menu from {@link ClientGameEvents}: {@link KeyMapping#isDown()} is true on the same tick as the initial
     * press; after that, only physical polling stays accurate while the key stays down.
     */
    public static boolean shouldOpenShapeMenu(KeyMapping mapping) {
        if (mapping == null) {
            return true;
        }
        return mapping.isDown() || isPhysicallyDown(mapping);
    }
}
