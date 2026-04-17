package dev.easybuild.client;

import java.util.List;
import java.util.Optional;
import dev.easybuild.ShapePlanner.BlockBounds;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

public final class ShapePreviewRenderer {
    private static final int LINE_COLOR = 0xF2FFFFFF;
    private static final float LINE_WIDTH = 1.0f;
    private static final double EDGE_EPS = 0.002;
    private static final int GHOST_LIGHT = 0x00F000F0;

    private ShapePreviewRenderer() {
    }

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(ShapePreviewRenderer::renderPreviewWireframe);
    }

    private static void renderPreviewWireframe(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return;
        }

        List<BlockPos> blocks = ShapePreviewHelper.previewBlocks(mc);
        if (blocks.isEmpty()) {
            return;
        }

        PoseStack poseStack = context.matrices();
        MultiBufferSource consumers = context.consumers();
        if (poseStack == null) {
            return;
        }
        MultiBufferSource.BufferSource fallbackConsumers = null;
        if (consumers == null) {
            fallbackConsumers = mc.renderBuffers().bufferSource();
            consumers = fallbackConsumers;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 cameraPos = camera.position();
        RenderType lineType = RenderTypes.lines();
        VertexConsumer lines = consumers.getBuffer(lineType);
        BlockState ghostState = ShapePreviewHelper.previewBlockState(mc);

        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

        if (ghostState != null && blocks.size() <= ShapePreviewHelper.GHOST_DETAIL_LIMIT) {
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos pos = blocks.get(i);
                poseStack.pushPose();
                poseStack.translate(pos.getX(), pos.getY(), pos.getZ());
                mc.getBlockRenderer().renderSingleBlock(
                        ghostState,
                        poseStack,
                        consumers,
                        GHOST_LIGHT,
                        OverlayTexture.NO_OVERLAY);
                poseStack.popPose();
            }
        }

        if (blocks.size() > ShapePreviewHelper.WIRE_DETAIL_LIMIT) {
            Optional<BlockBounds> boundsOpt = ShapePreviewHelper.previewInclusiveBounds(mc);
            if (boundsOpt.isPresent()) {
                BlockBounds b = boundsOpt.get();
                drawLineBox(
                        poseStack,
                        lines,
                        b.minX() - EDGE_EPS,
                        b.minY() - EDGE_EPS,
                        b.minZ() - EDGE_EPS,
                        b.maxX() + 1.0 + EDGE_EPS,
                        b.maxY() + 1.0 + EDGE_EPS,
                        b.maxZ() + 1.0 + EDGE_EPS);
            }
        } else {
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos pos = blocks.get(i);
                drawLineBox(
                        poseStack,
                        lines,
                        pos.getX() - EDGE_EPS,
                        pos.getY() - EDGE_EPS,
                        pos.getZ() - EDGE_EPS,
                        pos.getX() + 1.0 + EDGE_EPS,
                        pos.getY() + 1.0 + EDGE_EPS,
                        pos.getZ() + 1.0 + EDGE_EPS);
            }
        }
        if (fallbackConsumers != null) {
            fallbackConsumers.endBatch(lineType);
        }
        poseStack.popPose();
    }

    private static void drawLineBox(
            PoseStack poseStack, VertexConsumer lines, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double sx = Math.max(0.0, maxX - minX);
        double sy = Math.max(0.0, maxY - minY);
        double sz = Math.max(0.0, maxZ - minZ);
        ShapeRenderer.renderShape(
                poseStack,
                lines,
                Shapes.box(0.0, 0.0, 0.0, sx, sy, sz),
                minX,
                minY,
                minZ,
                LINE_COLOR,
                LINE_WIDTH);
    }
}
