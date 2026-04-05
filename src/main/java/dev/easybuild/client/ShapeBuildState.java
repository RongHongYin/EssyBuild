package dev.easybuild.client;

import org.jspecify.annotations.Nullable;

import dev.easybuild.ShapeMode;

import net.minecraft.core.BlockPos;

/**
 * Client quick-build session (Effortless-style): first pick opens a chain of type {@link BuildChainKind}; only the same
 * input kind may add the second pick. A different kind clears the session (with feedback on the client).
 */
public final class ShapeBuildState {
    /**
     * Which interaction started the current two-corner session. Ordinals 0–2 are synced to the server — do not reorder.
     */
    public enum BuildChainKind {
        NONE,
        /** Left / attack: break-range selection (two attack picks). */
        BREAK_BLOCK,
        /** Right + block item: placement selection (two use picks). */
        PLACE_BLOCK
    }

    private static ShapeMode mode = ShapeMode.DISABLED;
    private static @Nullable BlockPos placementStart;
    private static BuildChainKind chainKind = BuildChainKind.NONE;

    private ShapeBuildState() {
    }

    public static ShapeMode mode() {
        return mode;
    }

    public static void setMode(ShapeMode newMode) {
        mode = newMode;
        placementStart = null;
        chainKind = BuildChainKind.NONE;
        ClientQuickBuildSync.sendIfInGame();
        EasyBuildClientStructureBuilder.resetPlaceInputGate();
    }

    public static BuildChainKind chainKind() {
        return chainKind;
    }

    public static @Nullable BlockPos placementStart() {
        return placementStart;
    }

    public static boolean hasPlacementStart() {
        return placementStart != null;
    }

    public static void setPlacementStart(BlockPos pos, BuildChainKind kind) {
        placementStart = pos;
        chainKind = kind;
        ClientQuickBuildSync.sendIfInGame();
        if (kind != BuildChainKind.PLACE_BLOCK) {
            EasyBuildClientStructureBuilder.resetPlaceInputGate();
        }
    }

    public static void clearPlacementStart() {
        placementStart = null;
        chainKind = BuildChainKind.NONE;
        ClientQuickBuildSync.sendIfInGame();
        EasyBuildClientStructureBuilder.resetPlaceInputGate();
    }
}
