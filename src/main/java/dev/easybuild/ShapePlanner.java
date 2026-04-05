package dev.easybuild;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

public final class ShapePlanner {
    /** Large span per axis between anchor and target (clamped before {@link #compute}). */
    private static final int MAX_SPAN = 65536;

    /** Inclusive integer block bounds of the full shape (same geometry as {@link #compute}). */
    public record BlockBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    private ShapePlanner() {
    }

    /** Axis-aligned bounds of every cell in {@link #compute}(mode, anchor, target) without building the list. */
    public static BlockBounds inclusiveShapeBounds(ShapeMode mode, BlockPos anchor, BlockPos target) {
        if (mode == ShapeMode.DISABLED) {
            return pointBounds(anchor);
        }
        BlockPos t = clampTarget(anchor, target);
        return switch (mode) {
            case SINGLE -> pointBounds(t);
            case LINE_AXIS -> lineAxisBounds(anchor, t);
            case LINE_FREE -> spanBounds(anchor, t);
            case FLOOR -> floorBounds(anchor, t);
            case WALL -> wallBounds(anchor, t);
            case DISABLED -> pointBounds(anchor);
        };
    }

    private static BlockBounds pointBounds(BlockPos p) {
        int x = p.getX();
        int y = p.getY();
        int z = p.getZ();
        return new BlockBounds(x, y, z, x, y, z);
    }

    private static BlockBounds spanBounds(BlockPos a, BlockPos b) {
        return new BlockBounds(
                Math.min(a.getX(), b.getX()),
                Math.min(a.getY(), b.getY()),
                Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()),
                Math.max(a.getY(), b.getY()),
                Math.max(a.getZ(), b.getZ()));
    }

    private static BlockBounds floorBounds(BlockPos a, BlockPos b) {
        int y = a.getY();
        int x0 = Math.min(a.getX(), b.getX());
        int x1 = Math.max(a.getX(), b.getX());
        int z0 = Math.min(a.getZ(), b.getZ());
        int z1 = Math.max(a.getZ(), b.getZ());
        return new BlockBounds(x0, y, z0, x1, y, z1);
    }

    private static BlockBounds wallBounds(BlockPos a, BlockPos b) {
        int dx = Math.abs(b.getX() - a.getX());
        int dz = Math.abs(b.getZ() - a.getZ());
        if (dx <= dz) {
            int x = a.getX();
            int y0 = Math.min(a.getY(), b.getY());
            int y1 = Math.max(a.getY(), b.getY());
            int z0 = Math.min(a.getZ(), b.getZ());
            int z1 = Math.max(a.getZ(), b.getZ());
            return new BlockBounds(x, y0, z0, x, y1, z1);
        }
        int z = a.getZ();
        int x0 = Math.min(a.getX(), b.getX());
        int x1 = Math.max(a.getX(), b.getX());
        int y0 = Math.min(a.getY(), b.getY());
        int y1 = Math.max(a.getY(), b.getY());
        return new BlockBounds(x0, y0, z, x1, y1, z);
    }

    private static BlockBounds lineAxisBounds(BlockPos a, BlockPos b) {
        int dx = b.getX() - a.getX();
        int dy = b.getY() - a.getY();
        int dz = b.getZ() - a.getZ();
        int ax = Math.abs(dx);
        int ay = Math.abs(dy);
        int az = Math.abs(dz);
        if (ax >= ay && ax >= az) {
            int x0 = Math.min(a.getX(), b.getX());
            int x1 = Math.max(a.getX(), b.getX());
            return new BlockBounds(x0, a.getY(), a.getZ(), x1, a.getY(), a.getZ());
        }
        if (ay >= ax && ay >= az) {
            int y0 = Math.min(a.getY(), b.getY());
            int y1 = Math.max(a.getY(), b.getY());
            return new BlockBounds(a.getX(), y0, a.getZ(), a.getX(), y1, a.getZ());
        }
        int z0 = Math.min(a.getZ(), b.getZ());
        int z1 = Math.max(a.getZ(), b.getZ());
        return new BlockBounds(a.getX(), a.getY(), z0, a.getX(), a.getY(), z1);
    }

    /**
     * Clamped opposite corner (same geometry as {@link #compute}); exposed for client HUD without building the full list.
     */
    public static BlockPos clampedTarget(BlockPos anchor, BlockPos target) {
        return clampTarget(anchor, target);
    }

    /**
     * Block count for the shape (uncapped; uses {@code long} so large floors/walls do not overflow {@code int}).
     */
    public static long fullRegionSize(ShapeMode mode, BlockPos anchor, BlockPos target) {
        if (mode == ShapeMode.DISABLED) {
            return 0;
        }
        BlockPos t = clampTarget(anchor, target);
        return switch (mode) {
            case SINGLE -> 1;
            case LINE_AXIS -> lineAxisSize(anchor, t);
            case LINE_FREE -> lineFreeSize(anchor, t);
            case FLOOR -> floorVolume(anchor, t);
            case WALL -> wallVolume(anchor, t);
            default -> 0;
        };
    }

    private static long floorVolume(BlockPos a, BlockPos b) {
        int x0 = Math.min(a.getX(), b.getX());
        int x1 = Math.max(a.getX(), b.getX());
        int z0 = Math.min(a.getZ(), b.getZ());
        int z1 = Math.max(a.getZ(), b.getZ());
        return (long) (x1 - x0 + 1) * (long) (z1 - z0 + 1);
    }

    private static long wallVolume(BlockPos a, BlockPos b) {
        int dx = Math.abs(b.getX() - a.getX());
        int dz = Math.abs(b.getZ() - a.getZ());
        if (dx <= dz) {
            int y0 = Math.min(a.getY(), b.getY());
            int y1 = Math.max(a.getY(), b.getY());
            int z0 = Math.min(a.getZ(), b.getZ());
            int z1 = Math.max(a.getZ(), b.getZ());
            return (long) (y1 - y0 + 1) * (long) (z1 - z0 + 1);
        }
        int x0 = Math.min(a.getX(), b.getX());
        int x1 = Math.max(a.getX(), b.getX());
        int y0 = Math.min(a.getY(), b.getY());
        int y1 = Math.max(a.getY(), b.getY());
        return (long) (x1 - x0 + 1) * (long) (y1 - y0 + 1);
    }

    private static long lineAxisSize(BlockPos a, BlockPos b) {
        int adx = Math.abs(b.getX() - a.getX());
        int ady = Math.abs(b.getY() - a.getY());
        int adz = Math.abs(b.getZ() - a.getZ());
        return (long) Math.max(adx, Math.max(ady, adz)) + 1L;
    }

    /** Same voxel count as {@link #line} would return, without allocating the list. */
    private static long lineFreeSize(BlockPos a, BlockPos b) {
        double dx = b.getX() - a.getX();
        double dy = b.getY() - a.getY();
        double dz = b.getZ() - a.getZ();
        int steps = (int) Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        if (steps == 0) {
            return 1;
        }
        long count = 0;
        BlockPos prev = null;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            int x = (int) Math.round(a.getX() + dx * t);
            int y = (int) Math.round(a.getY() + dy * t);
            int z = (int) Math.round(a.getZ() + dz * t);
            BlockPos p = new BlockPos(x, y, z);
            if (prev == null || !prev.equals(p)) {
                count++;
                prev = p;
            }
        }
        return count;
    }

    public static List<BlockPos> compute(ShapeMode mode, BlockPos anchor, BlockPos target) {
        if (mode == ShapeMode.DISABLED) {
            return List.of();
        }
        BlockPos t = clampTarget(anchor, target);
        return switch (mode) {
            case SINGLE -> List.of(t);
            case LINE_AXIS -> lineAxis(anchor, t);
            case LINE_FREE -> line(anchor, t);
            case FLOOR -> floorRect(anchor, t);
            case WALL -> wall(anchor, t);
            case DISABLED -> List.of();
        };
    }

    private static BlockPos clampTarget(BlockPos anchor, BlockPos target) {
        int dx = Mth.clamp(target.getX() - anchor.getX(), -MAX_SPAN, MAX_SPAN);
        int dy = Mth.clamp(target.getY() - anchor.getY(), -MAX_SPAN, MAX_SPAN);
        int dz = Mth.clamp(target.getZ() - anchor.getZ(), -MAX_SPAN, MAX_SPAN);
        return anchor.offset(dx, dy, dz);
    }

    private static ArrayList<BlockPos> newPosList(long estimatedSize) {
        if (estimatedSize <= 0L || estimatedSize > (long) Integer.MAX_VALUE - 8L) {
            return new ArrayList<>();
        }
        return new ArrayList<>((int) estimatedSize);
    }

    /** Vertical rectangle: fixed X (YZ sheet) if |Δx| ≤ |Δz|, else fixed Z (XY sheet). */
    private static List<BlockPos> wall(BlockPos a, BlockPos b) {
        int dx = Math.abs(b.getX() - a.getX());
        int dz = Math.abs(b.getZ() - a.getZ());
        if (dx <= dz) {
            int x = a.getX();
            int y0 = Math.min(a.getY(), b.getY());
            int y1 = Math.max(a.getY(), b.getY());
            int z0 = Math.min(a.getZ(), b.getZ());
            int z1 = Math.max(a.getZ(), b.getZ());
            long est = (long) (y1 - y0 + 1) * (long) (z1 - z0 + 1);
            List<BlockPos> out = newPosList(est);
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    out.add(new BlockPos(x, y, z));
                }
            }
            return out;
        }
        int z = a.getZ();
        int x0 = Math.min(a.getX(), b.getX());
        int x1 = Math.max(a.getX(), b.getX());
        int y0 = Math.min(a.getY(), b.getY());
        int y1 = Math.max(a.getY(), b.getY());
        long est = (long) (x1 - x0 + 1) * (long) (y1 - y0 + 1);
        List<BlockPos> out = newPosList(est);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                out.add(new BlockPos(x, y, z));
            }
        }
        return out;
    }

    /** Horizontal rectangle on the anchor's Y layer only; second pick X/Z set span, target Y is ignored. */
    private static List<BlockPos> floorRect(BlockPos a, BlockPos b) {
        int y = a.getY();
        int x0 = Math.min(a.getX(), b.getX());
        int z0 = Math.min(a.getZ(), b.getZ());
        int x1 = Math.max(a.getX(), b.getX());
        int z1 = Math.max(a.getZ(), b.getZ());
        long est = (long) (x1 - x0 + 1) * (long) (z1 - z0 + 1);
        List<BlockPos> out = newPosList(est);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                out.add(new BlockPos(x, y, z));
            }
        }
        return out;
    }

    /** Only one axis differs from anchor; choose the axis with largest |Δ|. */
    private static List<BlockPos> lineAxis(BlockPos a, BlockPos b) {
        int dx = b.getX() - a.getX();
        int dy = b.getY() - a.getY();
        int dz = b.getZ() - a.getZ();
        int ax = Math.abs(dx);
        int ay = Math.abs(dy);
        int az = Math.abs(dz);
        if (ax >= ay && ax >= az) {
            int x0 = Math.min(a.getX(), b.getX());
            int x1 = Math.max(a.getX(), b.getX());
            List<BlockPos> out = new ArrayList<>(x1 - x0 + 1);
            for (int x = x0; x <= x1; x++) {
                out.add(new BlockPos(x, a.getY(), a.getZ()));
            }
            return out;
        }
        if (ay >= ax && ay >= az) {
            int y0 = Math.min(a.getY(), b.getY());
            int y1 = Math.max(a.getY(), b.getY());
            List<BlockPos> out = new ArrayList<>(y1 - y0 + 1);
            for (int y = y0; y <= y1; y++) {
                out.add(new BlockPos(a.getX(), y, a.getZ()));
            }
            return out;
        }
        int z0 = Math.min(a.getZ(), b.getZ());
        int z1 = Math.max(a.getZ(), b.getZ());
        List<BlockPos> out = new ArrayList<>(z1 - z0 + 1);
        for (int z = z0; z <= z1; z++) {
            out.add(new BlockPos(a.getX(), a.getY(), z));
        }
        return out;
    }

    private static List<BlockPos> line(BlockPos a, BlockPos b) {
        double dx = b.getX() - a.getX();
        double dy = b.getY() - a.getY();
        double dz = b.getZ() - a.getZ();
        int steps = (int) Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        if (steps == 0) {
            return List.of(a);
        }
        List<BlockPos> out = new ArrayList<>(steps + 1);
        BlockPos prev = null;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            int x = (int) Math.round(a.getX() + dx * t);
            int y = (int) Math.round(a.getY() + dy * t);
            int z = (int) Math.round(a.getZ() + dz * t);
            BlockPos p = new BlockPos(x, y, z);
            if (prev == null || !prev.equals(p)) {
                out.add(p);
                prev = p;
            }
        }
        return out;
    }
}
