package org.lavaelytraunfix;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LavaSpoofState {
    private static final double MAX_VCLIP_HOP = 18.0;
    private static final int MAX_VCLIP_HALF_HOP = 36;

    public enum Phase {
        IDLE,
        SURFACE_HOLD,
        FIREWORK_WAIT,
        GOING_OUT,
        HOLDING,
        POST_START_WAIT,
        RETURNING,
        FINAL_SYNC,
        DIRECT_CLIP,
        RIPTIDE_GOING,
        RIPTIDE_HOLD
    }

    public static Phase phase = Phase.IDLE;
    public static boolean wasJumping = false;
    public static boolean jumpDownThisTick = false;
    public static boolean jumpPressedThisTick = false;

    public static boolean sendingInternalPacket = false;
    public static boolean sendingInternalUseItem = false;
    public static boolean inTpHit = false;
    public static boolean skipPearlBomb = false;
    public static boolean sendingInternalRelease = false;
    public static boolean spoofInWaterForRiptide = false;
    public static Vec3 riptideWaterPos = Vec3.ZERO;

    public static Level activeLevel = null;
    public static Level lastLevel = null;

    // Состояние для безопасного NoHunger
    public static int elytraLandGraceTicks = 0;
    public static boolean wasOnGround = true;
    public static double spoofedFallAccum = 0.0;
    public static double lastTrackedY = Double.NaN;

    public static Vec3 startPos = Vec3.ZERO;
    public static Vec3 lastSentPos = Vec3.ZERO;
    public static Vec3 surfaceTakeoffPos = Vec3.ZERO;
    public static InteractionHand fireworkHand = null;
    public static List<Vec3> path = Collections.emptyList();
    public static int stepIndex = 0;
    public static int waitTicks = 0;

    private LavaSpoofState() {}

    public static boolean isActive() {
        return phase != Phase.IDLE;
    }

    public static void startSurfaceTakeoff(Level level, Vec3 takeoffPos, InteractionHand hand) {
        activeLevel = level;
        surfaceTakeoffPos = takeoffPos;
        lastSentPos = takeoffPos;
        fireworkHand = hand;
        waitTicks = ModConfig.holdTicks;
        phase = Phase.SURFACE_HOLD;
    }

    public static void startDeepSpoof(Level level, Vec3 start, List<Vec3> waypoints) {
        activeLevel = level;
        startPos = start;
        lastSentPos = start;
        path = waypoints;
        stepIndex = 0;
        waitTicks = start.distanceToSqr(waypoints.get(0)) > 72.25 ? 1 : 0;
        phase = Phase.GOING_OUT;
    }

    public static void startDirectClip(Level level, Vec3 start, List<Vec3> waypoints) {
        if (waypoints == null || waypoints.isEmpty()) {
            return;
        }
        activeLevel = level;
        startPos = start;
        lastSentPos = start;
        path = waypoints;
        stepIndex = 0;
        waitTicks = start.distanceToSqr(waypoints.get(0)) > 72.25 ? 1 : 0;
        phase = Phase.DIRECT_CLIP;
    }

    public static void startRiptideDip(Level level, Vec3 start, Vec3 waterPos) {
        activeLevel = level;
        startPos = start;
        lastSentPos = start;
        riptideWaterPos = waterPos;
        waitTicks = 0;
        phase = Phase.RIPTIDE_GOING;
    }

    public static Vec3 findWaterDipPos(LocalPlayer player) {
        Level level = player.level();
        Vec3 start = player.position();
        AABB baseBox = player.getBoundingBox();
        BlockPos origin = player.blockPosition();
        int minY = level.getMinY();
        int maxY = level.getMaxY() - 2;

        Vec3 bestPos = null;
        double bestDistSq = 324.0; // радиус 18 блоков

        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int r = 0; r <= 18; r++) {
            for (int dx = -r; dx <= r; dx++) {
                boolean xEdge = (Math.abs(dx) == r);
                for (int dy = -r; dy <= r; dy++) {
                    int y = origin.getY() + dy;
                    if (y < minY || y > maxY) continue;
                    boolean xyEdge = xEdge || (Math.abs(dy) == r);
                    int zStep = (xyEdge || r == 0) ? 1 : (2 * r);
                    for (int dz = -r; dz <= r; dz += zStep) {
                        mp.set(origin.getX() + dx, y, origin.getZ() + dz);
                        if (!level.getFluidState(mp).is(FluidTags.WATER)) continue;

                        double cx = mp.getX() + 0.5;
                        double cz = mp.getZ() + 0.5;
                        double[] ys = {mp.getY(), mp.getY() - 0.8};
                        for (double cy : ys) {
                            double dSq = start.distanceToSqr(cx, cy, cz);
                            if (dSq >= bestDistSq) continue;
                            AABB testBox = boxAt(baseBox, start, cx, cy, cz);
                            if (level.noCollision(player, testBox)) {
                                bestDistSq = dSq;
                                bestPos = new Vec3(cx, cy, cz);
                            }
                        }
                    }
                }
            }
            if (bestPos != null) {
                return bestPos;
            }
        }
        return null;
    }

    public static void reset() {
        phase = Phase.IDLE;
        activeLevel = null;
        fireworkHand = null;
        path = Collections.emptyList();
        stepIndex = 0;
        waitTicks = 0;
    }

    public static void resetNoHungerTracking() {
        elytraLandGraceTicks = 0;
        wasOnGround = true;
        spoofedFallAccum = 0.0;
        lastTrackedY = Double.NaN;
    }

    public static boolean hasUsableElytra(LocalPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.getAbilities().flying) {
            return false;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.has(DataComponents.GLIDER)) {
            return false;
        }
        return !chest.isDamageableItem() || chest.getDamageValue() < chest.getMaxDamage() - 1;
    }

    public static InteractionHand findFireworkHand(LocalPlayer player) {
        if (player.getMainHandItem().is(Items.FIREWORK_ROCKET)) {
            return InteractionHand.MAIN_HAND;
        }
        if (player.getOffhandItem().is(Items.FIREWORK_ROCKET)) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }

    public static Vec3 findSurfaceTakeoffPos(LocalPlayer player) {
        Level level = player.level();
        Vec3 start = player.position();
        AABB baseBox = player.getBoundingBox();

        double surfaceY = Double.NaN;
        double startFloor = Math.floor(start.y * 4.0) * 0.25;
        for (int i = 1; i <= 16; i++) {
            double y = startFloor + i * 0.25;
            if (y - start.y > 3.5) {
                break;
            }
            AABB testBox = boxAt(baseBox, start, start.x, y, start.z);
            if (!level.noCollision(player, testBox)) {
                return null;
            }
            if (!level.containsAnyLiquid(testBox)) {
                surfaceY = y;
                break;
            }
        }

        if (Double.isNaN(surfaceY)) {
            return null;
        }

        double bestY = surfaceY;
        for (double extra = 0.25; extra <= 1.25; extra += 0.25) {
            AABB higherBox = boxAt(baseBox, start, start.x, surfaceY + extra, start.z);
            if (level.noCollision(player, higherBox) && !level.containsAnyLiquid(higherBox)) {
                bestY = surfaceY + extra;
            } else {
                break;
            }
        }

        return new Vec3(start.x, bestY, start.z);
    }

    public static Vec3 findVerticalClipTarget(LocalPlayer player, boolean up) {
        Level level = player.level();
        Vec3 start = player.position();
        AABB baseBox = player.getBoundingBox();
        int minY = level.getMinY();
        int maxY = level.getMaxY() - 2;

        boolean passedSolid = false;
        int startY = (int) Math.floor(start.y);
        for (int dy = 1; dy <= 90; dy++) {
            int y = up ? startY + dy : startY - dy;
            if (y < minY || y > maxY) {
                break;
            }
            AABB box = boxAt(baseBox, start, start.x, y, start.z);
            if (!level.noCollision(player, box)) {
                passedSolid = true;
            } else if (passedSolid && !level.containsAnyLiquid(box)) {
                return new Vec3(start.x, y, start.z);
            }
        }
        return null;
    }

    public static List<Vec3> buildLinearClipPath(Vec3 from, Vec3 to, double maxStep) {
        double dist = from.distanceTo(to);
        int count = Math.max(1, (int) Math.ceil(dist / maxStep));
        List<Vec3> steps = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            double t = (double) i / (double) count;
            steps.add(from.lerp(to, t));
        }
        return steps;
    }

    public static List<Vec3> findDeepEscapePath(LocalPlayer player) {
        Level level = player.level();
        Vec3 start = player.position();
        AABB baseBox = player.getBoundingBox();

        int minY = level.getMinY();
        int maxY = level.getMaxY() - 2;
        boolean isNether = level.dimension() == Level.NETHER;
        int safeMaxY = isNether ? Math.min(maxY, 125) : maxY;
        int emergencyMinY = minY - 3;

        List<Vec3> direct = findVerticalVClip(level, player, baseBox, start, start, minY, safeMaxY, 1);
        if (direct != null) {
            return direct;
        }

        TunnelResult tunnel = searchTunnel(level, player, baseBox, start, minY, safeMaxY);
        if (tunnel.directPath != null) {
            return tunnel.directPath;
        }

        List<Vec3> multiSafe = findVerticalVClip(level, player, baseBox, start, start, minY, safeMaxY, 6);
        if (multiSafe != null) {
            return multiSafe;
        }

        List<Vec3> hybridSafe = findHybridVClip(level, player, baseBox, start, tunnel, minY, safeMaxY, 3);
        if (hybridSafe != null) {
            return hybridSafe;
        }

        List<Vec3> multiEmergency = findVerticalVClip(level, player, baseBox, start, start, emergencyMinY, maxY, 6);
        if (multiEmergency != null) {
            return multiEmergency;
        }

        return findHybridVClip(level, player, baseBox, start, tunnel, emergencyMinY, maxY, 3);
    }

    private static List<Vec3> findVerticalVClip(
            Level level, LocalPlayer player, AABB baseBox, Vec3 playerStart,
            Vec3 origin, int minAllowedY, int maxAllowedY, int maxHops
    ) {
        int startHalf = (int) Math.round(origin.y * 2.0);
        int rangeHalf = maxHops * MAX_VCLIP_HALF_HOP;
        int minHalf = Math.max(minAllowedY * 2, startHalf - rangeHalf);
        int maxHalf = Math.min(maxAllowedY * 2, startHalf + rangeHalf);
        int span = maxHalf - minHalf + 1;
        if (span <= 0) {
            return null;
        }

        byte[] cellState = new byte[span];
        int[] parent = new int[span];
        int[] depth = new int[span];
        Arrays.fill(parent, -2);

        ArrayDeque<Integer> queue = new ArrayDeque<>();

        for (int delta = 1; delta <= MAX_VCLIP_HALF_HOP; delta++) {
            for (int dir = 1; dir >= -1; dir -= 2) {
                int h = startHalf + dir * delta;
                if (h < minHalf || h > maxHalf) {
                    continue;
                }
                double y = h * 0.5;
                double absDy = Math.abs(y - origin.y);
                if (absDy < 0.35 || absDy > MAX_VCLIP_HOP) {
                    continue;
                }

                int idx = h - minHalf;
                if (parent[idx] != -2) {
                    continue;
                }

                byte st = inspectVerticalCell(level, player, baseBox, playerStart, origin.x, y, origin.z, cellState, idx);
                if (st == 1) {
                    continue;
                }

                parent[idx] = -1;
                depth[idx] = 1;

                if (st == 3) {
                    return List.of(new Vec3(origin.x, y, origin.z));
                }

                if (maxHops > 1) {
                    queue.add(idx);
                }
            }
        }

        while (!queue.isEmpty()) {
            int curIdx = queue.poll();
            int curDepth = depth[curIdx];
            if (curDepth >= maxHops) {
                continue;
            }
            int curHalf = minHalf + curIdx;

            for (int delta = 2; delta <= MAX_VCLIP_HALF_HOP; delta += 2) {
                for (int dir = 1; dir >= -1; dir -= 2) {
                    int nextHalf = curHalf + dir * delta;
                    if (nextHalf < minHalf || nextHalf > maxHalf) {
                        continue;
                    }
                    int nextIdx = nextHalf - minHalf;
                    if (parent[nextIdx] != -2) {
                        continue;
                    }

                    double y = nextHalf * 0.5;
                    byte st = inspectVerticalCell(level, player, baseBox, playerStart, origin.x, y, origin.z, cellState, nextIdx);
                    if (st == 1) {
                        continue;
                    }

                    parent[nextIdx] = curIdx;
                    depth[nextIdx] = curDepth + 1;

                    if (st == 3) {
                        List<Vec3> result = new ArrayList<>();
                        int node = nextIdx;
                        while (node != -1) {
                            result.add(new Vec3(origin.x, (minHalf + node) * 0.5, origin.z));
                            node = parent[node];
                        }
                        Collections.reverse(result);
                        return result;
                    }

                    queue.add(nextIdx);
                }
            }
        }

        return null;
    }

    private static byte inspectVerticalCell(
            Level level, LocalPlayer player, AABB baseBox, Vec3 playerStart,
            double x, double y, double z, byte[] cellState, int idx
    ) {
        byte cached = cellState[idx];
        if (cached != 0) {
            return cached;
        }
        AABB box = boxAt(baseBox, playerStart, x, y, z);
        if (!level.noCollision(player, box)) {
            cellState[idx] = 1;
        } else if (level.containsAnyLiquid(box)) {
            cellState[idx] = 2;
        } else {
            cellState[idx] = 3;
        }
        return cellState[idx];
    }

    private static final class TunnelResult {
        final List<Vec3> directPath;
        final double originX, originY, originZ;
        final boolean alignedShift;
        final Map<Integer, Integer> parent;
        final List<Integer> exploredCells;

        TunnelResult(
                List<Vec3> directPath, double originX, double originY, double originZ,
                boolean alignedShift, Map<Integer, Integer> parent, List<Integer> exploredCells
        ) {
            this.directPath = directPath;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
            this.alignedShift = alignedShift;
            this.parent = parent;
            this.exploredCells = exploredCells;
        }
    }

    private static TunnelResult searchTunnel(
            Level level, LocalPlayer player, AABB baseBox, Vec3 start, int minY, int maxY
    ) {
        final int maxXZ = 16;
        final int maxYOff = 8;
        final int maxVisited = 1600;
        final int[][] dirs = {
                {1, 0, 0}, {-1, 0, 0},
                {0, 0, 1}, {0, 0, -1},
                {0, 1, 0}, {0, -1, 0}
        };

        double centerX = Math.floor(start.x) + 0.5;
        double floorY = Math.floor(start.y);
        double centerZ = Math.floor(start.z) + 0.5;

        double ox = start.x;
        double oy = start.y;
        double oz = start.z;
        boolean alignedShift = false;
        AABB alignedBox = boxAt(baseBox, start, centerX, floorY, centerZ);
        AABB midToAligned = boxAt(baseBox, start, (start.x + centerX) * 0.5, (start.y + floorY) * 0.5, (start.z + centerZ) * 0.5);
        if (level.noCollision(player, alignedBox) && level.noCollision(player, midToAligned)) {
            ox = centerX;
            oy = floorY;
            oz = centerZ;
            alignedShift = start.distanceToSqr(ox, oy, oz) > 1.0e-4;
        }

        int startKey = pack(0, 0, 0);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        Map<Integer, Integer> parent = new HashMap<>();
        List<Integer> explored = new ArrayList<>();
        queue.add(startKey);
        parent.put(startKey, Integer.MIN_VALUE);

        int visited = 0;
        while (!queue.isEmpty() && visited < maxVisited) {
            int curKey = queue.poll();
            visited++;

            int cx = unpackX(curKey);
            int cy = unpackY(curKey);
            int cz = unpackZ(curKey);

            if (curKey != startKey && explored.size() < 200) {
                explored.add(curKey);
            }

            for (int[] d : dirs) {
                int nx = cx + d[0];
                int ny = cy + d[1];
                int nz = cz + d[2];

                if (Math.abs(nx) > maxXZ || Math.abs(nz) > maxXZ || Math.abs(ny) > maxYOff) {
                    continue;
                }
                double targetY = oy + ny;
                if (targetY < minY || targetY > maxY) {
                    continue;
                }

                int nextKey = pack(nx, ny, nz);
                if (parent.containsKey(nextKey)) {
                    continue;
                }

                double tx = ox + nx;
                double tz = oz + nz;
                AABB midBox = boxAt(baseBox, start, ox + (cx + nx) * 0.5, oy + (cy + ny) * 0.5, oz + (cz + nz) * 0.5);
                AABB nextBox = boxAt(baseBox, start, tx, targetY, tz);
                if (!level.noCollision(player, midBox) || !level.noCollision(player, nextBox)) {
                    continue;
                }

                parent.put(nextKey, curKey);

                if (!level.containsAnyLiquid(nextBox)) {
                    List<Vec3> pathToAir = compressTunnelPath(ox, oy, oz, alignedShift, parent, nextKey);
                    return new TunnelResult(pathToAir, ox, oy, oz, alignedShift, parent, explored);
                }

                queue.add(nextKey);
            }
        }

        return new TunnelResult(null, ox, oy, oz, alignedShift, parent, explored);
    }

    private static List<Vec3> findHybridVClip(
            Level level, LocalPlayer player, AABB baseBox, Vec3 start,
            TunnelResult tunnel, int minAllowedY, int maxAllowedY, int maxVerticalHops
    ) {
        int checked = 0;
        for (int cellKey : tunnel.exploredCells) {
            int cx = unpackX(cellKey);
            int cy = unpackY(cellKey);
            int cz = unpackZ(cellKey);

            if (cx == 0 && cz == 0) {
                continue;
            }

            Vec3 cellPos = new Vec3(tunnel.originX + cx, tunnel.originY + cy, tunnel.originZ + cz);
            List<Vec3> vclip = findVerticalVClip(
                    level, player, baseBox, start, cellPos, minAllowedY, maxAllowedY, maxVerticalHops
            );
            if (vclip != null) {
                List<Vec3> full = new ArrayList<>(
                        compressTunnelPath(
                                tunnel.originX, tunnel.originY, tunnel.originZ,
                                tunnel.alignedShift, tunnel.parent, cellKey
                        )
                );
                full.addAll(vclip);
                return full;
            }

            checked++;
            if (checked >= 80) {
                break;
            }
        }
        return null;
    }

    private static List<Vec3> compressTunnelPath(
            double ox, double oy, double oz, boolean alignedShift, Map<Integer, Integer> parent, int goalKey
    ) {
        List<int[]> raw = new ArrayList<>();
        int cur = goalKey;
        while (cur != Integer.MIN_VALUE) {
            raw.add(new int[]{unpackX(cur), unpackY(cur), unpackZ(cur)});
            cur = parent.get(cur);
        }
        Collections.reverse(raw);

        List<Vec3> waypoints = new ArrayList<>();
        if (alignedShift) {
            waypoints.add(new Vec3(ox, oy, oz));
        }

        int idx = 0;
        while (idx < raw.size() - 1) {
            int dx = raw.get(idx + 1)[0] - raw.get(idx)[0];
            int dy = raw.get(idx + 1)[1] - raw.get(idx)[1];
            int dz = raw.get(idx + 1)[2] - raw.get(idx)[2];

            int end = idx + 1;
            while (end + 1 < raw.size() && (end + 1 - idx) <= 5) {
                int ndx = raw.get(end + 1)[0] - raw.get(end)[0];
                int ndy = raw.get(end + 1)[1] - raw.get(end)[1];
                int ndz = raw.get(end + 1)[2] - raw.get(end)[2];
                if (ndx == dx && ndy == dy && ndz == dz) {
                    end++;
                } else {
                    break;
                }
            }

            int[] p = raw.get(end);
            waypoints.add(new Vec3(ox + p[0], oy + p[1], oz + p[2]));
            idx = end;
        }
        return waypoints;
    }

    private static AABB boxAt(AABB baseBox, Vec3 start, double x, double y, double z) {
        return baseBox.move(x - start.x, y - start.y, z - start.z);
    }

    private static int pack(int x, int y, int z) {
        return ((x + 32) & 0x7F) | (((y + 32) & 0x7F) << 7) | (((z + 32) & 0x7F) << 14);
    }

    private static int unpackX(int key) { return (key & 0x7F) - 32; }
    private static int unpackY(int key) { return ((key >> 7) & 0x7F) - 32; }
    private static int unpackZ(int key) { return ((key >> 14) & 0x7F) - 32; }
}
