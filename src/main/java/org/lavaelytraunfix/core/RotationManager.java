package org.lavaelytraunfix.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lavaelytraunfix.LavaSpoofState;
import org.lavaelytraunfix.ModConfig;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/**
 * Единый менеджер серверных ротаций и MoveFix (4.7.2, Minecraft 26.3):
 * - Пре-тиковое обновление ДО KeyboardInput.tick(), jumpFromGround() и travel()
 * - Мгновенный доворот за 1 тик при выключенной гуманизации (с полным GCD и MoveFix);
 *   плавный Ease-Out работает только при включённой «Гуманиз. рот.»
 * - Старт захвата от реальной камеры игрока (не оттягивает прицел назад при первом ударе)
 * - Безопасный Post-Travel (onPostTravel в aiStep TAIL): при активном MoveFix на движении
 *   докручивает только pitch (0 рассинхронов физики GrimAC), а yaw заранее компенсируется через predictSelfEyePos()
 * - Центро-приоритетное наведение, строгий Raycast по сущностям/граням и ядерный Deadzone
 */
public final class RotationManager {
    public static final int PRIO_PEARL_PHASE = 100;
    public static final int PRIO_BEDROCK = 90;
    public static final int PRIO_BLOCKER = 82;
    public static final int PRIO_SURROUND = 80;
    public static final int PRIO_CRYSTAL = 70;
    public static final int PRIO_MINE = 65;
    public static final int PRIO_AURA = 60;
    public static final int PRIO_SCAFFOLD = 50;

    private static String activeOwner = null;
    private static int activePriority = -1;
    private static float targetYaw = 0.0F;
    private static float targetPitch = 0.0F;
    private static int holdTicksLeft = 0;
    private static boolean requestInstant = false;
    private static boolean dirtyLateRequest = false;
    private static Function<LocalPlayer, float[]> postTravelRefiner = null;

    private static boolean rotating = false;
    private static float currentYaw = 0.0F;
    private static float currentPitch = 0.0F;
    private static float tickBaseYaw = 0.0F;
    private static float tickBasePitch = 0.0F;

    private static float lastSentYaw = 0.0F;
    private static float lastSentPitch = 0.0F;
    private static boolean hasSentRotation = false;

    // Плавное визуальное отображение поворотов в 3-м лице (F5)
    private static boolean visualActive = false;
    private static float visualYaw = 0.0F;
    private static float prevVisualYaw = 0.0F;
    private static float visualPitch = 0.0F;
    private static float prevVisualPitch = 0.0F;

    // Анти-паттерн трекер последних дельт
    private static float prevDeltaYaw = 0.0F;
    private static float prevDeltaPitch = 0.0F;

    private RotationManager() {}

    public static void reset() {
        activeOwner = null;
        activePriority = -1;
        holdTicksLeft = 0;
        requestInstant = false;
        dirtyLateRequest = false;
        postTravelRefiner = null;
        rotating = false;
        hasSentRotation = false;
        visualActive = false;
        prevDeltaYaw = 0.0F;
        prevDeltaPitch = 0.0F;
    }

    public static void clearOwner(String owner) {
        if (owner != null && owner.equals(activeOwner)) {
            activeOwner = null;
            activePriority = -1;
            holdTicksLeft = 0;
            postTravelRefiner = null;
        }
    }

    public static boolean request(
            String owner, int priority, float yaw, float pitch, int holdTicks, boolean instant
    ) {
        return request(owner, priority, yaw, pitch, holdTicks, instant, null);
    }

    public static boolean request(
            String owner, int priority, float yaw, float pitch, int holdTicks, boolean instant,
            Function<LocalPlayer, float[]> refiner
    ) {
        if (owner == null || Float.isNaN(yaw) || Float.isNaN(pitch)) return false;
        if (activeOwner != null && !activeOwner.equals(owner) && priority < activePriority && holdTicksLeft > 0) {
            return false;
        }
        activeOwner = owner;
        activePriority = priority;
        targetYaw = yaw;
        targetPitch = Mth.clamp(pitch, -90.0F, 90.0F);
        holdTicksLeft = Math.max(1, holdTicks);
        requestInstant = instant && !ModConfig.moveFixEnabled;
        postTravelRefiner = refiner;
        dirtyLateRequest = true;
        return true;
    }

    public static void tick(LocalPlayer player) {
        dirtyLateRequest = false;
        if (player == null || !player.isAlive() || LavaSpoofState.isActive()) {
            reset();
            return;
        }

        if (!hasSentRotation) {
            lastSentYaw = player.getYRot();
            lastSentPitch = player.getXRot();
            currentYaw = lastSentYaw;
            currentPitch = lastSentPitch;
            tickBaseYaw = lastSentYaw;
            tickBasePitch = lastSentPitch;
            visualYaw = lastSentYaw;
            prevVisualYaw = lastSentYaw;
            visualPitch = lastSentPitch;
            prevVisualPitch = lastSentPitch;
            hasSentRotation = true;
        }

        if (activeOwner == null || holdTicksLeft <= 0) {
            postTravelRefiner = null;
            if (rotating) {
                float yawDiff = Mth.wrapDegrees(player.getYRot() - lastSentYaw);
                float pitchDiff = player.getXRot() - lastSentPitch;
                float returnStep = ModConfig.rotHumanizeEnabled
                        ? Math.max(20.0F, ModConfig.clamp(ModConfig.rotSmoothSpeed, 15, 90) * 0.95F)
                        : 180.0F;
                // Защита от GrimAC AimModulo360: если raw delta > 300° (расхождение на ±360°), не дёргаем обратно напрямую
                boolean safeModulo = Math.abs(player.getYRot() - lastSentYaw) < 300.0F;
                if (safeModulo && Math.abs(yawDiff) <= returnStep && Math.abs(pitchDiff) <= returnStep) {
                    rotating = false;
                    currentYaw = player.getYRot();
                    currentPitch = player.getXRot();
                } else if (!safeModulo && Math.abs(yawDiff) <= returnStep && Math.abs(pitchDiff) <= returnStep) {
                    // Выравниваем угол камеры с кратностью 360°, чтобы на сервере |deltaYaw| был малым (< 180°)
                    float alignedPlayerYaw = lastSentYaw + yawDiff;
                    player.setYRot(alignedPlayerYaw);
                    player.yRotO = alignedPlayerYaw;
                    rotating = false;
                    currentYaw = alignedPlayerYaw;
                    currentPitch = player.getXRot();
                } else {
                    float nextYaw = lastSentYaw + computeStep(yawDiff, returnStep, false);
                    float nextPitch = Mth.clamp(lastSentPitch + computeStep(pitchDiff, returnStep * 0.85F, false), -90.0F, 90.0F);
                    applyGcdAndStore(nextYaw, nextPitch, true);
                }
            } else {
                currentYaw = player.getYRot();
                currentPitch = player.getXRot();
            }
            activeOwner = null;
            activePriority = -1;
            return;
        }

        // При первом захвате цели стартуем от реальной камеры игрока (не тянем прицел назад к прошлому тику)
        if (!rotating) {
            tickBaseYaw = player.getYRot();
            tickBasePitch = player.getXRot();
        } else {
            tickBaseYaw = lastSentYaw;
            tickBasePitch = lastSentPitch;
        }

        holdTicksLeft--;
        applyStepTowardTarget(true, true);
    }

    /**
     * Вызывается в MovementFeatures.onAiStepTail() ПОСЛЕ travel() и ПЕРЕД sendPosition():
     * 1. Пост-вводные модули (Clutch / WindHop / GrimScaffold) применяются сразу.
     * 2. Для аур с refiner: если активен MoveFix и игрок движется, докручиваем ТОЛЬКО pitch
     *    (yaw уже учёл смещение игрока через predictSelfEyePos() и совпадает с travel() на 100%).
     *    Если игрок стоит на месте или MoveFix выключен — уточняем и yaw, и pitch.
     */
    public static void onPostTravel(LocalPlayer player) {
        if (player == null || !player.isAlive() || LavaSpoofState.isActive()) {
            dirtyLateRequest = false;
            postTravelRefiner = null;
            return;
        }

        if (dirtyLateRequest) {
            dirtyLateRequest = false;
            if (activeOwner != null && holdTicksLeft > 0) {
                boolean lockYawForMoveFix = ModConfig.moveFixEnabled
                        && !player.isPassenger()
                        && !player.isFallFlying()
                        && !player.onClimbable()
                        && !player.isInWater()
                        && !player.isInLava()
                        && !player.isSwimming()
                        && isHorizontallyMoving(player);
                if (!rotating) {
                    tickBaseYaw = player.getYRot();
                    tickBasePitch = player.getXRot();
                    if (lockYawForMoveFix) {
                        currentYaw = player.getYRot();
                    }
                } else {
                    tickBaseYaw = lastSentYaw;
                    tickBasePitch = lastSentPitch;
                }
                applyStepTowardTarget(true, !lockYawForMoveFix);
            }
            postTravelRefiner = null;
            return;
        }

        Function<LocalPlayer, float[]> refiner = postTravelRefiner;
        postTravelRefiner = null;
        if (refiner != null && rotating && activeOwner != null) {
            float[] refined = null;
            try {
                refined = refiner.apply(player);
            } catch (Throwable ignored) {
            }
            if (refined != null && refined.length >= 2
                    && !Float.isNaN(refined[0]) && !Float.isNaN(refined[1])) {
                boolean lockYawForMoveFix = isMoveFixActive(player) && isHorizontallyMoving(player);
                if (!lockYawForMoveFix) {
                    targetYaw = refined[0];
                }
                targetPitch = Mth.clamp(refined[1], -90.0F, 90.0F);
                applyStepTowardTarget(false, !lockYawForMoveFix);
            }
        }
    }

    public static void refreshLateRequest(LocalPlayer player) {
        onPostTravel(player);
    }

    private static boolean isHorizontallyMoving(LocalPlayer player) {
        if (player == null) return false;
        if (player.input != null && player.input.keyPresses != null) {
            Input kp = player.input.keyPresses;
            if (kp.forward() || kp.backward() || kp.left() || kp.right()) {
                return true;
            }
        }
        Vec3 dm = player.getDeltaMovement();
        return (dm.x * dm.x + dm.z * dm.z) > 1.0e-4;
    }

    public static float getEffectiveMaxStep() {
        if (ModConfig.rotHumanizeEnabled) {
            return ModConfig.clamp(ModConfig.rotSmoothSpeed, 15, 90);
        }
        return 180.0F;
    }

    private static void applyStepTowardTarget(boolean updateAntiPattern, boolean updateYaw) {
        float baseYaw = tickBaseYaw;
        float basePitch = tickBasePitch;

        float yawDiff = Mth.wrapDegrees(targetYaw - baseYaw);
        float pitchDiff = targetPitch - basePitch;

        boolean useHumanize = ModConfig.rotHumanizeEnabled && !requestInstant;
        float maxStep = useHumanize ? ModConfig.clamp(ModConfig.rotSmoothSpeed, 15, 90) : 180.0F;

        float stepYaw = updateYaw ? computeStep(yawDiff, maxStep, useHumanize) : 0.0F;
        float stepPitch = computeStep(pitchDiff, useHumanize ? maxStep * 0.80F : maxStep, useHumanize);

        // Анти-паттерн (в т.ч. защита от GrimAC DuplicateRotPlace при |deltaYaw| > 2° под MoveFix)
        if ((useHumanize || ModConfig.moveFixEnabled) && updateAntiPattern) {
            float gcd = Math.max(0.05F, getMouseGcd());
            if (updateYaw && Math.abs(stepYaw) > (useHumanize ? gcd : 2.0F)
                    && Math.abs(Math.abs(stepYaw) - Math.abs(prevDeltaYaw)) < (useHumanize ? gcd * 0.5F : 1.0e-3F)) {
                stepYaw += (ThreadLocalRandom.current().nextBoolean() ? gcd : -gcd);
            }
            if (useHumanize && Math.abs(stepPitch) > gcd && Math.abs(stepPitch - prevDeltaPitch) < gcd * 0.5F) {
                stepPitch += (ThreadLocalRandom.current().nextBoolean() ? gcd : -gcd);
            }
        }

        float nextYaw = updateYaw ? (baseYaw + stepYaw) : currentYaw;
        float nextPitch = Mth.clamp(basePitch + stepPitch, -90.0F, 90.0F);

        applyGcdAndStore(nextYaw, nextPitch, updateYaw);
        if (updateAntiPattern) {
            prevDeltaYaw = currentYaw - lastSentYaw;
            prevDeltaPitch = currentPitch - lastSentPitch;
        }
        rotating = true;
    }

    private static float computeStep(float diff, float maxStep, boolean humanize) {
        float abs = Math.abs(diff);
        if (abs <= 1.0e-3F) {
            return 0.0F;
        }
        if (!humanize) {
            return Mth.clamp(diff, -maxStep, maxStep);
        }
        // Нелинейное сглаживание Ease-Out: быстрый разворот на дистанции, плавное доведение возле цели
        float norm = Mth.clamp(abs / Math.max(12.0F, maxStep), 0.0F, 1.0F);
        float ease = 0.35F + 0.65F * (float) Math.sin(norm * (Math.PI * 0.5));
        float jitter = 0.88F + ThreadLocalRandom.current().nextFloat() * 0.22F;
        float allowed = Math.max(2.0F, maxStep * ease * jitter);
        if (abs <= allowed) {
            return diff;
        }
        return Math.signum(diff) * allowed;
    }

    private static void applyGcdAndStore(float desiredYaw, float desiredPitch, boolean updateYaw) {
        float gcd = getMouseGcd();
        if (gcd > 1.0e-5F) {
            if (updateYaw) {
                float dYaw = Mth.wrapDegrees(desiredYaw - lastSentYaw);
                float qYaw = Math.round(dYaw / gcd) * gcd;
                if (Math.abs(qYaw) < 1.0e-5F && Math.abs(dYaw) >= gcd * 0.25F) {
                    qYaw = Math.signum(dYaw) * gcd;
                }
                currentYaw = lastSentYaw + qYaw;
            }
            float dPitch = desiredPitch - lastSentPitch;
            float qPitch = Math.round(dPitch / gcd) * gcd;
            if (Math.abs(qPitch) < 1.0e-5F && Math.abs(dPitch) >= gcd * 0.25F) {
                qPitch = Math.signum(dPitch) * gcd;
            }
            float candPitch = lastSentPitch + qPitch;
            if (candPitch > 90.0F) {
                candPitch -= (float) Math.ceil((candPitch - 90.0F) / gcd) * gcd;
            } else if (candPitch < -90.0F) {
                candPitch += (float) Math.ceil((-90.0F - candPitch) / gcd) * gcd;
            }
            currentPitch = Mth.clamp(candPitch, -90.0F, 90.0F);
        } else {
            if (updateYaw) {
                currentYaw = desiredYaw;
            }
            currentPitch = Mth.clamp(desiredPitch, -90.0F, 90.0F);
        }
    }

    public static float getMouseGcd() {
        Minecraft mc = Minecraft.getInstance();
        double sens = 0.5;
        if (mc != null && mc.options != null) {
            try {
                sens = mc.options.sensitivity().get();
            } catch (Throwable ignored) {
            }
        }
        double f = sens * 0.6 + 0.2;
        return (float) (f * f * f * 1.2);
    }

    public static void onSentRotation(float yaw, float pitch) {
        prevVisualYaw = visualYaw;
        prevVisualPitch = visualPitch;
        visualYaw = yaw;
        visualPitch = pitch;
        visualActive = rotating;
        lastSentYaw = yaw;
        lastSentPitch = pitch;
        hasSentRotation = true;
    }

    public static boolean isRotating() {
        return rotating;
    }

    public static boolean shouldSyncVisualHead() {
        return ModConfig.rotVisualSync && (rotating || visualActive);
    }

    public static float getVisualYaw() {
        return visualYaw;
    }

    public static float getPrevVisualYaw() {
        return prevVisualYaw;
    }

    public static float getVisualPitch() {
        return visualPitch;
    }

    public static float getPrevVisualPitch() {
        return prevVisualPitch;
    }

    public static float getCurrentYaw() {
        return currentYaw;
    }

    public static float getCurrentPitch() {
        return currentPitch;
    }

    public static float getLastSentYaw() {
        return lastSentYaw;
    }

    public static float getLastSentPitch() {
        return lastSentPitch;
    }

    /**
     * Возвращает актуальный серверный угол текущего тика (тот, который sendPosition отправит сразу после PreSend-действий).
     */
    public static float getEffectiveYaw() {
        if (rotating) return currentYaw;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc != null ? mc.player : null;
        return p != null ? p.getYRot() : lastSentYaw;
    }

    public static float getEffectivePitch() {
        if (rotating) return currentPitch;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc != null ? mc.player : null;
        return p != null ? p.getXRot() : lastSentPitch;
    }

    /**
     * Прогнозирует позицию глаз игрока ПОСЛЕ travel() в текущем тике (вызывается в aiStep HEAD):
     * позволяет рассчитать точный pre-travel yaw под MoveFix без последующего сдвига yaw в onPostTravel().
     */
    public static Vec3 predictSelfEyePos(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        if (player.isPassenger() || player.isFallFlying()) {
            return eye;
        }
        Vec3 dm = player.getDeltaMovement();
        double dx;
        double dz;
        if (player.horizontalCollision) {
            dx = 0.0;
            dz = 0.0;
        } else if (player.onGround()) {
            // После трения 0.546 в конце прошлого тика фактический шаг следующего тика ~1.45x от сохранённого dm
            dx = Mth.clamp(dm.x * 1.45, -0.32, 0.32);
            dz = Mth.clamp(dm.z * 1.45, -0.32, 0.32);
        } else {
            dx = Mth.clamp(dm.x * 0.95, -0.42, 0.42);
            dz = Mth.clamp(dm.z * 0.95, -0.42, 0.42);
        }
        double dy = player.onGround() ? 0.0 : Mth.clamp((dm.y - 0.08) * 0.98, -0.45, 0.45);
        return eye.add(dx, dy, dz);
    }

    /**
     * MoveFix с умными исключениями: не вмешивается на лестницах, в воде/лаве,
     * в полёте на элитрах и верхом на транспорте (где ремап вызывает ложные откаты).
     */
    public static boolean isMoveFixActive(LocalPlayer player) {
        return rotating
                && ModConfig.moveFixEnabled
                && player != null
                && !player.isPassenger()
                && !player.isFallFlying()
                && !player.onClimbable()
                && !player.isInWater()
                && !player.isInLava()
                && !player.isSwimming();
    }

    public static boolean isSilentMoveFix(LocalPlayer player) {
        return isMoveFixActive(player) && ModConfig.moveFixMode == 0;
    }

    public static boolean isStrictMoveFix(LocalPlayer player) {
        return isMoveFixActive(player) && ModConfig.moveFixMode == 1;
    }

    /**
     * Нативный MoveFix для KeyboardInputMixin.tick().
     */
    public static Input remapKeyboardInput(LocalPlayer player, Input original) {
        if (original == null || !isMoveFixActive(player)) {
            return original;
        }

        if (isStrictMoveFix(player)) {
            boolean canSprint = original.sprint() && original.forward() && !original.backward() && !original.shift();
            if (canSprint == original.sprint()) {
                return original;
            }
            return new Input(
                    original.forward(), original.backward(), original.left(), original.right(),
                    original.jump(), original.shift(), canSprint
            );
        }

        int fwdIn = (original.forward() ? 1 : 0) - (original.backward() ? 1 : 0);
        int leftIn = (original.left() ? 1 : 0) - (original.right() ? 1 : 0);
        if (fwdIn == 0 && leftIn == 0) {
            if (!original.sprint()) return original;
            return new Input(false, false, false, false, original.jump(), original.shift(), false);
        }

        float moveYaw = player.getYRot();
        double radIn = Math.toRadians(moveYaw);
        double sinIn = Math.sin(radIn);
        double cosIn = Math.cos(radIn);
        double wantX = leftIn * cosIn - fwdIn * sinIn;
        double wantZ = fwdIn * cosIn + leftIn * sinIn;
        double wantLen = Math.hypot(wantX, wantZ);
        if (wantLen < 1.0e-6) {
            return original;
        }
        wantX /= wantLen;
        wantZ /= wantLen;

        double radSrv = Math.toRadians(currentYaw);
        double sinSrv = Math.sin(radSrv);
        double cosSrv = Math.cos(radSrv);

        int bestFwd = 0;
        int bestLeft = 0;
        double bestDot = -2.0;

        for (int f = -1; f <= 1; f++) {
            for (int l = -1; l <= 1; l++) {
                if (f == 0 && l == 0) continue;
                double sx = l * cosSrv - f * sinSrv;
                double sz = f * cosSrv + l * sinSrv;
                double sLen = Math.hypot(sx, sz);
                double dot = (wantX * sx + wantZ * sz) / sLen;
                if (dot > bestDot) {
                    bestDot = dot;
                    bestFwd = f;
                    bestLeft = l;
                }
            }
        }

        boolean outFwd = bestFwd > 0;
        boolean outBack = bestFwd < 0;
        boolean outLeft = bestLeft > 0;
        boolean outRight = bestLeft < 0;
        boolean outSprint = original.sprint() && outFwd && !outBack && !original.shift();

        return new Input(outFwd, outBack, outLeft, outRight, original.jump(), original.shift(), outSprint);
    }

    public static boolean isAdjustedForwardSprintSafe(LocalPlayer player) {
        if (player == null || player.input == null || !isMoveFixActive(player)) {
            return true;
        }
        Input kp = player.input.keyPresses;
        return kp != null && kp.forward() && !kp.backward() && !kp.shift();
    }

    // === Утилиты наведения: Мягкий Lead Aim, Центро-приоритетный Multi-Point Raytrace, строгий Raycast ===

    /**
     * Мягкий Lead Aim (0.30 тика, макс. ±0.22 бл.) — используется ТОЛЬКО для смещения точки внутри реального хитбокса.
     */
    public static AABB predictTargetBox(Entity target, boolean leadAim) {
        AABB box = target.getBoundingBox();
        if (!leadAim || !ModConfig.rotLeadAim) {
            return box;
        }
        double vx = Mth.clamp((target.getX() - target.xo) * 0.30, -0.22, 0.22);
        double vy = Mth.clamp((target.getY() - target.yo) * 0.15, -0.15, 0.15);
        double vz = Mth.clamp((target.getZ() - target.zo) * 0.30, -0.22, 0.22);
        if (vx * vx + vy * vy + vz * vz < 1.0e-5) {
            return box;
        }
        return box.move(vx, vy, vz);
    }

    public static AABB shrinkBox(AABB box, double inset) {
        double dx = (box.maxX - box.minX) * 0.5;
        double dy = (box.maxY - box.minY) * 0.5;
        double dz = (box.maxZ - box.minZ) * 0.5;
        double ix = Math.min(inset, Math.max(0.0, dx - 0.02));
        double iy = Math.min(inset, Math.max(0.0, dy - 0.02));
        double iz = Math.min(inset, Math.max(0.0, dz - 0.02));
        return box.deflate(ix, iy, iz);
    }

    /**
     * Центро-приоритетный Multi-Point Raytrace (схема LiquidBounce PointTracker).
     */
    public static Vec3 findBestAimPoint(
            LocalPlayer player, Vec3 eye, AABB rawBox, double range, double wallRange
    ) {
        if (rawBox.contains(eye)) {
            return rawBox.getCenter();
        }
        double rangeSq = range * range;
        Vec3 closestRaw = clampPointToBox(eye, rawBox);
        if (eye.distanceToSqr(closestRaw) > rangeSq) {
            return null;
        }

        AABB inner = shrinkBox(rawBox, 0.08);
        double minX = inner.minX, maxX = inner.maxX;
        double minY = inner.minY, maxY = inner.maxY;
        double minZ = inner.minZ, maxZ = inner.maxZ;
        double cx = (minX + maxX) * 0.5;
        double cz = (minZ + maxZ) * 0.5;
        double h = maxY - minY;
        double eyeClampedY = Mth.clamp(eye.y, minY + h * 0.22, minY + h * 0.84);

        // Приоритет 1: центр тела (максимальная устойчивость к GCD и стрейфам)
        Vec3[] centerCandidates = new Vec3[]{
                new Vec3(cx, eyeClampedY, cz),
                new Vec3(cx, minY + h * 0.60, cz),
                new Vec3(cx, minY + h * 0.82, cz),
                new Vec3(cx, minY + h * 0.28, cz)
        };
        for (Vec3 pt : centerCandidates) {
            if (eye.distanceToSqr(pt) <= rangeSq && canSeePoint(player, eye, pt)) {
                return pt;
            }
        }

        // Приоритет 2: внутренние края и ближайшая точка
        Vec3 closestInner = clampPointToBox(eye, inner);
        Vec3[] fallbackCandidates = new Vec3[]{
                closestInner,
                new Vec3(minX, eyeClampedY, cz),
                new Vec3(maxX, eyeClampedY, cz),
                new Vec3(cx, eyeClampedY, minZ),
                new Vec3(cx, eyeClampedY, maxZ),
                closestRaw
        };
        for (Vec3 pt : fallbackCandidates) {
            if (eye.distanceToSqr(pt) <= rangeSq && canSeePoint(player, eye, pt)) {
                return pt;
            }
        }

        // Приоритет 3: сквозь стены (только если wallRange > 0)
        if (wallRange > 0.0) {
            double effWallSq = Math.pow(Math.min(range, wallRange), 2);
            Vec3 prefWall = new Vec3(cx, eyeClampedY, cz);
            if (eye.distanceToSqr(prefWall) <= effWallSq) {
                return prefWall;
            }
            if (eye.distanceToSqr(closestInner) <= effWallSq) {
                return closestInner;
            }
            if (eye.distanceToSqr(closestRaw) <= effWallSq) {
                return closestRaw;
            }
        }
        return null;
    }

    public static boolean canSeePoint(LocalPlayer player, Vec3 eye, Vec3 point) {
        if (player == null || player.level() == null) return false;
        BlockHitResult hit = player.level().clip(new ClipContext(
                eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        return hit.getType() == HitResult.Type.MISS
                || hit.getLocation().distanceToSqr(point) < 0.0025;
    }

    public static boolean canSeeBlockFace(LocalPlayer player, Vec3 eye, BlockPos targetBlock, Vec3 facePoint) {
        if (player == null || player.level() == null || targetBlock == null) return false;
        BlockHitResult hit = player.level().clip(new ClipContext(
                eye, facePoint, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        return hit.getType() == HitResult.Type.MISS
                || hit.getBlockPos().equals(targetBlock)
                || hit.getLocation().distanceToSqr(facePoint) < 0.0025;
    }

    public static boolean isDeadzoneHolding(LocalPlayer player, Vec3 eye, AABB realBox, double range, double wallRange) {
        if (!ModConfig.rotDeadzone || !rotating) {
            return false;
        }
        AABB core = shrinkBox(realBox, 0.12);
        Vec3 look = viewVector(lastSentYaw, lastSentPitch);
        Vec3 end = eye.add(look.scale(range));
        Optional<Vec3> hit = core.clip(eye, end);
        if (hit.isEmpty()) {
            return false;
        }
        Vec3 hitPt = hit.get();
        if (canSeePoint(player, eye, hitPt)) {
            return true;
        }
        return wallRange > 0.0 && eye.distanceTo(hitPt) <= Math.min(range, wallRange);
    }

    public static boolean isWithinFov(LocalPlayer player, Vec3 eye, Vec3 point, int fovDeg) {
        if (fovDeg >= 360 || player == null) {
            return true;
        }
        Vec3 toPoint = point.subtract(eye);
        double lenSq = toPoint.lengthSqr();
        if (lenSq < 1.0e-6) {
            return true;
        }
        Vec3 look = viewVector(player.getYRot(), player.getXRot());
        double dot = look.dot(toPoint.scale(1.0 / Math.sqrt(lenSq)));
        double angle = Math.toDegrees(Math.acos(Mth.clamp(dot, -1.0, 1.0)));
        return angle <= (fovDeg * 0.5);
    }

    public static float getYawTo(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
    }

    public static float getPitchTo(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        return (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
    }

    public static Vec3 clampPointToBox(Vec3 eye, AABB box) {
        return new Vec3(
                Mth.clamp(eye.x, box.minX, box.maxX),
                Mth.clamp(eye.y, box.minY, box.maxY),
                Mth.clamp(eye.z, box.minZ, box.maxZ)
        );
    }

    public static Vec3 viewVector(float yaw, float pitch) {
        float pitchRad = pitch * Mth.DEG_TO_RAD;
        float yawRad = -yaw * Mth.DEG_TO_RAD;
        float cosYaw = Mth.cos(yawRad);
        float sinYaw = Mth.sin(yawRad);
        float cosPitch = Mth.cos(pitchRad);
        float sinPitch = Mth.sin(pitchRad);
        return new Vec3(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
    }

    /**
     * Строгий серверный Raycast по реальной сущности (без завышения range):
     * проверяет пересечение отправленного луча с реальным хитбоксом цели, дистанцию и видимость.
     */
    public static boolean isServerAimedAtEntity(
            LocalPlayer player, Vec3 eye, Entity target, double range, double wallRange
    ) {
        if (player == null || target == null) return false;
        AABB realBox = target.getBoundingBox();
        double pick = Math.max(0.0, target.getPickRadius());
        if (pick > 0.0) {
            realBox = realBox.inflate(pick);
        }
        if (realBox.contains(eye)) {
            return true;
        }
        Vec3 look = viewVector(getEffectiveYaw(), getEffectivePitch());
        Vec3 end = eye.add(look.scale(range));
        Optional<Vec3> hit = realBox.clip(eye, end);
        if (hit.isEmpty()) {
            return false;
        }
        Vec3 hitPt = hit.get();
        double dist = eye.distanceTo(hitPt);
        if (dist > range) {
            return false;
        }
        if (canSeePoint(player, eye, hitPt)) {
            return true;
        }
        return wallRange > 0.0 && dist <= Math.min(range, wallRange);
    }

    public static boolean isServerAimedAtBlock(
            LocalPlayer player, Vec3 eye, BlockPos blockPos, double range, boolean allowThroughWalls
    ) {
        if (player == null || blockPos == null) return false;
        AABB box = new AABB(blockPos);
        if (box.contains(eye)) {
            return true;
        }
        Vec3 look = viewVector(getEffectiveYaw(), getEffectivePitch());
        Vec3 end = eye.add(look.scale(range + 0.08));
        Optional<Vec3> hit = box.inflate(0.01).clip(eye, end);
        if (hit.isEmpty()) {
            return false;
        }
        Vec3 hitPt = hit.get();
        if (eye.distanceTo(hitPt) > range + 0.08) {
            return false;
        }
        return allowThroughWalls || canSeeBlockFace(player, eye, blockPos, hitPt);
    }

    public static boolean isServerAimedAtBox(Vec3 eye, AABB box, double range) {
        if (box.contains(eye)) {
            return true;
        }
        float useYaw = getEffectiveYaw();
        float usePitch = getEffectivePitch();
        Vec3 look = viewVector(useYaw, usePitch);
        Vec3 end = eye.add(look.scale(range + 0.05));
        Optional<Vec3> hit = box.inflate(0.01).clip(eye, end);
        return hit.isPresent();
    }
}
