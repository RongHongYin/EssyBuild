package dev.easybuild.client;

import java.util.List;

import dev.easybuild.ShapeMode;
import dev.easybuild.ShapePlanner;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class ShapePreviewRenderer {
    private static final VoxelShape UNIT_CUBE = Shapes.block();
    private static final int COLOR_OUTLINE = ARGB.color(220, 255, 255, 255);
    private static final int COLOR_PREVIEW_COARSE = ARGB.color(200, 255, 255, 255);

    private ShapePreviewRenderer() {
    }

    @SubscribeEvent
    public static void afterEntities(RenderLevelStageEvent.AfterEntities event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesQuickBuild()) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        if (poseStack == null) {
            return;
        }
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        double camX = cam.x;
        double camY = cam.y;
        double camZ = cam.z;
        float lineWidth = mc.getWindow().getAppropriateLineWidth();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        List<BlockPos> blocks = ShapePreviewHelper.previewBlocks(mc);
        BlockState ghostState = ShapePreviewHelper.previewBlockState(mc);

        if (blocks.isEmpty()) {
            return;
        }

        if (ghostState != null && blocks.size() <= ShapePreviewHelper.GHOST_DETAIL_LIMIT) {
            BlockRenderDispatcher dispatcher = mc.getBlockRenderer();
            for (BlockPos p : blocks) {
                poseStack.pushPose();
                poseStack.translate(p.getX() - camX, p.getY() - camY, p.getZ() - camZ);
                int light = LevelRenderer.getLightColor(mc.level, p);
                dispatcher.renderSingleBlock(ghostState, poseStack, bufferSource, light, OverlayTexture.NO_OVERLAY, mc.level, p);
                poseStack.popPose();
            }
            bufferSource.endBatch();
            var lineConsumer = bufferSource.getBuffer(RenderTypes.linesTranslucent());
            for (BlockPos p : blocks) {
                ShapeRenderer.renderShape(
                        poseStack,
                        lineConsumer,
                        UNIT_CUBE,
                        p.getX() - camX,
                        p.getY() - camY,
                        p.getZ() - camZ,
                        COLOR_OUTLINE,
                        lineWidth);
            }
            bufferSource.endBatch(RenderTypes.linesTranslucent());
            return;
        }

        var consumer = bufferSource.getBuffer(RenderTypes.linesTranslucent());
        if (blocks.size() <= ShapePreviewHelper.WIRE_DETAIL_LIMIT) {
            for (BlockPos p : blocks) {
                ShapeRenderer.renderShape(
                        poseStack,
                        consumer,
                        UNIT_CUBE,
                        p.getX() - camX,
                        p.getY() - camY,
                        p.getZ() - camZ,
                        COLOR_PREVIEW_COARSE,
                        lineWidth);
            }
        } else {
            ShapePlanner.BlockBounds bb =
                    ShapePreviewHelper.previewInclusiveBounds(mc)
                            .orElseGet(() -> boundsFromPositions(blocks));
            VoxelShape bounds =
                    Shapes.box(
                            bb.minX(),
                            bb.minY(),
                            bb.minZ(),
                            bb.maxX() + 1.0,
                            bb.maxY() + 1.0,
                            bb.maxZ() + 1.0);
            ShapeRenderer.renderShape(poseStack, consumer, bounds, -camX, -camY, -camZ, COLOR_PREVIEW_COARSE, lineWidth);
        }
        bufferSource.endBatch(RenderTypes.linesTranslucent());
    }

    private static ShapePlanner.BlockBounds boundsFromPositions(List<BlockPos> blocks) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos p : blocks) {
            minX = Math.min(minX, p.getX());
            minY = Math.min(minY, p.getY());
            minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX());
            maxY = Math.max(maxY, p.getY());
            maxZ = Math.max(maxZ, p.getZ());
        }
        return new ShapePlanner.BlockBounds(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
