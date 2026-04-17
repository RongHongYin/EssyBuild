package dev.easybuild.client;

import net.minecraft.client.KeyMapping;

/**
 * Key helper for opening and holding the shape menu.
 */
public final class ShapeMenuKeyHelper {
    private ShapeMenuKeyHelper() {
    }

    /** True if the bound key is held according to KeyMapping state. */
    public static boolean isPhysicallyDown(KeyMapping mapping) {
        if (mapping == null) {
            return true;
        }
        return mapping.isDown();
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
