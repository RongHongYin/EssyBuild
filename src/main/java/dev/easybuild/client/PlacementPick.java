package dev.easybuild.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Placement cell and the adjacent block vanilla uses as the clicked face reference.
 */
public record PlacementPick(BlockPos target, BlockPos clickedBlock, Direction direction) {}
