package dev.easybuild.client;

import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;

public final class ShapePreviewRenderer {
    private static final int MAX_PARTICLE_PREVIEW_BLOCKS = 96;

    private ShapePreviewRenderer() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ShapePreviewRenderer::renderPreviewParticles);
    }

    private static void renderPreviewParticles(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return;
        }

        List<BlockPos> blocks = ShapePreviewHelper.previewBlocks(mc);
        if (blocks.isEmpty()) {
            return;
        }

        int count = Math.min(MAX_PARTICLE_PREVIEW_BLOCKS, blocks.size());
        for (int i = 0; i < count; i++) {
            BlockPos pos = blocks.get(i);
            mc.level.addParticle(
                    ParticleTypes.END_ROD,
                    pos.getX() + 0.5,
                    pos.getY() + 1.02,
                    pos.getZ() + 0.5,
                    0.0,
                    0.0,
                    0.0);
        }
    }
}
