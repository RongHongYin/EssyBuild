package dev.easybuild.client;

import dev.easybuild.ShapeMode;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import org.jspecify.annotations.Nullable;

/**
 * Hold-to-open radial menu drawn with line geometry only (no large wedge fills). Sector hit-test matches ring order.
 * Hold detection uses GLFW while the screen is open so {@link KeyMapping#releaseAll()} does not strand the cursor.
 */
public class ShapeModeWheelScreen extends Screen {
    private static final ShapeMode[] RING = {
        ShapeMode.DISABLED,
        ShapeMode.SINGLE,
        ShapeMode.LINE_AXIS,
        ShapeMode.LINE_FREE,
        ShapeMode.FLOOR,
        ShapeMode.WALL
    };

    private static final int SECTOR_COUNT = RING.length;
    private static final float MAX_ANIMATION_TICKS = 4f;
    private static final float MOUSE_SCROLL_THRESHOLD = 2f;
    private static final int OPEN_HOLD_GRACE_TICKS = 3;

    private final @Nullable KeyMapping holdKey;

    private float animationTicks;
    private boolean detached;
    private float lastScrollOffset;
    private int openHoldGraceTicks;
    /** While {@link InputConstants.Type#SCANCODE} is used, we cannot poll GLFW; latch until a matching key release. */
    private boolean scancodeLatch;

    private int wheelCx;
    private int wheelCy;
    private int rInner;
    private int rOuter;

    public ShapeModeWheelScreen(KeyMapping holdKey) {
        super(Component.translatable("easybuild.wheel.title"));
        this.holdKey = holdKey;
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();
        this.clearFocus();
        // Open at full opacity immediately; only animate on close.
        this.animationTicks = MAX_ANIMATION_TICKS;
        this.detached = false;
        this.lastScrollOffset = 0f;
        this.openHoldGraceTicks = OPEN_HOLD_GRACE_TICKS;
        this.scancodeLatch = true;
        int m = Math.min(this.width, this.height);
        this.rOuter = Mth.floor(m * 0.36f);
        this.rInner = Math.max(18, Mth.floor(m * 0.14f));
        this.wheelCx = this.width / 2;
        this.wheelCy = this.height / 2 + Mth.floor(m * 0.02f);
        if (this.minecraft != null) {
            // Wheel is a cursor-driven UI; ensure raw mouse grab is released while open.
            this.minecraft.mouseHandler.releaseMouse();
        }
    }

    private boolean isHoldBindActive() {
        if (this.holdKey == null) {
            return true;
        }
        return ShapeMenuKeyHelper.isPhysicallyDown(this.holdKey) || this.scancodeLatch;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.minecraft != null) {
            // Some input paths can re-grab mouse while holding the wheel key; force cursor mode each frame.
            this.minecraft.mouseHandler.releaseMouse();
        }
        boolean keyHeld = this.isHoldBindActive();
        if (this.openHoldGraceTicks > 0) {
            this.openHoldGraceTicks--;
            keyHeld = true;
        }
        this.detached = this.holdKey != null && !keyHeld;
        if (!this.detached) {
            this.animationTicks = Math.min(MAX_ANIMATION_TICKS, this.animationTicks + 1f);
        } else {
            this.animationTicks = Math.max(0f, this.animationTicks - 1f);
        }
        if (this.detached && this.animationTicks <= 0f && this.minecraft != null) {
            this.minecraft.setScreen(null);
        }
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (this.holdKey != null && this.holdKey.matches(event)) {
            this.scancodeLatch = false;
        }
        return super.keyReleased(event);
    }

    private float openEase() {
        float t = Mth.clamp(this.animationTicks / MAX_ANIMATION_TICKS, 0f, 1f);
        if (this.detached) {
            float inv = 1f - t;
            return 1f - inv * inv;
        }
        return 1f - (1f - t) * (1f - t);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Avoid Screen's generic background path (can trigger expensive first-use effects).
        // Wheel only needs a lightweight dim overlay.
        float f = openEase();
        int a = Mth.floor(0x44 * f);
        guiGraphics.fill(0, 0, this.width, this.height, ARGB.color(a, 0, 0, 0));
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        float f = openEase();
        int lineA = Mth.floor(Mth.lerp(f, 0.25f, 1f) * 200f);
        int lineRgb = ARGB.color(lineA, 210, 210, 220);

        ShapeMode hovered = pickMode(mouseX, mouseY);

        drawCirclePolyline(guiGraphics, this.wheelCx, this.wheelCy, this.rInner, 72, lineRgb);
        drawCirclePolyline(guiGraphics, this.wheelCx, this.wheelCy, this.rOuter, 72, lineRgb);

        double sectorArc = (Math.PI * 2) / SECTOR_COUNT;
        for (int i = 0; i < SECTOR_COUNT; i++) {
            double a0 = -Math.PI / 2 + i * sectorArc;
            int x0i = this.wheelCx + Mth.floor(Math.cos(a0) * this.rInner);
            int y0i = this.wheelCy + Mth.floor(Math.sin(a0) * this.rInner);
            int x0o = this.wheelCx + Mth.floor(Math.cos(a0) * this.rOuter);
            int y0o = this.wheelCy + Mth.floor(Math.sin(a0) * this.rOuter);
            int spokeColor = hovered == RING[i] ? ARGB.color(Math.min(255, lineA + 55), 255, 255, 255) : lineRgb;
            drawLine(guiGraphics, x0i, y0i, x0o, y0o, spokeColor);
        }

        double midRadius = (this.rInner + this.rOuter) * 0.5;
        for (int i = 0; i < SECTOR_COUNT; i++) {
            double am = -Math.PI / 2 + (i + 0.5) * sectorArc;
            int gx = this.wheelCx + Mth.floor(Math.cos(am) * midRadius);
            int gy = this.wheelCy + Mth.floor(Math.sin(am) * midRadius);
            boolean hi = RING[i] == ShapeBuildState.mode() || RING[i] == hovered;
            int glyph = hi ? 0xFFFFF0A0 : 0xFFB8B8C8;
            ShapeModeGlyphRenderer.draw(guiGraphics, RING[i], gx, gy, glyph);
        }

        int titleAlpha = Mth.floor(Mth.lerp(f, 0.35f, 1f) * 255f);
        int titleColor = titleAlpha << 24 | 0xFFFFFF;
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, this.wheelCy - this.rOuter - 22, titleColor);

        int footerY = this.wheelCy + this.rOuter + 8;
        if (hovered != null) {
            Component hoverText = ShapePlacementHudLine.forWheelHover(hovered);
            int hoverColor = Mth.floor(Mth.lerp(f, 0.4f, 1f) * 255f) << 24 | 0xFFFFFF;
            guiGraphics.drawString(
                    this.font, hoverText, this.width / 2 - this.font.width(hoverText) / 2, footerY, hoverColor, false);
            footerY += 12;
        }

        Component hint = this.holdKey == null
                ? Component.translatable("easybuild.wheel.release_generic")
                : Component.translatable("easybuild.wheel.release_key", this.holdKey.getTranslatedKeyMessage());
        guiGraphics.drawCenteredString(this.font, hint, this.width / 2, footerY, 0xFFAAAAAA);
    }

    private static void drawCirclePolyline(GuiGraphics g, int cx, int cy, int r, int steps, int color) {
        double dt = (Math.PI * 2) / steps;
        for (int i = 0; i < steps; i++) {
            double t0 = i * dt;
            double t1 = (i + 1) * dt;
            int x0 = cx + Mth.floor(Math.cos(t0) * r);
            int y0 = cy + Mth.floor(Math.sin(t0) * r);
            int x1 = cx + Mth.floor(Math.cos(t1) * r);
            int y1 = cy + Mth.floor(Math.sin(t1) * r);
            drawLine(g, x0, y0, x1, y1, color);
        }
    }

    private static void drawLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        while (true) {
            g.fill(x0, y0, x0 + 1, y0 + 1, color);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    private @Nullable ShapeMode pickMode(double mx, double my) {
        double dx = mx - this.wheelCx;
        double dy = my - this.wheelCy;
        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist < this.rInner - 2) {
            return ShapeMode.DISABLED;
        }
        if (dist < this.rInner || dist > this.rOuter) {
            return null;
        }
        double angle = Math.atan2(dy, dx);
        double a = angle + Math.PI / 2;
        if (a < 0) {
            a += Math.PI * 2;
        }
        if (a >= Math.PI * 2) {
            a -= Math.PI * 2;
        }
        int idx = Mth.floor(a / ((Math.PI * 2) / SECTOR_COUNT));
        if (idx < 0) {
            idx = 0;
        }
        if (idx >= SECTOR_COUNT) {
            idx = SECTOR_COUNT - 1;
        }
        return RING[idx];
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) {
            return super.mouseClicked(event, isDoubleClick);
        }
        ShapeMode mode = pickMode(event.x(), event.y());
        if (mode != null) {
            ShapeBuildState.setMode(mode);
            playClick();
            return true;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    private void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.holdKey != null && this.holdKey.matches(event)) {
            // For scan-code based binds, keep the wheel attached until matching release arrives.
            this.scancodeLatch = true;
            return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE) {
            ShapeBuildState.clearPlacementStart();
            playClick();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        float sign = this.lastScrollOffset * (float) scrollY;
        if (sign < 0) {
            this.lastScrollOffset = 0;
        }
        this.lastScrollOffset += (float) scrollY;
        if (this.lastScrollOffset > MOUSE_SCROLL_THRESHOLD) {
            playClick();
            ShapeBuildState.setMode(ShapeBuildState.mode().previous());
            this.lastScrollOffset = 0;
        } else if (this.lastScrollOffset < -MOUSE_SCROLL_THRESHOLD) {
            playClick();
            ShapeBuildState.setMode(ShapeBuildState.mode().next());
            this.lastScrollOffset = 0;
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        super.removed();
        if (this.minecraft != null && this.minecraft.screen == null) {
            // Restore normal in-game mouse capture after wheel closes.
            this.minecraft.mouseHandler.grabMouse();
        }
    }

    @Override
    public boolean isInGameUi() {
        // This is an interactive screen (wheel selection), so cursor must be released.
        // Keeping it as in-game UI can leave the mouse grabbed at screen center.
        return false;
    }
}
