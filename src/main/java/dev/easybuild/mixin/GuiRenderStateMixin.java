package dev.easybuild.mixin;

import dev.easybuild.client.ShapeModeWheelScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.state.ColoredRectangleRenderState;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * <p>Clears {@code lastElementBounds} on {@link GuiRenderState#reset()}.
 *
 * <p>For {@link ShapeModeWheelScreen}, {@link ColoredRectangleRenderState} (solid {@code GuiGraphics#fill}) is submitted
 * straight to {@code current} like {@link GuiRenderState#submitBlitToCurrentLayer}, skipping {@code findAppropriateNode}.
 * That avoids dropped quads (null bounds) and overlapping wedge AABBs scrambling the stratum tree.
 *
 * <p>We intentionally do not route wheel fills through {@code GUI_TEXTURED} blits: large quads showed up broken while
 * small glyphs worked; keeping {@link ColoredRectangleRenderState} preserves the vanilla {@code GUI} pipeline.
 * {@link GuiRenderState.Node} is package-private, so the submit call uses reflection.
 */
@Mixin(value = GuiRenderState.class, priority = 1500)
public abstract class GuiRenderStateMixin {
    private static final Field EASYBUILD$CURRENT_FIELD;
    private static final Method EASYBUILD$NODE_SUBMIT_GUI_ELEMENT;

    static {
        try {
            EASYBUILD$CURRENT_FIELD = GuiRenderState.class.getDeclaredField("current");
            EASYBUILD$CURRENT_FIELD.setAccessible(true);
            Class<?> nodeClass = Class.forName("net.minecraft.client.gui.render.state.GuiRenderState$Node");
            EASYBUILD$NODE_SUBMIT_GUI_ELEMENT =
                    nodeClass.getDeclaredMethod("submitGuiElement", GuiElementRenderState.class);
            EASYBUILD$NODE_SUBMIT_GUI_ELEMENT.setAccessible(true);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @Mutable
    @Shadow
    private @Nullable ScreenRectangle lastElementBounds;

    @Inject(method = "reset", at = @At("TAIL"))
    private void easybuild$clearLastElementBounds(CallbackInfo ci) {
        this.lastElementBounds = null;
    }

    @Inject(method = "submitGuiElement", at = @At("HEAD"), cancellable = true)
    private void easybuild$wheelColoredRectSkipLayering(GuiElementRenderState renderState, CallbackInfo ci) {
        if (!(Minecraft.getInstance().screen instanceof ShapeModeWheelScreen)) {
            return;
        }
        if (!(renderState instanceof ColoredRectangleRenderState)) {
            return;
        }
        try {
            Object node = EASYBUILD$CURRENT_FIELD.get(this);
            EASYBUILD$NODE_SUBMIT_GUI_ELEMENT.invoke(node, renderState);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        ci.cancel();
    }
}
