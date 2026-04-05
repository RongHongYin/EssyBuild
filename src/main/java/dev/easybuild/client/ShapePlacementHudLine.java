package dev.easybuild.client;

import java.util.Optional;

import dev.easybuild.ShapeMode;
import dev.easybuild.ShapePlanner;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * HUD / wheel line: {@code 放置}{@code <mode>}{@code 方块 (…)} with accent-colored mode name (reference UI).
 */
public final class ShapePlacementHudLine {
    /** Warm gold for mode name, similar to in-game accent in reference screenshots. */
    public static final int MODE_NAME_COLOR = 0xFFFCA80E;

    private static final Style ACCENT = Style.EMPTY.withColor(MODE_NAME_COLOR);

    private ShapePlacementHudLine() {
    }

    public static MutableComponent forWheelHover(ShapeMode mode) {
        if (mode == ShapeMode.DISABLED) {
            return Component.translatable("easybuild.hud.wheel_hover.disabled");
        }
        if (mode == ShapeMode.SINGLE) {
            return lineForSingle();
        }
        if (mode == ShapeMode.LINE_AXIS || mode == ShapeMode.LINE_FREE) {
            return lineForLineMode(mode, 1L);
        }
        if (mode == ShapeMode.FLOOR || mode == ShapeMode.WALL) {
            return lineForRectMode(mode, 1, 1, 1);
        }
        return lineForSingle();
    }

    public static MutableComponent fromPreview(Minecraft mc) {
        ShapeMode mode = ShapeBuildState.mode();
        if (mode == ShapeMode.DISABLED) {
            return Component.empty();
        }
        if (mode == ShapeMode.SINGLE) {
            return lineForSingle();
        }
        if (!ShapeBuildState.hasPlacementStart()) {
            return forWheelHover(mode);
        }
        BlockPos start = ShapeBuildState.placementStart();
        Optional<BlockPos> targetOpt =
                ShapeBuildState.chainKind() == ShapeBuildState.BuildChainKind.BREAK_BLOCK
                        ? PlacementRayHelper.pickDestroySecondCorner(mc, start, mode)
                        : PlacementRayHelper.pickQuickBuildSecond(mc, start, mode).map(PlacementPick::target);
        if (targetOpt.isEmpty()) {
            MutableComponent out = prefixThroughModeName(mode);
            out.append(Component.translatable("easybuild.hud.formula.no_target"));
            return out;
        }
        return fromAnchorAndTarget(mode, start, targetOpt.get());
    }

    private static MutableComponent fromAnchorAndTarget(ShapeMode mode, BlockPos a, BlockPos b) {
        long total = ShapePlanner.fullRegionSize(mode, a, b);
        BlockPos t = ShapePlanner.clampedTarget(a, b);
        return switch (mode) {
            case LINE_AXIS, LINE_FREE -> lineForLineMode(mode, total);
            case FLOOR -> {
                int x0 = Math.min(a.getX(), t.getX());
                int x1 = Math.max(a.getX(), t.getX());
                int z0 = Math.min(a.getZ(), t.getZ());
                int z1 = Math.max(a.getZ(), t.getZ());
                int w = x1 - x0 + 1;
                int d = z1 - z0 + 1;
                yield lineForRectMode(mode, w, d, total);
            }
            case WALL -> {
                int dx = Math.abs(t.getX() - a.getX());
                int dz = Math.abs(t.getZ() - a.getZ());
                if (dx <= dz) {
                    int y0 = Math.min(a.getY(), t.getY());
                    int y1 = Math.max(a.getY(), t.getY());
                    int z0 = Math.min(a.getZ(), t.getZ());
                    int z1 = Math.max(a.getZ(), t.getZ());
                    yield lineForRectMode(mode, y1 - y0 + 1, z1 - z0 + 1, total);
                }
                int x0 = Math.min(a.getX(), t.getX());
                int x1 = Math.max(a.getX(), t.getX());
                int y0 = Math.min(a.getY(), t.getY());
                int y1 = Math.max(a.getY(), t.getY());
                yield lineForRectMode(mode, x1 - x0 + 1, y1 - y0 + 1, total);
            }
            default -> lineForRectMode(mode, 1, 1, total);
        };
    }

    private static MutableComponent lineForSingle() {
        MutableComponent out = prefixThroughModeName(ShapeMode.SINGLE);
        out.append(Component.translatable("easybuild.hud.formula.single"));
        return out;
    }

    private static MutableComponent lineForLineMode(ShapeMode mode, long lenOrTotal) {
        String s = Long.toString(lenOrTotal);
        MutableComponent out = prefixThroughModeName(mode);
        out.append(
                Component.translatable(
                        "easybuild.hud.formula.line",
                        Component.literal(s),
                        Component.literal(s)));
        return out;
    }

    private static MutableComponent lineForRectMode(ShapeMode mode, int w, int h, long total) {
        MutableComponent out = prefixThroughModeName(mode);
        out.append(
                Component.translatable(
                        "easybuild.hud.formula.rect",
                        Component.literal(Integer.toString(w)),
                        Component.literal(Integer.toString(h)),
                        Component.literal(Long.toString(total))));
        return out;
    }

    private static MutableComponent prefixThroughModeName(ShapeMode mode) {
        MutableComponent out = Component.empty();
        out.append(Component.translatable("easybuild.hud.place_prefix"));
        out.append(Component.translatable(modeNameKey(mode)).withStyle(ACCENT));
        out.append(Component.translatable("easybuild.hud.place_suffix"));
        return out;
    }

    private static String modeNameKey(ShapeMode mode) {
        return "easybuild.hud.mode_name." + mode.getSerializedName();
    }
}
