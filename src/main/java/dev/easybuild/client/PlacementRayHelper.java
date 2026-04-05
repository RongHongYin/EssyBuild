package dev.easybuild.client;

import java.util.Optional;

import dev.easybuild.ShapeMode;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ray picking for quick build.
 *
 * <p>{@link dev.easybuild.ShapeMode#LINE_AXIS} follows huskuraft/effortless {@code BlockStructure.AxisCriteria} / {@code Line}:
 * intersect the eye ray with each of the three planes through the anchor (x/x0, y/y0, z/z0), build an axis-aligned end
 * on the line through the anchor that extends the dominant offset (NearestAxisLineCriteria), filter by “in front” and
 * distance band, then take the candidate with smallest {@code distanceToLineSq}.
 *
 * <p>First pick uses {@link #pickPlacementStart} or solid {@code RightClickBlock}. Second pick: {@link ShapeMode#LINE_AXIS}
 * uses Effortless axis planes; {@link ShapeMode#LINE_FREE} uses anchor-plane min‑t; {@link ShapeMode#FLOOR} uses
 * {@link #pickFloorSecondPreferVanillaHit}; {@link ShapeMode#WALL} uses a second pick that also works on ray miss / air so
 * vertical sheets can be finished aiming upward or into open air, not only via the first solid face.
 */
public final class PlacementRayHelper {
    /** Same order of magnitude as effortless {@code Line.traceLine} ({@code reach = 1024}). */
    private static final int LINE_AXIS_MAX_REACH = 1024;

    private static final double LOOK_VEC_TOLERANCE = 0.01;

    /** Maximum ray length for anchor / crosshair clip (horizontal and tilted cap). */
    public static final double PICK_DISTANCE = 1024.0;

    private static final double HORIZONTAL_LOOK_Y_EPS = 0.035;
    private static final double MIN_TILTED_REACH = 6.0;

    private PlacementRayHelper() {
    }

    public static double effectivePickDistance(Player player, float partialTick) {
        double absY = Math.abs(player.getViewVector(partialTick).y);
        if (absY <= HORIZONTAL_LOOK_Y_EPS) {
            return PICK_DISTANCE;
        }
        double t = (absY - HORIZONTAL_LOOK_Y_EPS) / (1.0 - HORIZONTAL_LOOK_Y_EPS);
        t = Mth.clamp(t, 0.0, 1.0);
        double curved = t * t * t * t;
        return Mth.lerp(curved, MIN_TILTED_REACH, PICK_DISTANCE);
    }

    /**
     * Effortless {@code BlockStructure.getEntityLookAngleGap}: avoid degenerate ray–plane intersections when a look
     * component is ~0 or ~±1.
     */
    public static Vec3 lookDirectionGap(Vec3 look) {
        double x = look.x;
        double y = look.y;
        double z = look.z;
        double tol = LOOK_VEC_TOLERANCE;
        if (Math.abs(x) < tol) {
            x = tol;
        }
        if (Math.abs(x - 1.0) < tol) {
            x = 1.0 - tol;
        }
        if (Math.abs(x + 1.0) < tol) {
            x = tol - 1.0;
        }
        if (Math.abs(y) < tol) {
            y = tol;
        }
        if (Math.abs(y - 1.0) < tol) {
            y = 1.0 - tol;
        }
        if (Math.abs(y + 1.0) < tol) {
            y = tol - 1.0;
        }
        if (Math.abs(z) < tol) {
            z = tol;
        }
        if (Math.abs(z - 1.0) < tol) {
            z = 1.0 - tol;
        }
        if (Math.abs(z + 1.0) < tol) {
            z = tol - 1.0;
        }
        return new Vec3(x, y, z).normalize();
    }

    /** Effortless {@code AxisCriteria.snapToGrid} + rounded center used for plane position. */
    private static double snapToGrid(double blockCenterCoord, double eye, double look) {
        if (eye >= blockCenterCoord + 0.5) {
            return blockCenterCoord + 0.5;
        }
        if (eye <= blockCenterCoord - 0.5) {
            return blockCenterCoord - 0.5;
        }
        if (look > 0) {
            return blockCenterCoord + 0.5;
        }
        if (look < 0) {
            return blockCenterCoord - 0.5;
        }
        return blockCenterCoord;
    }

    private static Vec3 snappedPlaneCenter(Vec3 blockCenter, Vec3 eye, Vec3 look) {
        return new Vec3(
                (double) Math.round(snapToGrid(blockCenter.x, eye.x, look.x)),
                (double) Math.round(snapToGrid(blockCenter.y, eye.y, look.y)),
                (double) Math.round(snapToGrid(blockCenter.z, eye.z, look.z)));
    }

    private static Vec3 planeHitX(Vec3 snappedCenter, Vec3 eye, Vec3 look) {
        double lx = look.x;
        if (Math.abs(lx) < 1e-10) {
            return null;
        }
        double y = (snappedCenter.x - eye.x) / lx * look.y + eye.y;
        double z = (snappedCenter.x - eye.x) / lx * look.z + eye.z;
        return new Vec3(snappedCenter.x, y, z);
    }

    private static Vec3 planeHitY(Vec3 snappedCenter, Vec3 eye, Vec3 look) {
        double ly = look.y;
        if (Math.abs(ly) < 1e-10) {
            return null;
        }
        double x = (snappedCenter.y - eye.y) / ly * look.x + eye.x;
        double z = (snappedCenter.y - eye.y) / ly * look.z + eye.z;
        return new Vec3(x, snappedCenter.y, z);
    }

    private static Vec3 planeHitZ(Vec3 snappedCenter, Vec3 eye, Vec3 look) {
        double lz = look.z;
        if (Math.abs(lz) < 1e-10) {
            return null;
        }
        double x = (snappedCenter.z - eye.z) / lz * look.x + eye.x;
        double y = (snappedCenter.z - eye.z) / lz * look.y + eye.y;
        return new Vec3(x, y, snappedCenter.z);
    }

    /** Effortless {@code NearestLineCriteria#getDistToPlayerSqThreshold}: Y plane → 0, X/Z → 2. */
    private static int distSqThresholdForPlane(int plane) {
        return plane == 1 ? 0 : 2;
    }

    /**
     * Effortless {@code AxisCriteria#isCriteriaValid} with {@code start = eye}.
     */
    private static boolean isPlaneHitValid(Vec3 eye, Vec3 look, Vec3 planeHit, double distEyeSq, int planeIndex) {
        if (planeHit.subtract(eye).dot(look) <= 0) {
            return false;
        }
        if (distEyeSq <= distSqThresholdForPlane(planeIndex)) {
            return false;
        }
        double maxR = LINE_AXIS_MAX_REACH;
        return distEyeSq < maxR * maxR;
    }

    /**
     * Effortless {@code NearestAxisLineCriteria#lineVec} with all three axes allowed (same as {@code LineDirection.ALL}).
     */
    private static Vec3 lineEndFromPlaneHit(Vec3 rawBlockCenter, Vec3 planeHit) {
        double sx = Math.abs(planeHit.x - rawBlockCenter.x);
        double sy = Math.abs(planeHit.y - rawBlockCenter.y);
        double sz = Math.abs(planeHit.z - rawBlockCenter.z);
        double longest = Math.max(sx, Math.max(sy, sz));
        if (sx + 1e-9 >= longest && sx + 1e-9 >= sy && sx + 1e-9 >= sz) {
            return new Vec3(planeHit.x, rawBlockCenter.y, rawBlockCenter.z);
        }
        if (sy + 1e-9 >= longest && sy + 1e-9 >= sx && sy + 1e-9 >= sz) {
            return new Vec3(rawBlockCenter.x, planeHit.y, rawBlockCenter.z);
        }
        return new Vec3(rawBlockCenter.x, rawBlockCenter.y, planeHit.z);
    }

    private record LineAxisCandidate(Vec3 planeHit, Vec3 lineEnd, double distanceToLineSq) {}

    private record PlaneHitCandidate(Vec3 hit, int planeIndex, double t) {}

    /**
     * Effortless-style second point for axis-aligned line (see {@code Line.traceLine} + {@code NearestAxisLineCriteria}).
     */
    public static Optional<BlockPos> lineAxisEndEffortless(BlockPos anchor, Vec3 eye, Vec3 lookRaw) {
        Vec3 look = lookDirectionGap(lookRaw);
        Vec3 blockCenter = Vec3.atCenterOf(anchor);
        Vec3 snapped = snappedPlaneCenter(blockCenter, eye, look);

        LineAxisCandidate best = null;
        Vec3[] hits = {planeHitX(snapped, eye, look), planeHitY(snapped, eye, look), planeHitZ(snapped, eye, look)};
        for (int i = 0; i < 3; i++) {
            Vec3 planeHit = hits[i];
            if (planeHit == null) {
                continue;
            }
            double distEyeSq = planeHit.subtract(eye).lengthSqr();
            if (!isPlaneHitValid(eye, look, planeHit, distEyeSq, i)) {
                continue;
            }
            Vec3 lineEnd = lineEndFromPlaneHit(blockCenter, planeHit);
            double dLine = planeHit.subtract(lineEnd).lengthSqr();
            LineAxisCandidate c = new LineAxisCandidate(planeHit, lineEnd, dLine);
            if (best == null || c.distanceToLineSq < best.distanceToLineSq) {
                best = c;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        return Optional.of(BlockPos.containing(best.lineEnd));
    }

    /**
     * Smallest positive ray parameter {@code (hit - eye)·look} among valid plane hits (look gap-adjusted, unit look).
     */
    private static Optional<PlaneHitCandidate> bestPlaneHitByMinT(
            BlockPos anchor, Vec3 eye, Vec3 lookRaw, boolean useX, boolean useY, boolean useZ) {
        Vec3 look = lookDirectionGap(lookRaw);
        Vec3 blockCenter = Vec3.atCenterOf(anchor);
        Vec3 snapped = snappedPlaneCenter(blockCenter, eye, look);
        Vec3[] hits = {planeHitX(snapped, eye, look), planeHitY(snapped, eye, look), planeHitZ(snapped, eye, look)};
        PlaneHitCandidate best = null;
        for (int i = 0; i < 3; i++) {
            if (i == 0 && !useX || i == 1 && !useY || i == 2 && !useZ) {
                continue;
            }
            Vec3 planeHit = hits[i];
            if (planeHit == null) {
                continue;
            }
            double distEyeSq = planeHit.subtract(eye).lengthSqr();
            if (!isPlaneHitValid(eye, look, planeHit, distEyeSq, i)) {
                continue;
            }
            double t = planeHit.subtract(eye).dot(look);
            if (t <= 1e-4) {
                continue;
            }
            PlaneHitCandidate c = new PlaneHitCandidate(planeHit, i, t);
            if (best == null || c.t < best.t) {
                best = c;
            }
        }
        return Optional.ofNullable(best);
    }

    private static Optional<BlockPos> lineFreeEndFromPlanes(BlockPos anchor, Vec3 eye, Vec3 lookRaw) {
        return bestPlaneHitByMinT(anchor, eye, lookRaw, true, true, true).map(c -> BlockPos.containing(c.hit()));
    }

    public static PlacementPick placementPickTowardEye(Player player, float partialTick, BlockPos target) {
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 c = Vec3.atCenterOf(target);
        Vec3 toEye = eye.subtract(c);
        Direction dir = Direction.getApproximateNearest(toEye);
        BlockPos clicked = target.relative(dir.getOpposite());
        return new PlacementPick(target, clicked, dir);
    }

    /**
     * Second corner: axis line uses anchor planes; floor/wall use crosshair {@link ClipContext} (same idea as
     * {@link #pickPlacementStart}) so preview matches aim. Free line still uses anchor-plane min‑t hits.
     */
    public static Optional<PlacementPick> pickQuickBuildSecond(Minecraft mc, BlockPos anchor, ShapeMode mode) {
        if (mc.player == null || mc.level == null) {
            return Optional.empty();
        }
        if (mode == ShapeMode.LINE_AXIS) {
            return pickLineAxis(mc, anchor);
        }
        if (mode == ShapeMode.FLOOR) {
            return pickFloorSecondPreferVanillaHit(mc, anchor);
        }
        if (mode == ShapeMode.WALL) {
            return pickWallSecondPlacementPick(mc, anchor);
        }
        if (mode != ShapeMode.LINE_FREE) {
            return Optional.empty();
        }
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 look = player.getViewVector(pt);
        return lineFreeEndFromPlanes(anchor, eye, look).map(pos -> placementPickTowardEye(player, pt, pos));
    }

    /**
     * Second corner for <em>destroy</em>: region planning needs solid endpoints; placement uses air in front of the
     * hit face for the same modes.
     */
    public static Optional<BlockPos> pickDestroySecondCorner(Minecraft mc, BlockPos anchor, ShapeMode mode) {
        if (mc.player == null || mc.level == null) {
            return Optional.empty();
        }
        if (mode == ShapeMode.LINE_AXIS) {
            return pickLineAxis(mc, anchor).map(PlacementPick::target);
        }
        if (mode == ShapeMode.FLOOR) {
            return pickSolidUnderCrosshair(mc);
        }
        if (mode == ShapeMode.WALL) {
            return pickWallSecondCorner(mc, anchor, false);
        }
        if (mode == ShapeMode.LINE_FREE) {
            return pickQuickBuildSecond(mc, anchor, mode).map(PlacementPick::target);
        }
        return Optional.empty();
    }

    /** First solid block along the view ray (same reach as {@link #pickCrosshairAdjacentAir}). */
    public static Optional<BlockPos> pickSolidUnderCrosshair(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return Optional.empty();
        }
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double reach = Math.max(effectivePickDistance(player, pt), PICK_DISTANCE);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 end = eye.add(player.getViewVector(pt).scale(reach));
        BlockHitResult bhr =
                player.level()
                        .clip(
                                new ClipContext(
                                        eye,
                                        end,
                                        ClipContext.Block.OUTLINE,
                                        ClipContext.Fluid.NONE,
                                        player));
        if (bhr.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        BlockPos clicked = bhr.getBlockPos();
        if (player.level().getBlockState(clicked).isAir()) {
            return Optional.empty();
        }
        return Optional.of(clicked);
    }

    /**
     * Wall placement second corner: solid hit uses adjacent air (like floor); ray miss snaps to the nearest hit along
     * the view ray with the vertical planes through the anchor column (x = anchor, z = anchor), not the ray tip at
     * {@link #PICK_DISTANCE} (which made Z/X hundreds of blocks off when aiming at the sky).
     */
    private static Optional<PlacementPick> pickWallSecondPlacementPick(Minecraft mc, BlockPos anchor) {
        return pickWallSecondCorner(mc, anchor, true)
                .flatMap(
                        corner -> {
                            if (mc.player == null) {
                                return Optional.empty();
                            }
                            float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
                            return Optional.of(placementPickTowardEye(mc.player, pt, corner));
                        });
    }

    /**
     * Minimum |look.x| / |look.z| to intersect anchor X/Z planes. Below this the ray is almost parallel to the plane;
     * tiny components (e.g. 0.001 when looking up) would yield t ≈ 500+ and a bogus far corner.
     */
    private static final double WALL_PLANE_MIN_LOOK_COMPONENT = 0.12;

    /** Along-ray distance when both anchor planes are skipped (mostly vertical aim in the anchor column). */
    private static final double WALL_VERTICAL_AIM_FALLBACK = 256.0;

    /**
     * Intersect {@code eye + t·look} (t &gt; 0) with the planes x = anchor center x and z = anchor center z; return the
     * closest intersection within {@code maxT}. Matches wall sheets that pass through the first picked column.
     */
    private static Optional<BlockPos> wallCornerOnAnchorColumnPlanes(Vec3 eye, Vec3 look, BlockPos anchor, double maxT) {
        double ax = anchor.getX() + 0.5;
        double az = anchor.getZ() + 0.5;
        final double eps = 1e-4;
        double tMin = Double.POSITIVE_INFINITY;
        if (Math.abs(look.x) >= WALL_PLANE_MIN_LOOK_COMPONENT) {
            double t = (ax - eye.x) / look.x;
            if (t > eps && t <= maxT) {
                tMin = Math.min(tMin, t);
            }
        }
        if (Math.abs(look.z) >= WALL_PLANE_MIN_LOOK_COMPONENT) {
            double t = (az - eye.z) / look.z;
            if (t > eps && t <= maxT) {
                tMin = Math.min(tMin, t);
            }
        }
        if (tMin == Double.POSITIVE_INFINITY) {
            return Optional.empty();
        }
        Vec3 hit = eye.add(look.scale(tMin));
        return Optional.of(BlockPos.containing(hit));
    }

    /**
     * Opposite corner for a wall shape. {@code adjacentAirOnSolidHit}: placement uses air in front of a solid face;
     * destroy uses the solid block hit.
     */
    private static Optional<BlockPos> pickWallSecondCorner(Minecraft mc, BlockPos anchor, boolean adjacentAirOnSolidHit) {
        if (mc.player == null || mc.level == null) {
            return Optional.empty();
        }
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double reach = Math.max(effectivePickDistance(player, pt), PICK_DISTANCE);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 look = player.getViewVector(pt);
        Vec3 end = eye.add(look.scale(reach));
        BlockHitResult bhr =
                player.level()
                        .clip(
                                new ClipContext(
                                        eye,
                                        end,
                                        ClipContext.Block.OUTLINE,
                                        ClipContext.Fluid.NONE,
                                        player));
        if (bhr.getType() == HitResult.Type.BLOCK) {
            BlockPos clicked = bhr.getBlockPos();
            if (player.level().getBlockState(clicked).isAir()) {
                return Optional.of(clicked);
            }
            if (adjacentAirOnSolidHit) {
                return Optional.of(clicked.relative(bhr.getDirection()));
            }
            return Optional.of(clicked);
        }
        if (bhr.getType() == HitResult.Type.MISS) {
            return wallCornerOnAnchorColumnPlanes(eye, look, anchor, reach)
                    .or(
                            () ->
                                    Optional.of(
                                            BlockPos.containing(
                                                    eye.add(
                                                            look.scale(
                                                                    Math.min(
                                                                            WALL_VERTICAL_AIM_FALLBACK,
                                                                            reach))))));
        }
        return Optional.empty();
    }

    /**
     * Floor second corner: intersect the eye ray with the horizontal plane at the top of the anchor floor layer so the
     * opposite corner matches the crosshair center (avoids whole-block error when the pick hits a side face). Falls back
     * to {@link #pickFloorSecondFromBlockHit} / {@link #pickCrosshairAdjacentAir} when the ray is parallel to the plane
     * or the hit is out of range.
     */
    public static Optional<PlacementPick> pickFloorSecondPreferVanillaHit(Minecraft mc, BlockPos anchor) {
        Optional<PlacementPick> onPlane = pickFloorSecondFromEyeRayAndAnchorPlane(mc, anchor);
        if (onPlane.isPresent()) {
            return onPlane;
        }
        if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            Optional<PlacementPick> fromVanilla = pickFloorSecondFromBlockHit(mc, anchor, bhr);
            if (fromVanilla.isPresent()) {
                return fromVanilla;
            }
        }
        return pickCrosshairAdjacentAir(mc);
    }

    /**
     * {@code eye + t·look} with the plane y = anchor.y + 1 (top of blocks on the floor layer); column = floor(hit x/z),
     * row y = anchor.y.
     */
    private static Optional<PlacementPick> pickFloorSecondFromEyeRayAndAnchorPlane(Minecraft mc, BlockPos anchor) {
        if (mc.player == null || mc.level == null) {
            return Optional.empty();
        }
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 look = player.getViewVector(pt);
        double ly = look.y;
        if (Math.abs(ly) < 1e-6) {
            return Optional.empty();
        }
        double planeY = anchor.getY() + 1.0;
        double t = (planeY - eye.y) / ly;
        if (t <= 1e-4) {
            return Optional.empty();
        }
        double maxT = Math.max(effectivePickDistance(player, pt), PICK_DISTANCE);
        if (t > maxT) {
            return Optional.empty();
        }
        Vec3 hit = eye.add(look.scale(t));
        int bx = Mth.floor(hit.x);
        int bz = Mth.floor(hit.z);
        BlockPos target = new BlockPos(bx, anchor.getY(), bz);
        return Optional.of(placementPickTowardEye(player, pt, target));
    }

    /**
     * Adjacent air cell in front of the first solid along the view ray — aligns floor/wall second corner with the
     * crosshair (unlike infinite anchor planes through the start block).
     */
    public static Optional<PlacementPick> pickCrosshairAdjacentAir(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return Optional.empty();
        }
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double reach = Math.max(effectivePickDistance(player, pt), PICK_DISTANCE);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 end = eye.add(player.getViewVector(pt).scale(reach));
        BlockHitResult bhr =
                player.level()
                        .clip(
                                new ClipContext(
                                        eye,
                                        end,
                                        ClipContext.Block.OUTLINE,
                                        ClipContext.Fluid.NONE,
                                        player));
        if (bhr.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        BlockPos clicked = bhr.getBlockPos();
        if (player.level().getBlockState(clicked).isAir()) {
            return Optional.empty();
        }
        BlockPos target = clicked.relative(bhr.getDirection());
        return Optional.of(placementPickTowardEye(player, pt, target));
    }

    /**
     * When {@link #pickCrosshairAdjacentAir} misses (e.g. clip vs. vanilla hit disagree up close), use the same block
     * face as the client {@link BlockHitResult} from {@code RightClickBlock} / crosshair. Y comes from {@code anchor}
     * so the floor stays on the start plane.
     */
    public static Optional<PlacementPick> pickFloorSecondFromBlockHit(
            Minecraft mc, BlockPos anchor, BlockHitResult hit) {
        if (mc.player == null || mc.level == null || hit.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        Player player = mc.player;
        BlockPos clicked = hit.getBlockPos();
        if (player.level().getBlockState(clicked).isAir()) {
            return Optional.empty();
        }
        BlockPos target = clicked.relative(hit.getDirection());
        BlockPos onPlane = new BlockPos(target.getX(), anchor.getY(), target.getZ());
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        return Optional.of(placementPickTowardEye(player, pt, onPlane));
    }

    public static Direction axisStepTowardEnd(BlockPos anchor, BlockPos end) {
        int adx = Math.abs(end.getX() - anchor.getX());
        int ady = Math.abs(end.getY() - anchor.getY());
        int adz = Math.abs(end.getZ() - anchor.getZ());
        int dx = Integer.signum(end.getX() - anchor.getX());
        int dy = Integer.signum(end.getY() - anchor.getY());
        int dz = Integer.signum(end.getZ() - anchor.getZ());
        if (adx >= ady && adx >= adz) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        if (ady >= adx && ady >= adz) {
            return dy >= 0 ? Direction.UP : Direction.DOWN;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    public static Optional<PlacementPick> pickLineAxis(Minecraft mc, BlockPos anchor) {
        if (mc.player == null || mc.level == null) {
            return Optional.empty();
        }
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 look = player.getViewVector(pt);
        Optional<BlockPos> endOpt = lineAxisEndEffortless(anchor, eye, look);
        if (endOpt.isEmpty()) {
            return Optional.empty();
        }
        BlockPos end = endOpt.get();
        Direction d = axisStepTowardEnd(anchor, end);
        BlockPos clicked = end.relative(d.getOpposite());
        return Optional.of(new PlacementPick(end, clicked, d));
    }

    /**
     * Ray pick for the <em>first</em> placement corner: must hit a real block (not miss, not air). The returned
     * {@link PlacementPick#target()} is still the adjacent air cell (where a block would go), same as vanilla use-on.
     */
    public static Optional<PlacementPick> pickPlacementStart(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return Optional.empty();
        }
        Player player = mc.player;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double reach = Math.max(effectivePickDistance(player, pt), PICK_DISTANCE);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 end = eye.add(player.getViewVector(pt).scale(reach));
        BlockHitResult bhr =
                player.level()
                        .clip(
                                new ClipContext(
                                        eye,
                                        end,
                                        ClipContext.Block.OUTLINE,
                                        ClipContext.Fluid.NONE,
                                        player));
        if (bhr.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        BlockPos clicked = bhr.getBlockPos();
        if (player.level().getBlockState(clicked).isAir()) {
            return Optional.empty();
        }
        return Optional.of(
                new PlacementPick(
                        clicked.relative(bhr.getDirection()),
                        clicked,
                        bhr.getDirection()));
    }

}
