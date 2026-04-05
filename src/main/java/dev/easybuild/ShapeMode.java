package dev.easybuild;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

public enum ShapeMode implements StringRepresentable {
    /** Vanilla-style: mod does not intercept placement. */
    DISABLED("disabled"),
    /** Vanilla one-click place/break; quick build does not intercept. */
    SINGLE("single"),
    /** Axis-aligned segment (only one of X/Y/Z changes). */
    LINE_AXIS("line_axis"),
    /** Free 3D line with diagonals (Bresenham). */
    LINE_FREE("line_free"),
    /** Horizontal rectangle on one Y layer. */
    FLOOR("floor"),
    /** Vertical rectangle in YZ (fixed X) or XY (fixed Z), chosen from the two picks. */
    WALL("wall");

    public static final StringRepresentable.EnumCodec<ShapeMode> CODEC = StringRepresentable.fromEnum(ShapeMode::values);

    private final String id;

    ShapeMode(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    /** When false, {@link dev.easybuild.client.EasyBuildClientStructureBuilder} leaves interactions to vanilla. */
    public boolean usesQuickBuild() {
        return this != DISABLED;
    }

    /**
     * Two-corner shapes, preview, and Effortless-style second-point picking. {@link #SINGLE} uses vanilla one-click
     * place/break instead.
     */
    public boolean usesMultiPointShape() {
        return usesQuickBuild() && this != SINGLE;
    }

    public Component description() {
        return Component.translatable("easybuild.mode." + id);
    }

    public ShapeMode next() {
        ShapeMode[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public ShapeMode previous() {
        ShapeMode[] v = values();
        return v[(ordinal() - 1 + v.length) % v.length];
    }

    public static ShapeMode fromNetworkId(int id) {
        ShapeMode[] v = values();
        if (id < 0 || id >= v.length) {
            return DISABLED;
        }
        return v[id];
    }
}
