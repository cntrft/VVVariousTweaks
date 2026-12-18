package org.lavaelytraunfix;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lavaelytraunfix.core.RotationManager;
import org.lavaelytraunfix.core.SetbackTracker;


/**
 * Firework HyperSpeed & Control v3 (EXP-09 + EXP-18 для GrimAC 2.3.75 / Minecraft 26.3):
 * - EXP-09: Независимый поосевой зажим fireworksBox ([-1.7, +1.7] по X/Y/Z) -> ~33 бл/с прямо,
 *   ~46.7 бл/с по диагонали 45° и до ~58 бл/с по 3D-диагонали с offset = 0, тормоз по Shift и WASD-стрейф.
 * - Auto-Rocket: автоматически поджигает следующую ракету из руки/оффхенда без просадки скорости.
 * - Auto-45°: выравнивает серверный угол по ближайшей 45°-диагонали для постоянных ~46.7 бл/с.
 * - EXP-18 (Portal Rocketless ∞) + Auto-Portal Latch:
 *   точное окно захвата 250 мс (только если ракета реально была жива при RESPAWN), автосброс при серии откатов,
 *   и автозапуск фейерверка на 66–70 тике стояния в портале Незера (прыжок -> ElytraRecast -> ракета).
 */
public final class FireworkHyperSpeed {
    private static final String ROT_OWNER = "fireworkhyper";
    private static final int ROT_PRIORITY = RotationManager.PRIO_SCAFFOLD + 5;
    private static final double BOX_SAFETY_MARGIN = 0.04;
    private static final long PORTAL_LATCH_WINDOW_MS = 250L;

    private static int attachedTicks = 0;
    private static int rocketGraceTicks = 0;
    private static int autoRocketCooldown = 0;
    private static long lastAttachedRocketMs = 0L;
    private static Object lastSessionConnection = null;
    private static Object lastObservedLevel = null;
    private static boolean portalLatched = false;
    private static int portalSetbackStreak = 0;
    private static int portalCleanFlightTicks = 0;
    private static int portalSpawnGraceTicks = 0;
    private static boolean wasInPortalSetbackWindow = false;

    // Auto-Portal Latch (внутри портала Незера): 4-тиковая легитная последовательность через keyJump
    // step 0=ждём, 1=нажали Space (прыжок), 2=отпустили Space (сброс lastOnGround/ElytraB),
    // 3=нажали Space (ванильное раскрытие элитр), 4=отпустили Space + пуск ракеты
    private static int portalInsideTicks = 0;
    private static int portalSeqStep = 0;
    private static boolean portalHoldingJump = false;
    private static boolean portalRocketFired = false;
    private static boolean portalHoldBrake = false;

    private static boolean controllingNow = false;
    private static boolean brakingNow = false;

    private FireworkHyperSpeed() {}

    /**
     * Мягкий сброс при приземлении/переходе (сохраняет EXP-18 portalLatched в пределах той же сессии)
     */
    public static void reset() {
        attachedTicks = 0;
        rocketGraceTicks = 0;
        autoRocketCooldown = 0;
        releasePortalJumpKey();
        portalInsideTicks = 0;
        portalSeqStep = 0;
        portalRocketFired = false;
        portalHoldBrake = false;
        controllingNow = false;
        brakingNow = false;
        RotationManager.clearOwner(ROT_OWNER);
    }

    public static void clearPortalLatch() {
        portalLatched = false;
        portalSetbackStreak = 0;
        portalCleanFlightTicks = 0;
        portalSpawnGraceTicks = 0;
        wasInPortalSetbackWindow = false;
        lastAttachedRocketMs = 0L;
        lastSessionConnection = null;
        lastObservedLevel = null;
        reset();
    }

    public static void toggle() {
        ModConfig.fireworkHyperEnabled = !ModConfig.fireworkHyperEnabled;
        if (!ModConfig.fireworkHyperEnabled) {
            reset();
        }
        ModConfig.save();
        ChatCommands.sendChat("§b[VVVariousTweaks] §fFirework HyperSpeed: " + (ModConfig.fireworkHyperEnabled ? "§aВКЛ" : "§7ВЫКЛ"));
    }

    public static void togglePortalLatchManual() {
        portalLatched = !portalLatched;
        portalSetbackStreak = 0;
        portalCleanFlightTicks = 0;
        portalSpawnGraceTicks = 20;
        wasInPortalSetbackWindow = false;
        if (portalLatched) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) {
                lastSessionConnection = mc.player.connection;
            }
            ChatCommands.sendChat("§b[VVVariousTweaks] §a[FW-HYPER ∞] §fРежим без ракет включён вручную (убедитесь, что влетели в портал на ракете).");
        } else {
            reset();
            ChatCommands.sendChat("§b[VVVariousTweaks] §7[FW-HYPER ∞] Режим без ракет сброшен.");
        }
    }

    /**
     * Вызывается из LocalPlayerMixin.handlePacketEngine() при смене измерения (oldLevel != player.level()).
     */
    public static void onDimensionChange(LocalPlayer player) {
        if (player == null) {
            clearPortalLatch();
            return;
        }
        Object conn = player.connection;
        if (lastSessionConnection != null && conn != lastSessionConnection) {
            clearPortalLatch();
            lastSessionConnection = conn;
            return;
        }
        lastSessionConnection = conn;
        lastObservedLevel = player.level();

        // Проверяем тиковое состояние ДО экрана загрузки мира (wall-clock 250мс ломался на Loading terrain):
        // rocketGraceTicks > 0 означает, что ракета была жива на последнем тике перед выгрузкой старого мира.
        boolean rocketConfirmedAlive = rocketGraceTicks > 0;
        boolean rocketWasAliveAtTeleport = rocketConfirmedAlive || portalRocketFired;
        if (ModConfig.fireworkHyperPortal && rocketWasAliveAtTeleport) {
            boolean wasLatched = portalLatched;
            portalLatched = true;
            portalSetbackStreak = 0;
            portalCleanFlightTicks = 0;
            portalSpawnGraceTicks = 25;
            wasInPortalSetbackWindow = true;
            if (!wasLatched) {
                if (rocketConfirmedAlive) {
                    ChatCommands.sendChat("§b[VVVariousTweaks] §a[FW-HYPER ∞] §fПортал-баг (EXP-18) активирован §a(ракета подтверждена)§f! Полёт без ракет активен до перезахода.");
                } else {
                    ChatCommands.sendChat("§b[VVVariousTweaks] §e[FW-HYPER ∞] §fПортал-баг активирован §e(ракета в последний тик — если откатит, убавь «Тик в портале» на 2-3т)§f.");
                }
            }
        }
    }

    /**
     * Вызывается из FireworkRocketEntityMixin.adjustFireworkVelocity() на каждом тике прикреплённой ракеты.
     * Всегда фиксирует время ракеты (для EXP-18 даже если модуль включат позже).
     * Возвращает true, если нужно подавить ванильный лимит 1.5 бл/т.
     */
    public static boolean onRocketTick(LocalPlayer player) {
        if (player == null || !player.isAlive() || !player.isFallFlying()) {
            return false;
        }
        lastAttachedRocketMs = System.currentTimeMillis();
        lastSessionConnection = player.connection;
        rocketGraceTicks = 2;

        if (!ModConfig.fireworkHyperEnabled
                || LavaSpoofState.isActive()
                || ModConfig.elytraControlEnabled) {
            return false;
        }
        attachedTicks = Math.min(attachedTicks + 1, 1000);
        if (!SetbackTracker.hasPassed(250L)) {
            return false;
        }
        // 1-тиковый прогрев: даём GrimAC подтвердить ENTITY_METADATA (attachedEntityId) до первого буста
        return attachedTicks >= 2 || RocketExtender.isExtending() || isPortalLatchedActive();
    }

    public static boolean isPortalLatchedActive() {
        return ModConfig.fireworkHyperEnabled && ModConfig.fireworkHyperPortal && portalLatched;
    }

    public static boolean isControllingNow() {
        return ModConfig.fireworkHyperEnabled && controllingNow;
    }

    public static boolean isBrakingNow() {
        return ModConfig.fireworkHyperEnabled && brakingNow;
    }

    /**
     * Шаг 1 (в MovementFeatures.onAiStepHead ДО RotationManager.tick):
     * Обрабатывает Auto-Portal Latch, Auto-Rocket, Auto-45° и скрытый WASD-стрейф.
     */
    public static void tickPreRotation(LocalPlayer player) {
        controllingNow = false;
        brakingNow = false;

        if (autoRocketCooldown > 0) {
            autoRocketCooldown--;
        }
        if (portalSpawnGraceTicks > 0) {
            portalSpawnGraceTicks--;
        }

        if (player == null || player.level() == null) {
            clearPortalLatch();
            return;
        }
        if (lastSessionConnection != null && player.connection != lastSessionConnection) {
            clearPortalLatch();
        }
        lastSessionConnection = player.connection;

        // КРИТИЧНО: проверяем смену измерения ДО tickAutoPortalLatch() и ДО проверки !player.isFallFlying(),
        // потому что LocalPlayer.aiStep() выполняется РАНЬШЕ sendPosition() — иначе флаги rocketGraceTicks
        // и portalRocketFired успевали сброситься до вызова onDimensionChange() из LocalPlayerMixin!
        if (lastObservedLevel != null && player.level() != lastObservedLevel) {
            if (player.isAlive()) {
                onDimensionChange(player);
            }
            lastObservedLevel = player.level();
        } else if (lastObservedLevel == null) {
            lastObservedLevel = player.level();
        }

        if (!ModConfig.fireworkHyperEnabled
                || !player.isAlive()
                || LavaSpoofState.isActive()
                || ModConfig.elytraControlEnabled) {
            if (attachedTicks > 0 || rocketGraceTicks > 0 || portalInsideTicks > 0) {
                reset();
            } else {
                RotationManager.clearOwner(ROT_OWNER);
            }
            return;
        }

        // Автозапуск фейерверка на 66–70 тике стояния в портале Незера для надёжного EXP-18
        tickAutoPortalLatch(player);

        if (!player.isFallFlying()) {
            if (attachedTicks > 0 || rocketGraceTicks > 0) {
                attachedTicks = 0;
                rocketGraceTicks = 0;
            }
            RotationManager.clearOwner(ROT_OWNER);
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean screenOpen = mc.gui != null && mc.gui.screen() != null;
        boolean shiftDown = !screenOpen && mc.options != null && mc.options.keyShift.isDown();

        // Автосброс portalLatched только по 3 ОТДЕЛЬНЫМ откатам после прогрева спавна (фронт события, а не каждый тик окна 250мс!)
        if (isPortalLatchedActive()) {
            boolean inSetbackNow = !SetbackTracker.hasPassed(250L);
            if (portalSpawnGraceTicks > 0) {
                wasInPortalSetbackWindow = inSetbackNow;
                portalSetbackStreak = 0;
            } else if (inSetbackNow) {
                if (!wasInPortalSetbackWindow) {
                    portalSetbackStreak++;
                    portalCleanFlightTicks = 0;
                    if (portalSetbackStreak >= 3) {
                        portalLatched = false;
                        portalSetbackStreak = 0;
                        ChatCommands.sendChat("§b[VVVariousTweaks] §e[FW-HYPER ∞] §fСерия откатов (3×) — режим без ракет сброшен (подкрути «Тик в портале»).");
                    }
                }
                wasInPortalSetbackWindow = true;
            } else {
                wasInPortalSetbackWindow = false;
                portalCleanFlightTicks++;
                if (portalCleanFlightTicks >= 20) {
                    portalSetbackStreak = 0;
                }
            }
        }

        if (RocketExtender.isExtending() || isPortalLatchedActive()) {
            rocketGraceTicks = Math.max(rocketGraceTicks, 2);
            attachedTicks = Math.max(attachedTicks, 2);
        }

        // Auto-Rocket: автоматически поджигает следующую ракету, чтобы скорость не падала
        if (ModConfig.fireworkHyperAutoRocket
                && !isPortalLatchedActive()
                && !RocketExtender.isExtending()
                && !(ModConfig.fireworkHyperBrake && shiftDown)
                && !screenOpen
                && autoRocketCooldown <= 0
                && mc.gameMode != null) {
            boolean rocketEnding = rocketGraceTicks <= 1;
            if (rocketEnding) {
                InteractionHand fwHand = LavaSpoofState.findFireworkHand(player);
                if (fwHand != null) {
                    useFireworkInternal(mc, player, fwHand);
                    autoRocketCooldown = 12;
                }
            }
        }

        if (rocketGraceTicks <= 0) {
            attachedTicks = 0;
            RotationManager.clearOwner(ROT_OWNER);
            return;
        }
        rocketGraceTicks--;

        if (attachedTicks < 2 || !SetbackTracker.hasPassed(250L)) {
            RotationManager.clearOwner(ROT_OWNER);
            return;
        }

        if (ModConfig.fireworkHyperBrake && shiftDown) {
            RotationManager.clearOwner(ROT_OWNER);
            return;
        }

        if (screenOpen || mc.options == null) {
            RotationManager.clearOwner(ROT_OWNER);
            return;
        }

        boolean up = mc.options.keyUp.isDown();
        boolean down = mc.options.keyDown.isDown();
        boolean left = mc.options.keyLeft.isDown();
        boolean right = mc.options.keyRight.isDown();
        boolean jump = mc.options.keyJump.isDown();

        int fwd = (up ? 1 : 0) - (down ? 1 : 0);
        int side = (left ? 1 : 0) - (right ? 1 : 0);
        boolean wantStrafe = ModConfig.fireworkHyperStrafe && ((side != 0) || (fwd < 0) || jump);

        if (wantStrafe) {
            float camYaw = player.getYRot();
            float camPitch = player.getXRot();
            float targetYaw = camYaw;
            if (fwd != 0 || side != 0) {
                double angleRad = Math.atan2(-side, fwd);
                targetYaw = camYaw + (float) Math.toDegrees(angleRad);
            }
            float targetPitch;
            if (jump) {
                targetPitch = (fwd != 0 || side != 0) ? -38.0F : -82.0F;
            } else if (ModConfig.fireworkHyperLevelLock && Math.abs(camPitch) < 12.0F) {
                targetPitch = 0.0F;
            } else {
                targetPitch = camPitch;
            }
            RotationManager.request(ROT_OWNER, ROT_PRIORITY, targetYaw, targetPitch, 2, false);
        } else if (ModConfig.fireworkHyperAutoDiag) {
            // Auto-45°: выравниваем серверный yaw на ближайшую диагональ (45°, 135°, -135°, -45°) -> ~46.7 бл/с
            float camYaw = player.getYRot();
            float camPitch = player.getXRot();
            float diagYaw = Math.round((camYaw - 45.0F) / 90.0F) * 90.0F + 45.0F;
            float targetPitch = (ModConfig.fireworkHyperLevelLock && Math.abs(camPitch) < 12.0F) ? 0.0F : camPitch;
            RotationManager.request(ROT_OWNER, ROT_PRIORITY, diagYaw, targetPitch, 2, false);
        } else {
            RotationManager.clearOwner(ROT_OWNER);
        }
    }

    private static void releasePortalJumpKey() {
        if (portalHoldingJump) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.options != null) {
                mc.options.keyJump.setDown(false);
            }
            portalHoldingJump = false;
        }
    }

    private static void tickAutoPortalLatch(LocalPlayer player) {
        portalHoldBrake = false;
        if (!ModConfig.fireworkHyperAutoPortal || !ModConfig.fireworkHyperPortal || portalLatched) {
            releasePortalJumpKey();
            portalInsideTicks = 0;
            portalSeqStep = 0;
            portalRocketFired = false;
            return;
        }
        Level level = player.level();
        BlockPos feet = player.blockPosition();
        boolean inPortal = level.getBlockState(feet).getBlock() instanceof NetherPortalBlock
                || level.getBlockState(feet.above()).getBlock() instanceof NetherPortalBlock;
        if (!inPortal) {
            releasePortalJumpKey();
            portalInsideTicks = 0;
            portalSeqStep = 0;
            portalRocketFired = false;
            return;
        }

        portalInsideTicks++;
        if (portalRocketFired) {
            releasePortalJumpKey();
            // Удерживаем игрока внутри рамки портала (0.0 бл/с внутри fireworksBox), чтобы ракета не вынесла наружу до RESPAWN
            portalHoldBrake = true;
            return;
        }

        int triggerTick = ModConfig.clamp(ModConfig.fireworkHyperPortalTick, 5, 75);
        if (portalInsideTicks < triggerTick) {
            releasePortalJumpKey();
            portalSeqStep = 0;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null || mc.options == null || !LavaSpoofState.hasUsableElytra(player)) {
            releasePortalJumpKey();
            return;
        }
        InteractionHand fwHand = ensureFireworkHand(player);
        if (fwHand == null) {
            releasePortalJumpKey();
            return;
        }

        // Если элитры уже раскрыты — сразу запускаем ракету
        if (player.isFallFlying()) {
            releasePortalJumpKey();
            useFireworkInternal(mc, player, fwHand);
            portalRocketFired = true;
            portalHoldBrake = true;
            autoRocketCooldown = 15;
            return;
        }

        // Легитная 4-тиковая последовательность через реальный keyJump (0 откатов Simulation и ElytraB/F):
        // 0 -> 1: зажимаем Space на земле (PLAYER_INPUT jump=true + ванильный прыжок)
        // 1 -> 2: отпускаем Space в воздухе (PLAYER_INPUT jump=false + сброс lastOnGround)
        // 2 -> 3: зажимаем Space в воздухе (PLAYER_INPUT jump=true + ванильное раскрытие элитр)
        // 3 -> 4: отпускаем Space (на этом тике isFallFlying() уже true -> сработает ветка выше)
        if (portalSeqStep == 0) {
            if (player.onGround()) {
                mc.options.keyJump.setDown(true);
                portalHoldingJump = true;
                portalSeqStep = 1;
            } else {
                releasePortalJumpKey();
                portalSeqStep = 2;
            }
        } else if (portalSeqStep == 1) {
            releasePortalJumpKey();
            portalSeqStep = 2;
        } else if (portalSeqStep == 2) {
            if (!player.onGround()) {
                mc.options.keyJump.setDown(true);
                portalHoldingJump = true;
                portalSeqStep = 3;
            } else {
                // Если не успели оторваться — повторяем прыжок
                mc.options.keyJump.setDown(true);
                portalHoldingJump = true;
                portalSeqStep = 1;
            }
        } else {
            releasePortalJumpKey();
            portalSeqStep = 0;
        }
    }

    /**
     * Шаг 2 (в MovementFeatures.onAiStepHead СРАЗУ ПОСЛЕ RotationManager.tick, ДО LocalPlayer.travel):
     * Вычисляет точный fireworksBox GrimAC 2.3.75 и решает обратную задачу элитр для нулевого offset.
     */
    public static void applyPreTravelVelocity(LocalPlayer player) {
        if (!ModConfig.fireworkHyperEnabled
                || player == null
                || !player.isAlive()
                || player.level() == null
                || !player.isFallFlying()
                || LavaSpoofState.isActive()
                || ModConfig.elytraControlEnabled
                || attachedTicks < 2
                || rocketGraceTicks <= 0
                || !SetbackTracker.hasPassed(250L)) {
            controllingNow = false;
            brakingNow = false;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean screenOpen = mc.gui != null && mc.gui.screen() != null;
        boolean shiftDown = !screenOpen && mc.options != null && mc.options.keyShift.isDown();
        boolean jumpDown = !screenOpen && mc.options != null && mc.options.keyJump.isDown();

        float clientYaw = player.getYRot();
        float clientPitch = player.getXRot();
        float serverYaw = RotationManager.getEffectiveYaw();
        float serverPitch = RotationManager.getEffectivePitch();
        float lastServerYaw = RotationManager.getLastSentYaw();
        float lastServerPitch = RotationManager.getLastSentPitch();

        // Текущая скорость на входе в тик = clientVelocity в GrimAC
        Vec3 o = player.getDeltaMovement();

        // 1. Точный консервативный fireworksBox GrimAC 2.3.75 (anti=0.0 -> безопасно даже при isPointThree)
        Vec3 curLook = lookVec(serverYaw, serverPitch);
        Vec3 lastLook = lookVec(lastServerYaw, lastServerPitch);

        double fwMinX = Math.max(-1.7, (Math.min(0.0, curLook.x) + Math.min(0.0, lastLook.x)) * 1.7);
        double fwMinY = Math.max(-1.7, (Math.min(0.0, curLook.y) + Math.min(0.0, lastLook.y)) * 1.7);
        double fwMinZ = Math.max(-1.7, (Math.min(0.0, curLook.z) + Math.min(0.0, lastLook.z)) * 1.7);
        double fwMaxX = Math.min(1.7, (Math.max(0.0, curLook.x) + Math.max(0.0, lastLook.x)) * 1.7);
        double fwMaxY = Math.min(1.7, (Math.max(0.0, curLook.y) + Math.max(0.0, lastLook.y)) * 1.7);
        double fwMaxZ = Math.min(1.7, (Math.max(0.0, curLook.z) + Math.max(0.0, lastLook.z)) * 1.7);

        // 2. Границы допустимого фактического перемещения в PredictionEngine.java:532-541
        Vec3 e = simulateElytraMove(o, serverYaw, serverPitch);
        double bMinX = e.x + Math.min(0.0, fwMinX - o.x);
        double bMinY = e.y + Math.min(0.0, fwMinY - o.y);
        double bMinZ = e.z + Math.min(0.0, fwMinZ - o.z);
        double bMaxX = e.x + Math.max(0.0, fwMaxX - o.x);
        double bMaxY = e.y + Math.max(0.0, fwMaxY - o.y);
        double bMaxZ = e.z + Math.max(0.0, fwMaxZ - o.z);

        double sMinX = shrinkMin(bMinX, bMaxX, BOX_SAFETY_MARGIN);
        double sMaxX = shrinkMax(bMinX, bMaxX, BOX_SAFETY_MARGIN);
        double sMinY = shrinkMin(bMinY, bMaxY, BOX_SAFETY_MARGIN);
        double sMaxY = shrinkMax(bMinY, bMaxY, BOX_SAFETY_MARGIN);
        double sMinZ = shrinkMin(bMinZ, bMaxZ, BOX_SAFETY_MARGIN);
        double sMaxZ = shrinkMax(bMinZ, bMaxZ, BOX_SAFETY_MARGIN);

        double targetX;
        double targetY;
        double targetZ;

        if ((ModConfig.fireworkHyperBrake && shiftDown) || portalHoldBrake) {
            // Мгновенная остановка в воздухе (0.0 всегда в коридоре fireworksBox)
            targetX = clamp(0.0, sMinX, sMaxX);
            targetY = clamp(0.0, sMinY, sMaxY);
            targetZ = clamp(0.0, sMinZ, sMaxZ);
            brakingNow = true;
        } else {
            double maxBpt = ModConfig.clamp(ModConfig.fireworkHyperMaxBps, 30, 58) / 20.0;
            if (ModConfig.antiMovedWronglyEnabled) {
                maxBpt = Math.min(maxBpt, 36.0 / 20.0);
            }

            boolean levelLock = ModConfig.fireworkHyperLevelLock
                    && !jumpDown
                    && Math.abs(serverPitch) < 12.0F;
            if (ModConfig.fireworkHyperAutoDiag) {
                // Выжимаем X/Z к углу безопасного бокса (полная диагональ ~46.7 бл/с)
                targetX = curLook.x > 0.04 ? sMaxX : (curLook.x < -0.04 ? sMinX : clamp(0.0, sMinX, sMaxX));
                targetZ = curLook.z > 0.04 ? sMaxZ : (curLook.z < -0.04 ? sMinZ : clamp(0.0, sMinZ, sMaxZ));
                targetY = levelLock ? clamp(0.0, sMinY, sMaxY)
                        : (curLook.y > 0.04 ? sMaxY : (curLook.y < -0.04 ? sMinY : clamp(0.0, sMinY, sMaxY)));
            } else {
                // Летим строго по линии взгляда на максимальной скорости, допустимой fireworksBox
                double dirX = curLook.x;
                double dirY = levelLock ? 0.0 : curLook.y;
                double dirZ = curLook.z;
                double t = maxBpt;
                if (dirX > 1.0e-5) t = Math.min(t, sMaxX / dirX);
                else if (dirX < -1.0e-5) t = Math.min(t, sMinX / dirX);
                if (dirY > 1.0e-5) t = Math.min(t, sMaxY / dirY);
                else if (dirY < -1.0e-5) t = Math.min(t, sMinY / dirY);
                if (dirZ > 1.0e-5) t = Math.min(t, sMaxZ / dirZ);
                else if (dirZ < -1.0e-5) t = Math.min(t, sMinZ / dirZ);
                t = Math.max(0.0, t);
                targetX = clamp(dirX * t, sMinX, sMaxX);
                targetY = levelLock ? clamp(0.0, sMinY, sMaxY) : clamp(dirY * t, sMinY, sMaxY);
                targetZ = clamp(dirZ * t, sMinZ, sMaxZ);
            }

            double mag = Math.sqrt(targetX * targetX + targetY * targetY + targetZ * targetZ);
            if (mag > maxBpt && mag > 1.0e-5) {
                double scale = maxBpt / mag;
                targetX = clamp(targetX * scale, sMinX, sMaxX);
                targetY = clamp(targetY * scale, sMinY, sMaxY);
                targetZ = clamp(targetZ * scale, sMinZ, sMaxZ);
            }

            if (ModConfig.fireworkHyperWallSafe) {
                double checkMag = Math.sqrt(targetX * targetX + targetY * targetY + targetZ * targetZ);
                if (checkMag > 0.5) {
                    AABB ahead = player.getBoundingBox().move(targetX * 1.4, targetY * 1.4, targetZ * 1.4);
                    if (!player.level().noCollision(player, ahead)) {
                        double safeScale = 0.28 / checkMag;
                        targetX = clamp(targetX * safeScale, sMinX, sMaxX);
                        targetY = clamp(targetY * safeScale, sMinY, sMaxY);
                        targetZ = clamp(targetZ * safeScale, sMinZ, sMaxZ);
                    }
                }
            }
        }

        // 3. Решаем обратную задачу LocalPlayer.travel() (клиент использует clientYaw/clientPitch!)
        Vec3 desiredActual = new Vec3(targetX, targetY, targetZ);
        Vec3 preTravel = solvePreTravel(desiredActual, clientYaw, clientPitch);

        player.setDeltaMovement(preTravel);
        controllingNow = true;
    }

    private static Vec3 lookVec(float yawDeg, float pitchDeg) {
        double ry = Math.toRadians(yawDeg);
        double rp = Math.toRadians(pitchDeg);
        double xz = Math.cos(rp);
        return new Vec3(-xz * Math.sin(ry), -Math.sin(rp), xz * Math.cos(ry));
    }

    private static Vec3 simulateElytraMove(Vec3 v, float yawDeg, float pitchDeg) {
        double vx = v.x;
        double vy = v.y;
        double vz = v.z;

        Vec3 look = lookVec(yawDeg, pitchDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double horizSqrt = Math.sqrt(look.x * look.x + look.z * look.z);
        double horizLen = Math.sqrt(vx * vx + vz * vz);
        double cosP = Math.cos(pitchRad);
        double vertCos = cosP * cosP;

        vy += 0.08 * (-1.0 + vertCos * 0.75);
        if (vy < 0.0 && horizSqrt > 0.0) {
            double d5 = vy * -0.1 * vertCos;
            vx += look.x * d5 / horizSqrt;
            vy += d5;
            vz += look.z * d5 / horizSqrt;
        }
        if (pitchRad < 0.0 && horizSqrt > 0.0) {
            double d5 = horizLen * (-Math.sin(pitchRad)) * 0.04;
            vx += -look.x * d5 / horizSqrt;
            vy += d5 * 3.2;
            vz += -look.z * d5 / horizSqrt;
        }
        if (horizSqrt > 0.0) {
            vx += (look.x / horizSqrt * horizLen - vx) * 0.1;
            vz += (look.z / horizSqrt * horizLen - vz) * 0.1;
        }

        return new Vec3(vx * 0.99, vy * 0.98, vz * 0.99);
    }

    private static Vec3 solvePreTravel(Vec3 desiredActual, float clientYaw, float clientPitch) {
        double vx = desiredActual.x;
        double vy = desiredActual.y;
        double vz = desiredActual.z;
        for (int i = 0; i < 4; i++) {
            Vec3 sim = simulateElytraMove(new Vec3(vx, vy, vz), clientYaw, clientPitch);
            vx += desiredActual.x - sim.x;
            vy += desiredActual.y - sim.y;
            vz += desiredActual.z - sim.z;
        }
        return new Vec3(vx, vy, vz);
    }

    private static double shrinkMin(double min, double max, double margin) {
        return (min + margin < max - margin) ? (min + margin) : ((min + max) * 0.5);
    }

    private static double shrinkMax(double min, double max, double margin) {
        return (min + margin < max - margin) ? (max - margin) : ((min + max) * 0.5);
    }

    private static InteractionHand ensureFireworkHand(LocalPlayer player) {
        InteractionHand hand = LavaSpoofState.findFireworkHand(player);
        if (hand != null) {
            return hand;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(Items.FIREWORK_ROCKET)) {
                player.getInventory().setSelectedSlot(slot);
                return InteractionHand.MAIN_HAND;
            }
        }
        return null;
    }

    private static void useFireworkInternal(Minecraft mc, LocalPlayer player, InteractionHand hand) {
        if (mc == null || mc.gameMode == null || player == null || hand == null) {
            return;
        }
        LavaSpoofState.sendingInternalUseItem = true;
        try {
            mc.gameMode.useItem(player, hand);
        } finally {
            LavaSpoofState.sendingInternalUseItem = false;
        }
    }

    private static double clamp(double val, double min, double max) {
        return Mth.clamp(val, min, max);
    }
}
