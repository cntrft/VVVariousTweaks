package org.lavaelytraunfix;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lavaelytraunfix.core.SetbackTracker;


/**
 * Strider/Pig Fly (чистая стабильная база 4.7.9 под GrimAC 2.3.75 / Minecraft 26.3):
 * - Цикл строго в такт с 3-тиковым трекером сервера (Dummy = 2 по умолчанию):
 *   2 dummy-тика (отмена VEHICLE_MOVE при штатных PLAYER_ROTATION и CLIENT_TICK_END) -> 1 move-тик
 *   с чистым ребейзом в пределах ±0.43 (actualMovement = (0,0,0), offset = 0).
 * - 3-тиковый прогрев при посадке или переключении на удочку (убирает eject при посадке).
 * - Безопасный спуск взглядом -0.06 за цикл (строго внутри нижней границы Grim -0.0728).
 * - Защита уровня воды: анти-кик и спуск взглядом не опускают anchorPos.y ниже поверхности воды.
 */
public final class StriderPigFly {
    private static int activeVehicleId = -1;
    private static boolean hadRequiredStick = false;
    private static int mountWarmupTicks = 0;

    private static Vec3 anchorPos = null;
    private static int dummyTicksSent = 0;
    private static volatile boolean suppressNextVehicleMove = false;
    private static boolean controllingVehicle = false;
    private static double trackedVelY = 0.0;
    private static int airborneTicks = 0;
    private static int setbackPauseTicks = 0;

    private StriderPigFly() {}

    public static void reset() {
        activeVehicleId = -1;
        hadRequiredStick = false;
        mountWarmupTicks = 0;
        anchorPos = null;
        dummyTicksSent = 0;
        suppressNextVehicleMove = false;
        controllingVehicle = false;
        trackedVelY = 0.0;
        airborneTicks = 0;
        setbackPauseTicks = 0;
    }

    public static void toggle() {
        ModConfig.striderPigFlyEnabled = !ModConfig.striderPigFlyEnabled;
        if (!ModConfig.striderPigFlyEnabled) {
            reset();
        }
        ModConfig.save();
        ChatCommands.sendChat("§b[VVVariousTweaks] §fStrider/Pig Fly: " + (ModConfig.striderPigFlyEnabled ? "§aВКЛ" : "§7ВЫКЛ"));
    }

    public static boolean isControllingVehicle() {
        return ModConfig.striderPigFlyEnabled && controllingVehicle;
    }


    public static void onServerVehicleTeleport() {
        anchorPos = null;
        dummyTicksSent = 0;
        suppressNextVehicleMove = false;
        trackedVelY = 0.0;
        setbackPauseTicks = 3;
    }

    /**
     * Вызывается из ClientCommonPacketListenerMixin.onSendPacket (HEAD).
     * Отменяет VEHICLE_MOVE на dummy-тиках, оставляя PLAYER_ROTATION и CLIENT_TICK_END штатными.
     */
    public static boolean shouldCancelOutgoing(Packet<?> packet) {
        if (!ModConfig.striderPigFlyEnabled || !suppressNextVehicleMove) {
            return false;
        }
        return packet instanceof ServerboundMoveVehiclePacket;
    }

    public static boolean isPigOrStrider(Entity entity) {
        if (entity == null) return false;
        String path = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        return "pig".equals(path) || "strider".equals(path);
    }

    public static void tick(LocalPlayer player, boolean jumpDown) {
        controllingVehicle = false;
        suppressNextVehicleMove = false;

        if (!ModConfig.striderPigFlyEnabled
                || player == null
                || !player.isAlive()
                || player.level() == null
                || !player.isPassenger()
                || LavaSpoofState.isActive()) {
            if (activeVehicleId != -1) {
                reset();
            }
            return;
        }

        Entity vehicle = player.getVehicle();
        if (vehicle == null || !vehicle.isAlive() || !isPigOrStrider(vehicle)) {
            if (activeVehicleId != -1) {
                reset();
            }
            return;
        }

        String path = BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).getPath();
        boolean ridingStrider = "strider".equals(path);
        Item requiredStick = ridingStrider ? Items.WARPED_FUNGUS_ON_A_STICK : Items.CARROT_ON_A_STICK;
        boolean holdingStick = player.getMainHandItem().is(requiredStick)
                || player.getOffhandItem().is(requiredStick);

        // GrimAC VehicleC + ванильный сервер требуют удочку в руке
        if (!holdingStick || vehicle.getControllingPassenger() != player) {
            hadRequiredStick = false;
            anchorPos = null;
            dummyTicksSent = 0;
            trackedVelY = 0.0;
            airborneTicks = 0;
            return;
        }

        Vec3 livePos = vehicle.position();
        double liveVy = vehicle.getDeltaMovement().y;

        // 1. Короткий прогрев 3 тика при посадке или переключении на удочку (0 сбросов eject при посадке)
        if (vehicle.getId() != activeVehicleId || !hadRequiredStick) {
            activeVehicleId = vehicle.getId();
            hadRequiredStick = true;
            mountWarmupTicks = 3;
            anchorPos = livePos;
            dummyTicksSent = 0;
            airborneTicks = 0;
            trackedVelY = liveVy > 0.185 ? liveVy : 0.0;
            return;
        }

        if (mountWarmupTicks > 0) {
            mountWarmupTicks--;
            anchorPos = livePos;
            dummyTicksSent = 0;
            if (liveVy > 0.185) {
                trackedVelY = Math.max(trackedVelY, liveVy);
            }
            return;
        }

        if (setbackPauseTicks > 0) {
            setbackPauseTicks--;
            anchorPos = livePos;
            dummyTicksSent = 0;
            return;
        }
        if (!SetbackTracker.hasPassed(250L)) {
            anchorPos = livePos;
            dummyTicksSent = 0;
            return;
        }

        controllingVehicle = true;
        if (liveVy > 0.185) {
            trackedVelY = Math.max(trackedVelY, liveVy);
        }

        if (anchorPos == null || livePos.distanceToSqr(anchorPos) > 4.0) {
            anchorPos = livePos;
            dummyTicksSent = 0;
            airborneTicks = 0;
        }

        Level level = player.level();
        boolean climbActive = jumpDown && ModConfig.striderFlyClimb && trackedVelY > 0.185;
        int baseDummy = ModConfig.clamp(ModConfig.striderFlyDummyTicks, 1, 5);
        int requiredDummy = climbActive ? Math.max(baseDummy, 2) : baseDummy;

        AABB anchorBox = vehicle.getBoundingBox().move(
                anchorPos.x - vehicle.getX(),
                anchorPos.y - vehicle.getY(),
                anchorPos.z - vehicle.getZ()
        );
        double waterFloorY = findWaterSurfaceY(level, anchorBox);
        boolean hasWaterFloor = !Double.isNaN(waterFloorY);

        boolean isAirborne = level.noCollision(vehicle, anchorBox.move(0.0, -0.05, 0.0))
                && !hasWaterFloor
                && !vehicle.isInWater()
                && !vehicle.isInLava();
        if (isAirborne) {
            airborneTicks++;
        } else {
            airborneTicks = 0;
        }

        // Фаза 1: Dummy-тики — шлём штатный PLAYER_ROTATION, отменяем VEHICLE_MOVE, держим моба в anchorPos
        if (dummyTicksSent < requiredDummy) {
            vehicle.setPos(anchorPos.x, anchorPos.y, anchorPos.z);
            vehicle.setDeltaMovement(Vec3.ZERO);
            vehicle.resetFallDistance();
            suppressNextVehicleMove = true;
            dummyTicksSent++;
            return;
        }

        // Фаза 2: Move-тик — чистый ребейз в пределах ±0.43 (actualMovement = (0,0,0), 0 флагов GrimAC)
        double maxSafeRebase = Math.max(0.10, vehicle.getBbWidth() * 0.5 - 0.02);
        double desiredStep = ModConfig.clamp(ModConfig.striderFlyStepHundredths, 15, 43) / 100.0;
        double horizStep = Math.min(desiredStep, maxSafeRebase);

        Vec3 moveDir = MovementFeatures.getHorizontalMoveDir(player);
        double dx = 0.0;
        double dz = 0.0;
        if (moveDir != null) {
            dx = clampAxis(moveDir.x * horizStep, maxSafeRebase);
            dz = clampAxis(moveDir.z * horizStep, maxSafeRebase);
        }

        double dy = 0.0;
        boolean pitchDescend = ModConfig.striderFlyPitchDescend
                && moveDir != null
                && !jumpDown
                && player.getXRot() > 35.0F;

        if (pitchDescend) {
            // 2. Безопасный спуск -0.06 за цикл (строго внутри нижней границы Grim -0.0728, 0 откатов)
            dy = -0.06;
            trackedVelY = 0.0;
            airborneTicks = 0;
        } else if (jumpDown && ModConfig.striderFlyClimb) {
            if (!ModConfig.moveFixEnabled) {
                dy = 0.32;
            } else if (trackedVelY > 0.185) {
                // Рекуррентная формула GrimAC 2.3.75 (PredictionEngine.java:568)
                double v0 = trackedVelY * 0.98;
                double maxAllowedDy = v0 + (v0 - 0.08) * 0.91;
                dy = Math.min(0.50, Math.max(0.0, maxAllowedDy - 0.008));
                trackedVelY = Math.max(0.0, (dy - 0.08) * 0.98);
            } else if (vehicle.isInWater() || vehicle.isInLava()) {
                dy = 0.05;
            } else {
                dy = 0.0;
            }
        } else {
            trackedVelY = 0.0;
        }

        // Анти-кик от ванильного allow-flight: false (aboveGroundVehicleTickCount >= 80)
        if (ModConfig.striderFlyAntiKick && isAirborne && airborneTicks >= 35 && dy >= -0.03125 && dy <= 0.0) {
            dy = -0.04;
            airborneTicks = 0;
        }

        // 3. Запрет опускать anchorPos.y ниже поверхности воды (без принудительных телепортов вверх)
        if (hasWaterFloor && dy < 0.0) {
            if (anchorPos.y <= waterFloorY) {
                dy = 0.0;
            } else if (anchorPos.y + dy < waterFloorY) {
                dy = waterFloorY - anchorPos.y;
            }
        }

        // Проверка коллизий с плавным скольжением вдоль стен
        if (dy != 0.0 && !level.noCollision(vehicle, anchorBox.move(0.0, dy, 0.0))) {
            if (dy > 0.0) {
                trackedVelY = 0.0;
            }
            dy = 0.0;
        }
        if ((dx != 0.0 || dz != 0.0) && !level.noCollision(vehicle, anchorBox.move(dx, dy, dz))) {
            boolean xOk = dx != 0.0 && level.noCollision(vehicle, anchorBox.move(dx, dy, 0.0));
            boolean zOk = dz != 0.0 && level.noCollision(vehicle, anchorBox.move(0.0, dy, dz));
            if (xOk && !zOk) {
                dz = 0.0;
            } else if (zOk && !xOk) {
                dx = 0.0;
            } else {
                dx = 0.0;
                dz = 0.0;
            }
        }

        Vec3 nextPos = anchorPos.add(dx, dy, dz);
        anchorPos = nextPos;
        vehicle.setPos(nextPos.x, nextPos.y, nextPos.z);
        vehicle.setDeltaMovement(Vec3.ZERO);
        vehicle.resetFallDistance();
        suppressNextVehicleMove = false;
        dummyTicksSent = 0;
    }

    /**
     * Возвращает реальную поверхность воды (y + ownHeight + 0.04) под мобом,
     * чтобы анти-кик и спуск взглядом не утапливали свинью/страйдера.
     */
    private static double findWaterSurfaceY(Level level, AABB box) {
        int minX = (int) Math.floor(box.minX);
        int maxX = (int) Math.floor(box.maxX);
        int minY = (int) Math.floor(box.minY - 0.25);
        int maxY = (int) Math.floor(box.maxY + 0.25);
        int minZ = (int) Math.floor(box.minZ);
        int maxZ = (int) Math.floor(box.maxZ);

        double highest = Double.NaN;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = maxY; y >= minY; y--) {
                    mp.set(x, y, z);
                    FluidState fs = level.getFluidState(mp);
                    if (fs.is(FluidTags.WATER)) {
                        double ownH = fs.getOwnHeight();
                        if (ownH <= 0.01) {
                            continue;
                        }
                        double surface = y + ownH + 0.04;
                        if (Double.isNaN(highest) || surface > highest) {
                            highest = surface;
                        }
                        break;
                    }
                }
            }
        }
        return highest;
    }

    private static double clampAxis(double val, double limit) {
        if (val > limit) return limit;
        if (val < -limit) return -limit;
        return val;
    }
}
