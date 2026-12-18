package org.lavaelytraunfix;

import net.fabricmc.loader.api.FabricLoader;
import org.lavaelytraunfix.core.BindManager;
import org.lavaelytraunfix.core.InventoryActionManager;
import org.lavaelytraunfix.core.PacketRateLimiter;
import org.lavaelytraunfix.core.PostRotationExecutor;
import org.lavaelytraunfix.core.RotationManager;
import org.lavaelytraunfix.core.SetbackTracker;
import org.lavaelytraunfix.core.SlotManager;
import org.lavaelytraunfix.core.SprintController;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

public final class ModConfig {
    private static final Path CONFIG_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("vvvarioustweaks-prep.properties");

    public static final int MIN_FIREWORK_BPS = 5;
    public static final int MAX_FIREWORK_BPS = 100;
    public static final int SAFE_MAX_FIREWORK_BPS = 33;

    public static final String[] MCE_MODE_NAMES = {
            "Авто (Рак./Перл)",
            "Фейерверк",
            "Эндер-жемчуг",
            "Пузырёк опыта",
            "Взрыв. зелье",
            "Заряд ветра",
            "Снежок / Яйцо",
            "Тотем в левую",
            "Фаза жемчугом"
    };

    public static String activeProfileName = "";

    public static boolean antiMovedWronglyEnabled = false;
    public static boolean moveFixEnabled = true;
    public static int moveFixMode = 0; // 0=Silent (WASD), 1=Strict (По серверу)
    public static boolean rotHumanizeEnabled = false;
    public static int rotSmoothSpeed = 42;
    public static boolean rotVisualSync = true;
    public static boolean rotLeadAim = true;
    public static boolean rotDeadzone = true;
    public static boolean packetLimiterEnabled = false;
    public static int packetLimiterMaxPerSec = 280;
    public static boolean noServerSlotEnabled = false;

    // === Список друзей ===
    private static final Set<String> FRIENDS = new LinkedHashSet<>();
    public static boolean friendProtectEnabled = false;

    // === Элитры ===
    public static boolean lavaSpoofEnabled = false;
    public static boolean surfaceTakeoffEnabled = false;
    public static int holdTicks = 3;
    public static boolean autoDeployEnabled = false;
    public static boolean airBrakeEnabled = false;
    public static boolean elytraControlEnabled = false;
    public static int elytraControlSpeedBps = 25;
    public static boolean elytraBounceEnabled = false;
    public static boolean autoBoostEnabled = false;
    public static boolean elytraPitchEnabled = false;
    public static boolean noKineticDamageEnabled = false;
    public static boolean autoElytraSwapEnabled = false;
    public static boolean elytraReplaceEnabled = false;
    public static int elytraReplaceDurability = 15;
    public static boolean uncapFireworkSpeed = false;
    public static boolean fireworkHyperEnabled = false;
    public static int fireworkHyperMaxBps = 46;
    public static boolean fireworkHyperBrake = true;
    public static boolean fireworkHyperStrafe = true;
    public static boolean fireworkHyperLevelLock = true;
    public static boolean fireworkHyperWallSafe = true;
    public static boolean fireworkHyperPortal = true;
    public static boolean fireworkHyperAutoRocket = true;
    public static boolean fireworkHyperAutoDiag = false;
    public static boolean fireworkHyperAutoPortal = true;
    public static int fireworkHyperPortalTick = 16;
    public static int maxFireworkSpeedBps = 50;
    public static boolean rocketExtenderEnabled = false;
    public static int rocketExtenderTimeoutSec = 15;
    public static boolean rocketExtenderHold = false;
    public static boolean elytraRecastEnabled = false;

    // === Движение ===
    public static boolean alwaysSprintEnabled = false;
    public static boolean noJumpDelayEnabled = false;
    public static boolean safeWalkEnabled = false;
    public static boolean safeWalkLegitShift = false;
    public static boolean stepEnabled = false;
    public static int stepHeightTenths = 10;
    public static boolean fastClimbEnabled = false;
    public static boolean airStrafeEnabled = false;
    public static boolean fastSneakEnabled = false;
    public static boolean spiderEnabled = false;
    public static boolean reverseStepEnabled = false;
    public static boolean highJumpEnabled = false;
    public static int highJumpPercent = 140;
    public static boolean guiMoveEnabled = false;
    public static boolean airFreezeEnabled = false;
    public static boolean grimScaffoldEnabled = false;
    public static boolean grimAirPlaceEnabled = false;
    public static boolean snapTapEnabled = false;

    // === Вода и лава ===
    public static boolean autoFastSwimEnabled = false;
    public static boolean fastSinkEnabled = false;
    public static boolean fluidSpeedEnabled = false;
    public static int fluidSpeedPercent = 180;
    public static boolean jesusEnabled = false;
    public static boolean noFluidPushEnabled = false;
    public static boolean waterDipRiptideEnabled = false;

    // === Защита и Выживание ===
    public static boolean noHungerEnabled = false;
    public static boolean noCollisionEnabled = false;
    public static boolean noFallEnabled = false;
    public static int noFallMode = 1; // 0=Пакетный, 1=Grim 2.3.71
    public static boolean antiVelocityEnabled = false;
    public static int velocityPercent = 0;
    public static int velocityMode = 1; // 0=Обычный (%), 1=Grim 2.3.71, 2=GRIM_SKIP, 3=Mio Grim, 4=JumpReset
    public static int velocityJumpChance = 100;
    public static boolean noSlowEnabled = false;
    public static int noSlowMode = 1; // 0=Обычный, 1=Grim 2.3.71, 2=DutyCycle, 3=Mio Grim, 4=2b2t Swap
    public static boolean noSlowBlocksEnabled = true;
    public static boolean noSlipEnabled = false;
    public static boolean autoTotemEnabled = false;
    public static int autoTotemHealth = 12;
    public static boolean autoTotemStrict = true;
    public static boolean autoTotemLethal = true;
    public static boolean autoTotemMaceDive = true;
    public static boolean autoTotemMainhand = false;
    public static int autoTotemOffhandMode = 0; // 0=Тотем, 1=Гэппл(ПКМ), 2=Гэппл, 3=Кристалл
    public static boolean autoTotemCrapple = true;

    public static boolean autoArmorEnabled = false;
    public static int autoArmorPriorityMode = 0; // 0=Защита, 1=Взрывоуст.
    public static boolean autoArmorBlastLeggings = true;
    public static boolean autoArmorElytraPriority = true;
    public static boolean autoArmorNoBinding = true;
    public static boolean autoArmorSaveArmor = true;
    public static int autoArmorMinDurability = 10;
    public static int autoArmorDelayTicks = 2;

    public static boolean totemPopTrackerEnabled = false;
    public static boolean totemPopChatNotify = true;

    public static boolean autoLogEnabled = false;
    public static int autoLogHealth = 8;
    public static boolean autoLogNoTotems = false;
    public static boolean autoLogOnEnemy = false;
    public static int autoLogEnemyRange = 24;
    public static boolean autoLogLowArmor = false;
    public static boolean noRotateEnabled = false;
    public static boolean autoEatEnabled = false;
    public static int autoEatHunger = 14;
    public static int autoEatHealth = 12;

    // === Бой ===
    public static boolean packetCriticalsEnabled = false;
    public static boolean superKnockbackEnabled = false;
    public static boolean superKbLegit = true;
    public static boolean maceSmashEnabled = false;
    public static int maceSmashHeight = 16;
    public static boolean maceElytraSwap = true;
    public static boolean tpHitEnabled = false;
    public static int tpHitRange = 12;
    public static boolean bowPearlBombEnabled = false;
    public static int bowPearlBombPower = 5;
    public static boolean shieldBreakerEnabled = false;
    public static boolean breachSwapEnabled = false;
    public static boolean autoLootingEnabled = false;
    public static boolean blinkEnabled = false;

    // === KillAura (4.0 Synergy) ===
    public static boolean auraEnabled = false;
    public static int auraRangeTenths = 30;
    public static int auraDelayPercent = 92;
    public static int auraTargetMode = 0;
    public static int auraSortMode = 0;
    public static int auraRotateMode = 0;
    public static int auraSwapMode = 1;
    public static int auraSprintMode = 0;
    public static boolean auraStanceAbuse = false;
    public static boolean auraMultitask = true;
    public static boolean auraSwing = true;
    public static boolean auraThroughWalls = false;
    public static int auraWallRangeTenths = 0;
    public static int auraMaxTargets = 1;
    public static int auraFov = 360;
    public static boolean auraIgnorePassive = true;
    public static boolean auraIgnoreTamed = true;
    public static boolean auraIgnoreNamed = true;
    public static boolean auraIgnoreBabies = false;
    public static boolean auraIgnoreInvisible = false;
    public static int auraShieldMode = 0; // 0=Обычный, 1=Игнор, 2=Ломать топором
    public static boolean auraAutoUnblock = true;
    public static boolean auraPauseElytra = true;
    public static boolean auraPauseGui = true;
    public static boolean auraTpsSync = true;
    public static boolean auraSmartCrits = false;

    // === CrystalAura (Hybrid Nami + Shoreline + BepHax) ===
    public static boolean crystalAuraEnabled = false;
    public static boolean crystalDoPlace = true;
    public static boolean crystalDoBreak = true;
    public static int crystalPlaceRangeTenths = 44;
    public static int crystalBreakRangeTenths = 30;
    public static int crystalMinDmg = 5;
    public static int crystalMaxSelfDmg = 10;
    public static boolean crystalNoSelfPop = true;
    public static boolean crystalFacePlace = true;
    public static int crystalFacePlaceHp = 8;
    public static int crystalPlaceDelay = 0;
    public static int crystalBreakDelay = 0;
    public static int crystalInhibitTicks = 4;
    public static boolean crystalRotate = true;
    public static boolean crystalStrictDirection = true;
    public static boolean crystalAutoSwap = true;
    public static boolean crystalAntiWeak = true;
    public static boolean crystalMultitask = false;
    public static boolean crystalSwing = true;
    public static boolean crystalInstantBreak = true;
    public static int crystalExtrapolateTicks = 2;
    public static boolean crystalBasePlace = false;
    public static boolean crystalMineIgnore = true;
    public static int crystalMinRatioTenths = 10;
    public static boolean crystalNoFriendPop = true;
    public static int crystalArmorBreakPct = 15;
    public static boolean crystalSequential = true;

    // === Surround / FeetTrap ===
    public static boolean surroundEnabled = false;
    public static boolean surroundAutoCenter = true;
    public static boolean surroundAutoDisableJump = true;
    public static boolean surroundRotate = true;
    public static boolean surroundExtend = true;
    public static boolean surroundBreakCrystals = true;
    public static boolean surroundSequential = true;
    public static boolean surroundDoubleHeight = false;

    // === Blocker (Open-Zio) ===
    public static boolean blockerEnabled = false;
    public static boolean blockerSurround = true;
    public static boolean blockerFace = true;
    public static boolean blockerAntiCev = true;
    public static int blockerMinStage = 4;

    // === Легит-бой (TriggerBot, KeepSprint, NoMissCooldown) ===
    public static boolean triggerBotEnabled = false;
    public static int triggerBotDelayPercent = 94;
    public static int triggerBotTargetMode = 0; // 0=Игроки+Мобы, 1=Игроки, 2=Мобы, 3=Все
    public static boolean triggerBotCritsOnly = false;
    public static boolean triggerBotOnlyWeapon = true;
    public static boolean triggerBotMultitask = false;

    public static boolean keepSprintEnabled = false;
    public static int keepSprintMotionPercent = 100;
    public static int keepSprintHurtPercent = 100;

    public static boolean noMissCooldownEnabled = false;
    public static boolean noMissRemoveDelay = true;
    public static boolean noMissCancelAirSwing = false;

    // === 4.5.0: 26.3-механики и Тактический PvP ===
    public static boolean spearKillEnabled = false;
    public static int spearMaxRange = 45;
    public static int spearMaxSpeedTenths = 70;
    public static boolean spearBoostMode = false;

    public static boolean windHopEnabled = false;
    public static boolean windHopHorizontal = true;
    public static int windHopPitch = 72;

    public static boolean anchorAuraEnabled = false;
    public static int anchorRangeTenths = 44;
    public static int anchorMinDmg = 6;
    public static int anchorMaxSelfDmg = 10;
    public static int anchorDelayTicks = 1;
    public static boolean anchorRotate = true;
    public static boolean anchorNoFriendPop = true;
    public static boolean anchorStrictDirection = true;

    public static boolean holeSnapEnabled = false;
    public static int holeSnapRange = 5;
    public static boolean holeSnapAutoDisable = true;

    public static boolean autoTrapEnabled = false;
    public static boolean selfTrapEnabled = false;
    public static boolean holeFillerEnabled = false;
    public static boolean antiPhaseEnabled = false;
    public static boolean antiPearlEnabled = false;

    public static boolean autoBowReleaseEnabled = false;
    public static int autoBowChargeTicks = 6;
    public static boolean autoBowCrossbow = true;

    // === Backtrack (LiquidBounce) ===
    public static boolean backtrackEnabled = false;
    public static int backtrackDelayMs = 120;
    public static int backtrackRangeTenths = 35;
    public static boolean backtrackAttackOnly = true;

    // === Транспорт и Прочее ===
    public static boolean entitySpeedEnabled = false;
    public static int entitySpeedPercent = 200;
    public static boolean entityStepEnabled = false;
    public static boolean maxHorseJumpEnabled = false;
    public static boolean boatFlyEnabled = false;
    public static boolean striderPigFlyEnabled = false;
    public static int striderFlyStepHundredths = 42;
    public static int striderFlyDummyTicks = 2;
    public static boolean striderFlyClimb = true;
    public static boolean striderFlyPitchDescend = true;
    public static boolean striderFlyAntiKick = true;
    public static boolean middleClickExtraEnabled = false;
    public static int middleClickMode = 0;
    public static boolean portalGuiEnabled = false;
    public static boolean globalEventsEnabled = false;
    public static boolean visualRangeNotifierEnabled = false;
    public static boolean xCarryEnabled = false;
    public static boolean speedMineEnabled = false;
    public static int speedMineMode = 0; // 0=Пакетный (Mio), 1=Долом (Классика)
    public static int speedMinePercent = 95;
    public static int speedMineRangeTenths = 48;
    public static boolean speedMineGrim = true;
    public static boolean speedMineDoubleBreak = true;
    public static boolean speedMineInstantRebreak = true;
    public static boolean speedMineAutoSwap = true;
    public static boolean speedMineRotate = true;
    public static boolean speedMineTpsSync = true;
    public static boolean speedMineMultitask = false;

    public static boolean autoMineEnabled = false;
    public static int autoMineRangeTenths = 46;
    public static boolean autoMineAntiCrawl = true;
    public static boolean autoMineAvoidSelf = true;
    public static boolean autoMineAntiRegear = true;
    public static boolean fastPlaceEnabled = false;
    public static boolean noBreakDelayEnabled = false;
    public static boolean ghostBlockFixerEnabled = false;
    public static int ghostFixDelayMs = 50;
    public static boolean replenishEnabled = false;
    public static int replenishPercent = 25;
    public static int replenishDelayTicks = 2;
    public static boolean replenishAllowResistant = false;

    public static boolean autoXpEnabled = false;
    public static int autoXpBottlesPerTick = 1;
    public static int autoXpDelayTicks = 1;
    public static boolean autoXpDurabilityCheck = true;
    public static boolean autoXpRotate = true;
    public static boolean autoXpMultitask = false;
    public static boolean autoXpSwing = false;

    public static boolean autoToolEnabled = false;
    public static boolean autoToolSwitchBack = true;
    public static boolean toolSaverEnabled = false;
    public static int toolSaverPercent = 8;

    public static boolean invResyncEnabled = false;
    public static int invResyncDelayTicks = 120;

    // === 4.6.0: Утилиты и Защита ===
    public static boolean clutchEnabled = false;
    public static boolean chorusControlEnabled = false;
    public static boolean avoidEnabled = false;
    public static boolean avoidVoid = true;
    public static boolean antiLevitationEnabled = false;
    public static boolean noPacketKickEnabled = false;
    public static boolean lockSlotsEnabled = false;
    public static int lockedSlotsMask = 0;

    static {
        load();
    }

    private ModConfig() {}

    public static boolean isFriend(String name) {
        if (name == null || name.isEmpty() || FRIENDS.isEmpty()) return false;
        return FRIENDS.contains(name.toLowerCase(Locale.ROOT));
    }

    public static boolean addFriend(String name) {
        if (name == null || name.isBlank()) return false;
        return FRIENDS.add(name.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean removeFriend(String name) {
        if (name == null || name.isBlank()) return false;
        return FRIENDS.remove(name.trim().toLowerCase(Locale.ROOT));
    }

    public static void clearFriends() {
        FRIENDS.clear();
    }

    public static List<String> getFriends() {
        return Collections.unmodifiableList(new ArrayList<>(FRIENDS));
    }

    public static void cycleHoldTicks() {
        holdTicks = switch (holdTicks) {
            case 2 -> 3;
            case 3 -> 4;
            case 4 -> 5;
            default -> 2;
        };
    }

    public static void cycleMiddleClickMode() {
        middleClickMode = (middleClickMode + 1) % MCE_MODE_NAMES.length;
    }

    public static String getMiddleClickModeName() {
        return MCE_MODE_NAMES[clamp(middleClickMode, 0, MCE_MODE_NAMES.length - 1)];
    }

    public static void enforceAntiMovedWrongly() {
        lavaSpoofEnabled = false;
        surfaceTakeoffEnabled = false;
        airBrakeEnabled = false;
        elytraControlEnabled = false;

        stepEnabled = false;
        fastClimbEnabled = false;
        airStrafeEnabled = false;
        fastSneakEnabled = false;
        spiderEnabled = false;
        reverseStepEnabled = false;
        highJumpEnabled = false;
        airFreezeEnabled = false;

        fastSinkEnabled = false;
        fluidSpeedEnabled = false;
        jesusEnabled = false;
        noFluidPushEnabled = false;
        waterDipRiptideEnabled = false;

        if (noSlowMode == 0) {
            noSlowEnabled = false;
        }
        if (noFallMode == 0) {
            noFallEnabled = false;
        }

        noHungerEnabled = false;
        noCollisionEnabled = false;
        noSlipEnabled = false;
        packetCriticalsEnabled = false;
        holeSnapEnabled = false;

        maceSmashEnabled = false;
        tpHitEnabled = false;
        bowPearlBombEnabled = false;
        blinkEnabled = false;
        spearKillEnabled = false;
        rocketExtenderEnabled = false;

        entitySpeedEnabled = false;
        entityStepEnabled = false;
        boatFlyEnabled = false;

        if (maxFireworkSpeedBps <= 0 || maxFireworkSpeedBps > SAFE_MAX_FIREWORK_BPS) {
            maxFireworkSpeedBps = SAFE_MAX_FIREWORK_BPS;
        }
    }

    public static void disableAll() {
        lavaSpoofEnabled = false;
        surfaceTakeoffEnabled = false;
        autoDeployEnabled = false;
        airBrakeEnabled = false;
        elytraControlEnabled = false;
        elytraBounceEnabled = false;
        autoBoostEnabled = false;
        elytraPitchEnabled = false;
        noKineticDamageEnabled = false;
        autoElytraSwapEnabled = false;
        elytraReplaceEnabled = false;
        uncapFireworkSpeed = false;
        fireworkHyperEnabled = false;
        rocketExtenderEnabled = false;
        elytraRecastEnabled = false;

        alwaysSprintEnabled = false;
        noJumpDelayEnabled = false;
        safeWalkEnabled = false;
        stepEnabled = false;
        fastClimbEnabled = false;
        airStrafeEnabled = false;
        fastSneakEnabled = false;
        spiderEnabled = false;
        reverseStepEnabled = false;
        highJumpEnabled = false;
        guiMoveEnabled = false;
        airFreezeEnabled = false;
        grimScaffoldEnabled = false;
        grimAirPlaceEnabled = false;
        snapTapEnabled = false;

        autoFastSwimEnabled = false;
        fastSinkEnabled = false;
        fluidSpeedEnabled = false;
        jesusEnabled = false;
        noFluidPushEnabled = false;
        waterDipRiptideEnabled = false;

        noHungerEnabled = false;
        noCollisionEnabled = false;
        noFallEnabled = false;
        antiVelocityEnabled = false;
        noSlowEnabled = false;
        noSlipEnabled = false;
        autoTotemEnabled = false;
        autoArmorEnabled = false;
        totemPopTrackerEnabled = false;
        autoLogEnabled = false;
        noRotateEnabled = false;
        autoEatEnabled = false;
        friendProtectEnabled = false;

        packetCriticalsEnabled = false;
        superKnockbackEnabled = false;
        maceSmashEnabled = false;
        tpHitEnabled = false;
        bowPearlBombEnabled = false;
        shieldBreakerEnabled = false;
        breachSwapEnabled = false;
        autoLootingEnabled = false;
        blinkEnabled = false;
        auraEnabled = false;
        crystalAuraEnabled = false;
        surroundEnabled = false;
        blockerEnabled = false;
        triggerBotEnabled = false;
        keepSprintEnabled = false;
        noMissCooldownEnabled = false;
        spearKillEnabled = false;
        windHopEnabled = false;
        anchorAuraEnabled = false;
        holeSnapEnabled = false;
        autoTrapEnabled = false;
        selfTrapEnabled = false;
        holeFillerEnabled = false;
        antiPhaseEnabled = false;
        antiPearlEnabled = false;
        autoBowReleaseEnabled = false;
        backtrackEnabled = false;

        entitySpeedEnabled = false;
        entityStepEnabled = false;
        maxHorseJumpEnabled = false;
        boatFlyEnabled = false;
        striderPigFlyEnabled = false;
        middleClickExtraEnabled = false;
        portalGuiEnabled = false;
        globalEventsEnabled = false;
        visualRangeNotifierEnabled = false;
        xCarryEnabled = false;
        packetLimiterEnabled = false;
        noServerSlotEnabled = false;
        speedMineEnabled = false;
        autoMineEnabled = false;
        fastPlaceEnabled = false;
        noBreakDelayEnabled = false;
        ghostBlockFixerEnabled = false;
        replenishEnabled = false;
        autoXpEnabled = false;
        autoToolEnabled = false;
        toolSaverEnabled = false;
        invResyncEnabled = false;
        clutchEnabled = false;
        chorusControlEnabled = false;
        avoidEnabled = false;
        antiLevitationEnabled = false;
        noPacketKickEnabled = false;
        lockSlotsEnabled = false;

        KillAura.reset();
        CrystalAura.reset();
        Surround.reset();
        Blocker.reset();
        SpeedMine.reset();
        AutoMine.reset();
        TriggerBot.reset();
        KeepSprint.reset();
        SpearKill.reset();
        AutoWindCharge.reset();
        RocketExtender.endExtension();
        FireworkHyperSpeed.reset();
        AnchorAura.reset();
        HoleSnap.reset();
        TacticalTrap.reset();
        AutoBowRelease.reset();
        UtilityModules.reset();
        PacketRateLimiter.reset();
        AutoEat.reset();
        AutoArmor.reset();
        Replenish.reset();
        AutoXP.reset();
        ToolHelper.reset();
        ElytraRecast.reset();
        ElytraReplace.reset();
        StriderPigFly.reset();
        InventoryActionManager.reset();
        GhostBlockFixer.reset();
        GrimModules.reset();
        RotationManager.reset();
        SprintController.reset();
        SlotManager.reset();
        Backtrack.reset(true);
        SnapTap.reset();
        PostRotationExecutor.reset();
        SetbackTracker.reset();
    }

    public static int countActiveFeatures() {
        int c = 0;
        if (lavaSpoofEnabled) c++;
        if (surfaceTakeoffEnabled) c++;
        if (autoDeployEnabled) c++;
        if (airBrakeEnabled) c++;
        if (elytraControlEnabled) c++;
        if (elytraBounceEnabled) c++;
        if (autoBoostEnabled) c++;
        if (elytraPitchEnabled) c++;
        if (noKineticDamageEnabled) c++;
        if (autoElytraSwapEnabled) c++;
        if (elytraReplaceEnabled) c++;
        if (uncapFireworkSpeed) c++;
        if (fireworkHyperEnabled) c++;
        if (rocketExtenderEnabled) c++;
        if (elytraRecastEnabled) c++;
        if (alwaysSprintEnabled) c++;
        if (noJumpDelayEnabled) c++;
        if (safeWalkEnabled) c++;
        if (stepEnabled) c++;
        if (fastClimbEnabled) c++;
        if (airStrafeEnabled) c++;
        if (fastSneakEnabled) c++;
        if (spiderEnabled) c++;
        if (reverseStepEnabled) c++;
        if (highJumpEnabled) c++;
        if (guiMoveEnabled) c++;
        if (airFreezeEnabled) c++;
        if (grimScaffoldEnabled) c++;
        if (grimAirPlaceEnabled) c++;
        if (snapTapEnabled) c++;
        if (autoFastSwimEnabled) c++;
        if (fastSinkEnabled) c++;
        if (fluidSpeedEnabled) c++;
        if (jesusEnabled) c++;
        if (noFluidPushEnabled) c++;
        if (waterDipRiptideEnabled) c++;
        if (noHungerEnabled) c++;
        if (noCollisionEnabled) c++;
        if (noFallEnabled) c++;
        if (antiVelocityEnabled) c++;
        if (noSlowEnabled) c++;
        if (noSlipEnabled) c++;
        if (autoTotemEnabled) c++;
        if (autoArmorEnabled) c++;
        if (totemPopTrackerEnabled) c++;
        if (autoLogEnabled) c++;
        if (noRotateEnabled) c++;
        if (autoEatEnabled) c++;
        if (friendProtectEnabled) c++;
        if (packetCriticalsEnabled) c++;
        if (superKnockbackEnabled) c++;
        if (maceSmashEnabled) c++;
        if (tpHitEnabled) c++;
        if (bowPearlBombEnabled) c++;
        if (shieldBreakerEnabled) c++;
        if (breachSwapEnabled) c++;
        if (autoLootingEnabled) c++;
        if (blinkEnabled) c++;
        if (auraEnabled) c++;
        if (crystalAuraEnabled) c++;
        if (surroundEnabled) c++;
        if (blockerEnabled) c++;
        if (triggerBotEnabled) c++;
        if (keepSprintEnabled) c++;
        if (noMissCooldownEnabled) c++;
        if (spearKillEnabled) c++;
        if (windHopEnabled) c++;
        if (anchorAuraEnabled) c++;
        if (holeSnapEnabled) c++;
        if (autoTrapEnabled) c++;
        if (selfTrapEnabled) c++;
        if (holeFillerEnabled) c++;
        if (antiPhaseEnabled) c++;
        if (antiPearlEnabled) c++;
        if (autoBowReleaseEnabled) c++;
        if (backtrackEnabled) c++;
        if (entitySpeedEnabled) c++;
        if (entityStepEnabled) c++;
        if (maxHorseJumpEnabled) c++;
        if (boatFlyEnabled) c++;
        if (striderPigFlyEnabled) c++;
        if (middleClickExtraEnabled) c++;
        if (portalGuiEnabled) c++;
        if (globalEventsEnabled) c++;
        if (visualRangeNotifierEnabled) c++;
        if (xCarryEnabled) c++;
        if (packetLimiterEnabled) c++;
        if (noServerSlotEnabled) c++;
        if (speedMineEnabled) c++;
        if (autoMineEnabled) c++;
        if (fastPlaceEnabled) c++;
        if (noBreakDelayEnabled) c++;
        if (ghostBlockFixerEnabled) c++;
        if (replenishEnabled) c++;
        if (autoXpEnabled) c++;
        if (autoToolEnabled) c++;
        if (toolSaverEnabled) c++;
        if (invResyncEnabled) c++;
        if (clutchEnabled) c++;
        if (chorusControlEnabled) c++;
        if (avoidEnabled) c++;
        if (antiLevitationEnabled) c++;
        if (noPacketKickEnabled) c++;
        if (lockSlotsEnabled) c++;
        return c;
    }

    public static void readFeatureSettings(Properties p) {
        antiMovedWronglyEnabled = getBool(p, "antiMovedWronglyEnabled", false);
        moveFixEnabled = getBool(p, "moveFixEnabled", true);
        moveFixMode = clamp(getInt(p, "moveFixMode", 0), 0, 1);
        rotHumanizeEnabled = getBool(p, "rotHumanizeEnabled", false);
        rotSmoothSpeed = clamp(getInt(p, "rotSmoothSpeed", 42), 15, 90);
        rotVisualSync = getBool(p, "rotVisualSync", true);
        rotLeadAim = getBool(p, "rotLeadAim", true);
        rotDeadzone = getBool(p, "rotDeadzone", true);
        packetLimiterEnabled = getBool(p, "packetLimiterEnabled", false);
        packetLimiterMaxPerSec = clamp(getInt(p, "packetLimiterMaxPerSec", 280), 120, 450);
        noServerSlotEnabled = getBool(p, "noServerSlotEnabled", false);
        friendProtectEnabled = getBool(p, "friendProtectEnabled", false);

        lavaSpoofEnabled = getBool(p, "lavaSpoofEnabled", false);
        surfaceTakeoffEnabled = getBool(p, "surfaceTakeoffEnabled", false);
        holdTicks = clamp(getInt(p, "holdTicks", 3), 2, 5);
        autoDeployEnabled = getBool(p, "autoDeployEnabled", false);
        airBrakeEnabled = getBool(p, "airBrakeEnabled", false);
        elytraControlEnabled = getBool(p, "elytraControlEnabled", false);
        elytraControlSpeedBps = clamp(getInt(p, "elytraControlSpeedBps", 25), 10, 60);
        elytraBounceEnabled = getBool(p, "elytraBounceEnabled", false);
        autoBoostEnabled = getBool(p, "autoBoostEnabled", false);
        elytraPitchEnabled = getBool(p, "elytraPitchEnabled", false);
        noKineticDamageEnabled = getBool(p, "noKineticDamageEnabled", false);
        autoElytraSwapEnabled = getBool(p, "autoElytraSwapEnabled", false);
        elytraReplaceEnabled = getBool(p, "elytraReplaceEnabled", false);
        elytraReplaceDurability = clamp(getInt(p, "elytraReplaceDurability", 15), 2, 100);
        uncapFireworkSpeed = getBool(p, "uncapFireworkSpeed", false);
        fireworkHyperEnabled = getBool(p, "fireworkHyperEnabled", false);
        fireworkHyperMaxBps = clamp(getInt(p, "fireworkHyperMaxBps", 46), 30, 58);
        fireworkHyperBrake = getBool(p, "fireworkHyperBrake", true);
        fireworkHyperStrafe = getBool(p, "fireworkHyperStrafe", true);
        fireworkHyperLevelLock = getBool(p, "fireworkHyperLevelLock", true);
        fireworkHyperWallSafe = getBool(p, "fireworkHyperWallSafe", true);
        fireworkHyperPortal = getBool(p, "fireworkHyperPortal", true);
        fireworkHyperAutoRocket = getBool(p, "fireworkHyperAutoRocket", true);
        fireworkHyperAutoDiag = getBool(p, "fireworkHyperAutoDiag", false);
        fireworkHyperAutoPortal = getBool(p, "fireworkHyperAutoPortal", true);
        fireworkHyperPortalTick = clamp(getInt(p, "fireworkHyperPortalTick", 16), 5, 75);
        int fw = getInt(p, "maxFireworkSpeedBps", 50);
        maxFireworkSpeedBps = fw <= 0 ? 0 : clamp(fw, MIN_FIREWORK_BPS, MAX_FIREWORK_BPS);
        rocketExtenderEnabled = getBool(p, "rocketExtenderEnabled", false);
        rocketExtenderTimeoutSec = clamp(getInt(p, "rocketExtenderTimeoutSec", 15), 3, 55);
        rocketExtenderHold = getBool(p, "rocketExtenderHold", false);
        elytraRecastEnabled = getBool(p, "elytraRecastEnabled", false);

        alwaysSprintEnabled = getBool(p, "alwaysSprintEnabled", false);
        noJumpDelayEnabled = getBool(p, "noJumpDelayEnabled", false);
        safeWalkEnabled = getBool(p, "safeWalkEnabled", false);
        safeWalkLegitShift = getBool(p, "safeWalkLegitShift", false);
        stepEnabled = getBool(p, "stepEnabled", false);
        stepHeightTenths = clamp(getInt(p, "stepHeightTenths", 10), 10, 20);
        fastClimbEnabled = getBool(p, "fastClimbEnabled", false);
        airStrafeEnabled = getBool(p, "airStrafeEnabled", false);
        fastSneakEnabled = getBool(p, "fastSneakEnabled", false);
        spiderEnabled = getBool(p, "spiderEnabled", false);
        reverseStepEnabled = getBool(p, "reverseStepEnabled", false);
        highJumpEnabled = getBool(p, "highJumpEnabled", false);
        highJumpPercent = clamp(getInt(p, "highJumpPercent", 140), 100, 250);
        guiMoveEnabled = getBool(p, "guiMoveEnabled", false);
        airFreezeEnabled = false;
        grimScaffoldEnabled = getBool(p, "grimScaffoldEnabled", false);
        grimAirPlaceEnabled = getBool(p, "grimAirPlaceEnabled", false);
        snapTapEnabled = getBool(p, "snapTapEnabled", false);

        autoFastSwimEnabled = getBool(p, "autoFastSwimEnabled", false);
        fastSinkEnabled = getBool(p, "fastSinkEnabled", false);
        fluidSpeedEnabled = getBool(p, "fluidSpeedEnabled", false);
        fluidSpeedPercent = clamp(getInt(p, "fluidSpeedPercent", 180), 100, 300);
        jesusEnabled = getBool(p, "jesusEnabled", false);
        noFluidPushEnabled = getBool(p, "noFluidPushEnabled", false);
        waterDipRiptideEnabled = getBool(p, "waterDipRiptideEnabled", false);

        noHungerEnabled = getBool(p, "noHungerEnabled", false);
        noCollisionEnabled = getBool(p, "noCollisionEnabled", false);
        noFallEnabled = getBool(p, "noFallEnabled", false);
        noFallMode = clamp(getInt(p, "noFallMode", 1), 0, 1);
        antiVelocityEnabled = getBool(p, "antiVelocityEnabled", false);
        velocityPercent = clamp(getInt(p, "velocityPercent", 0), 0, 100);
        velocityMode = clamp(getInt(p, "velocityMode", 1), 0, 4);
        velocityJumpChance = clamp(getInt(p, "velocityJumpChance", 100), 10, 100);
        noSlowEnabled = getBool(p, "noSlowEnabled", false);
        noSlowMode = clamp(getInt(p, "noSlowMode", 1), 0, 4);
        noSlowBlocksEnabled = getBool(p, "noSlowBlocksEnabled", true);
        noSlipEnabled = getBool(p, "noSlipEnabled", false);
        autoTotemEnabled = getBool(p, "autoTotemEnabled", false);
        autoTotemHealth = clamp(getInt(p, "autoTotemHealth", 12), 4, 20);
        autoTotemStrict = getBool(p, "autoTotemStrict", true);
        autoTotemLethal = getBool(p, "autoTotemLethal", true);
        autoTotemMaceDive = getBool(p, "autoTotemMaceDive", true);
        autoTotemMainhand = getBool(p, "autoTotemMainhand", false);
        autoTotemOffhandMode = clamp(getInt(p, "autoTotemOffhandMode", 0), 0, 3);
        autoTotemCrapple = getBool(p, "autoTotemCrapple", true);

        autoArmorEnabled = getBool(p, "autoArmorEnabled", false);
        autoArmorPriorityMode = clamp(getInt(p, "autoArmorPriorityMode", 0), 0, 1);
        autoArmorBlastLeggings = getBool(p, "autoArmorBlastLeggings", true);
        autoArmorElytraPriority = getBool(p, "autoArmorElytraPriority", true);
        autoArmorNoBinding = getBool(p, "autoArmorNoBinding", true);
        autoArmorSaveArmor = getBool(p, "autoArmorSaveArmor", true);
        autoArmorMinDurability = clamp(getInt(p, "autoArmorMinDurability", 10), 0, 50);
        autoArmorDelayTicks = clamp(getInt(p, "autoArmorDelayTicks", 2), 1, 20);

        totemPopTrackerEnabled = getBool(p, "totemPopTrackerEnabled", false);
        totemPopChatNotify = getBool(p, "totemPopChatNotify", true);

        autoLogEnabled = getBool(p, "autoLogEnabled", false);
        autoLogHealth = clamp(getInt(p, "autoLogHealth", 8), 2, 18);
        autoLogNoTotems = getBool(p, "autoLogNoTotems", false);
        autoLogOnEnemy = getBool(p, "autoLogOnEnemy", false);
        autoLogEnemyRange = clamp(getInt(p, "autoLogEnemyRange", 24), 8, 96);
        autoLogLowArmor = getBool(p, "autoLogLowArmor", false);
        noRotateEnabled = getBool(p, "noRotateEnabled", false);
        autoEatEnabled = getBool(p, "autoEatEnabled", false);
        autoEatHunger = clamp(getInt(p, "autoEatHunger", 14), 2, 19);
        autoEatHealth = clamp(getInt(p, "autoEatHealth", 12), 2, 19);

        packetCriticalsEnabled = getBool(p, "packetCriticalsEnabled", false);
        superKnockbackEnabled = getBool(p, "superKnockbackEnabled", false);
        superKbLegit = getBool(p, "superKbLegit", true);
        maceSmashEnabled = getBool(p, "maceSmashEnabled", false);
        maceSmashHeight = clamp(getInt(p, "maceSmashHeight", 16), 5, 19);
        maceElytraSwap = getBool(p, "maceElytraSwap", true);
        tpHitEnabled = getBool(p, "tpHitEnabled", false);
        tpHitRange = clamp(getInt(p, "tpHitRange", 12), 5, 16);
        bowPearlBombEnabled = getBool(p, "bowPearlBombEnabled", false);
        bowPearlBombPower = clamp(getInt(p, "bowPearlBombPower", 5), 1, 10);
        shieldBreakerEnabled = getBool(p, "shieldBreakerEnabled", false);
        breachSwapEnabled = getBool(p, "breachSwapEnabled", false);
        autoLootingEnabled = getBool(p, "autoLootingEnabled", false);
        blinkEnabled = false;

        auraEnabled = getBool(p, "auraEnabled", false);
        auraRangeTenths = clamp(getInt(p, "auraRangeTenths", 30), 10, 60);
        auraDelayPercent = clamp(getInt(p, "auraDelayPercent", 92), 0, 100);
        auraTargetMode = clamp(getInt(p, "auraTargetMode", 0), 0, 3);
        auraSortMode = clamp(getInt(p, "auraSortMode", 0), 0, 2);
        auraRotateMode = clamp(getInt(p, "auraRotateMode", 0), 0, 3);
        auraSwapMode = clamp(getInt(p, "auraSwapMode", 1), 0, 3);
        auraSprintMode = clamp(getInt(p, "auraSprintMode", 0), 0, 1);
        auraStanceAbuse = getBool(p, "auraStanceAbuse", false);
        auraMultitask = getBool(p, "auraMultitask", true);
        auraSwing = getBool(p, "auraSwing", true);
        auraThroughWalls = getBool(p, "auraThroughWalls", false);
        int defWall = auraThroughWalls ? 30 : 0;
        auraWallRangeTenths = clamp(getInt(p, "auraWallRangeTenths", defWall), 0, 45);
        auraMaxTargets = clamp(getInt(p, "auraMaxTargets", 1), 1, 5);
        auraFov = clamp(getInt(p, "auraFov", 360), 30, 360);
        auraIgnorePassive = getBool(p, "auraIgnorePassive", true);
        auraIgnoreTamed = getBool(p, "auraIgnoreTamed", true);
        auraIgnoreNamed = getBool(p, "auraIgnoreNamed", true);
        auraIgnoreBabies = getBool(p, "auraIgnoreBabies", false);
        auraIgnoreInvisible = getBool(p, "auraIgnoreInvisible", false);
        auraShieldMode = clamp(getInt(p, "auraShieldMode", 0), 0, 2);
        auraAutoUnblock = getBool(p, "auraAutoUnblock", true);
        auraPauseElytra = getBool(p, "auraPauseElytra", true);
        auraPauseGui = getBool(p, "auraPauseGui", true);
        auraTpsSync = getBool(p, "auraTpsSync", true);
        auraSmartCrits = getBool(p, "auraSmartCrits", false);

        crystalAuraEnabled = getBool(p, "crystalAuraEnabled", false);
        crystalDoPlace = getBool(p, "crystalDoPlace", true);
        crystalDoBreak = getBool(p, "crystalDoBreak", true);
        crystalPlaceRangeTenths = clamp(getInt(p, "crystalPlaceRangeTenths", 44), 20, 60);
        crystalBreakRangeTenths = clamp(getInt(p, "crystalBreakRangeTenths", 30), 20, 60);
        crystalMinDmg = clamp(getInt(p, "crystalMinDmg", 5), 1, 36);
        crystalMaxSelfDmg = clamp(getInt(p, "crystalMaxSelfDmg", 10), 1, 36);
        crystalNoSelfPop = getBool(p, "crystalNoSelfPop", true);
        crystalFacePlace = getBool(p, "crystalFacePlace", true);
        crystalFacePlaceHp = clamp(getInt(p, "crystalFacePlaceHp", 8), 2, 20);
        crystalPlaceDelay = clamp(getInt(p, "crystalPlaceDelay", 0), 0, 10);
        crystalBreakDelay = clamp(getInt(p, "crystalBreakDelay", 0), 0, 10);
        crystalInhibitTicks = clamp(getInt(p, "crystalInhibitTicks", 4), 1, 15);
        crystalRotate = getBool(p, "crystalRotate", true);
        crystalStrictDirection = getBool(p, "crystalStrictDirection", true);
        crystalAutoSwap = getBool(p, "crystalAutoSwap", true);
        crystalAntiWeak = getBool(p, "crystalAntiWeak", true);
        crystalMultitask = getBool(p, "crystalMultitask", false);
        crystalSwing = getBool(p, "crystalSwing", true);
        crystalInstantBreak = getBool(p, "crystalInstantBreak", true);
        crystalExtrapolateTicks = clamp(getInt(p, "crystalExtrapolateTicks", 2), 0, 4);
        crystalBasePlace = getBool(p, "crystalBasePlace", false);
        crystalMineIgnore = getBool(p, "crystalMineIgnore", true);
        crystalMinRatioTenths = clamp(getInt(p, "crystalMinRatioTenths", 10), 0, 30);
        crystalNoFriendPop = getBool(p, "crystalNoFriendPop", true);
        crystalArmorBreakPct = clamp(getInt(p, "crystalArmorBreakPct", 15), 0, 30);
        crystalSequential = getBool(p, "crystalSequential", true);

        surroundEnabled = getBool(p, "surroundEnabled", false);
        surroundAutoCenter = getBool(p, "surroundAutoCenter", true);
        surroundAutoDisableJump = getBool(p, "surroundAutoDisableJump", true);
        surroundRotate = getBool(p, "surroundRotate", true);
        surroundExtend = getBool(p, "surroundExtend", true);
        surroundBreakCrystals = getBool(p, "surroundBreakCrystals", true);
        surroundSequential = getBool(p, "surroundSequential", true);
        surroundDoubleHeight = getBool(p, "surroundDoubleHeight", false);

        blockerEnabled = getBool(p, "blockerEnabled", false);
        blockerSurround = getBool(p, "blockerSurround", true);
        blockerFace = getBool(p, "blockerFace", true);
        blockerAntiCev = getBool(p, "blockerAntiCev", true);
        blockerMinStage = clamp(getInt(p, "blockerMinStage", 4), 1, 9);

        triggerBotEnabled = getBool(p, "triggerBotEnabled", false);
        triggerBotDelayPercent = clamp(getInt(p, "triggerBotDelayPercent", 94), 50, 100);
        triggerBotTargetMode = clamp(getInt(p, "triggerBotTargetMode", 0), 0, 3);
        triggerBotCritsOnly = getBool(p, "triggerBotCritsOnly", false);
        triggerBotOnlyWeapon = getBool(p, "triggerBotOnlyWeapon", true);
        triggerBotMultitask = getBool(p, "triggerBotMultitask", false);

        keepSprintEnabled = getBool(p, "keepSprintEnabled", false);
        keepSprintMotionPercent = clamp(getInt(p, "keepSprintMotionPercent", 100), 60, 100);
        keepSprintHurtPercent = clamp(getInt(p, "keepSprintHurtPercent", 100), 60, 100);

        noMissCooldownEnabled = getBool(p, "noMissCooldownEnabled", false);
        noMissRemoveDelay = getBool(p, "noMissRemoveDelay", true);
        noMissCancelAirSwing = getBool(p, "noMissCancelAirSwing", false);

        spearKillEnabled = getBool(p, "spearKillEnabled", false);
        spearMaxRange = clamp(getInt(p, "spearMaxRange", 45), 6, 120);
        spearMaxSpeedTenths = clamp(getInt(p, "spearMaxSpeedTenths", 70), 20, 100);
        spearBoostMode = getBool(p, "spearBoostMode", false);

        windHopEnabled = getBool(p, "windHopEnabled", false);
        windHopHorizontal = getBool(p, "windHopHorizontal", true);
        windHopPitch = clamp(getInt(p, "windHopPitch", 72), 55, 90);

        anchorAuraEnabled = getBool(p, "anchorAuraEnabled", false);
        anchorRangeTenths = clamp(getInt(p, "anchorRangeTenths", 44), 25, 55);
        anchorMinDmg = clamp(getInt(p, "anchorMinDmg", 6), 1, 36);
        anchorMaxSelfDmg = clamp(getInt(p, "anchorMaxSelfDmg", 10), 1, 36);
        anchorDelayTicks = clamp(getInt(p, "anchorDelayTicks", 1), 0, 8);
        anchorRotate = getBool(p, "anchorRotate", true);
        anchorNoFriendPop = getBool(p, "anchorNoFriendPop", true);
        anchorStrictDirection = getBool(p, "anchorStrictDirection", true);

        holeSnapEnabled = getBool(p, "holeSnapEnabled", false);
        holeSnapRange = clamp(getInt(p, "holeSnapRange", 5), 2, 8);
        holeSnapAutoDisable = getBool(p, "holeSnapAutoDisable", true);

        autoTrapEnabled = getBool(p, "autoTrapEnabled", false);
        selfTrapEnabled = getBool(p, "selfTrapEnabled", false);
        holeFillerEnabled = getBool(p, "holeFillerEnabled", false);
        antiPhaseEnabled = getBool(p, "antiPhaseEnabled", false);
        antiPearlEnabled = getBool(p, "antiPearlEnabled", false);

        autoBowReleaseEnabled = getBool(p, "autoBowReleaseEnabled", false);
        autoBowChargeTicks = clamp(getInt(p, "autoBowChargeTicks", 6), 3, 20);
        autoBowCrossbow = getBool(p, "autoBowCrossbow", true);
        backtrackEnabled = getBool(p, "backtrackEnabled", false);
        backtrackDelayMs = clamp(getInt(p, "backtrackDelayMs", 120), 20, 350);
        backtrackRangeTenths = clamp(getInt(p, "backtrackRangeTenths", 35), 20, 60);
        backtrackAttackOnly = getBool(p, "backtrackAttackOnly", true);

        entitySpeedEnabled = getBool(p, "entitySpeedEnabled", false);
        entitySpeedPercent = clamp(getInt(p, "entitySpeedPercent", 200), 100, 400);
        entityStepEnabled = getBool(p, "entityStepEnabled", false);
        maxHorseJumpEnabled = getBool(p, "maxHorseJumpEnabled", false);
        boatFlyEnabled = getBool(p, "boatFlyEnabled", false);
        striderPigFlyEnabled = getBool(p, "striderPigFlyEnabled", false);
        striderFlyStepHundredths = clamp(getInt(p, "striderFlyStepHundredths", 42), 15, 43);
        striderFlyDummyTicks = clamp(getInt(p, "striderFlyDummyTicks", 2), 1, 5);
        striderFlyClimb = getBool(p, "striderFlyClimb", true);
        striderFlyPitchDescend = getBool(p, "striderFlyPitchDescend", true);
        striderFlyAntiKick = getBool(p, "striderFlyAntiKick", true);
        middleClickExtraEnabled = getBool(p, "middleClickExtraEnabled", false);
        middleClickMode = clamp(getInt(p, "middleClickMode", 0), 0, MCE_MODE_NAMES.length - 1);
        portalGuiEnabled = getBool(p, "portalGuiEnabled", false);
        globalEventsEnabled = getBool(p, "globalEventsEnabled", false);
        visualRangeNotifierEnabled = getBool(p, "visualRangeNotifierEnabled", false);
        xCarryEnabled = getBool(p, "xCarryEnabled", false);
        speedMineEnabled = getBool(p, "speedMineEnabled", false);
        speedMineMode = clamp(getInt(p, "speedMineMode", 0), 0, 1);
        speedMinePercent = clamp(getInt(p, "speedMinePercent", 95), 70, 100);
        speedMineRangeTenths = clamp(getInt(p, "speedMineRangeTenths", 48), 30, 60);
        speedMineGrim = getBool(p, "speedMineGrim", true);
        speedMineDoubleBreak = getBool(p, "speedMineDoubleBreak", true);
        speedMineInstantRebreak = getBool(p, "speedMineInstantRebreak", true);
        speedMineAutoSwap = getBool(p, "speedMineAutoSwap", true);
        speedMineRotate = getBool(p, "speedMineRotate", true);
        speedMineTpsSync = getBool(p, "speedMineTpsSync", true);
        speedMineMultitask = getBool(p, "speedMineMultitask", false);

        autoMineEnabled = getBool(p, "autoMineEnabled", false);
        autoMineRangeTenths = clamp(getInt(p, "autoMineRangeTenths", 46), 30, 60);
        autoMineAntiCrawl = getBool(p, "autoMineAntiCrawl", true);
        autoMineAvoidSelf = getBool(p, "autoMineAvoidSelf", true);
        autoMineAntiRegear = getBool(p, "autoMineAntiRegear", true);
        fastPlaceEnabled = getBool(p, "fastPlaceEnabled", false);
        noBreakDelayEnabled = getBool(p, "noBreakDelayEnabled", false);
        ghostBlockFixerEnabled = getBool(p, "ghostBlockFixerEnabled", false);
        ghostFixDelayMs = clamp(getInt(p, "ghostFixDelayMs", 50), 20, 250);
        replenishEnabled = getBool(p, "replenishEnabled", false);
        replenishPercent = clamp(getInt(p, "replenishPercent", 25), 5, 80);
        replenishDelayTicks = clamp(getInt(p, "replenishDelayTicks", 2), 1, 10);
        replenishAllowResistant = getBool(p, "replenishAllowResistant", false);

        autoXpEnabled = getBool(p, "autoXpEnabled", false);
        autoXpBottlesPerTick = clamp(getInt(p, "autoXpBottlesPerTick", 1), 1, 4);
        autoXpDelayTicks = clamp(getInt(p, "autoXpDelayTicks", 1), 0, 5);
        autoXpDurabilityCheck = getBool(p, "autoXpDurabilityCheck", true);
        autoXpRotate = getBool(p, "autoXpRotate", true);
        autoXpMultitask = getBool(p, "autoXpMultitask", false);
        autoXpSwing = getBool(p, "autoXpSwing", false);

        autoToolEnabled = getBool(p, "autoToolEnabled", false);
        autoToolSwitchBack = getBool(p, "autoToolSwitchBack", true);
        toolSaverEnabled = getBool(p, "toolSaverEnabled", false);
        toolSaverPercent = clamp(getInt(p, "toolSaverPercent", 8), 1, 30);

        invResyncEnabled = getBool(p, "invResyncEnabled", false);
        invResyncDelayTicks = clamp(getInt(p, "invResyncDelayTicks", 120), 40, 600);

        clutchEnabled = getBool(p, "clutchEnabled", false);
        chorusControlEnabled = getBool(p, "chorusControlEnabled", false);
        avoidEnabled = getBool(p, "avoidEnabled", false);
        avoidVoid = getBool(p, "avoidVoid", true);
        antiLevitationEnabled = getBool(p, "antiLevitationEnabled", false);
        noPacketKickEnabled = getBool(p, "noPacketKickEnabled", false);
        lockSlotsEnabled = getBool(p, "lockSlotsEnabled", false);
        lockedSlotsMask = getInt(p, "lockedSlotsMask", 0);

        if (antiMovedWronglyEnabled) enforceAntiMovedWrongly();
    }

    public static void writeFeatureSettings(Properties p) {
        setBool(p, "antiMovedWronglyEnabled", antiMovedWronglyEnabled);
        setBool(p, "moveFixEnabled", moveFixEnabled);
        setInt(p, "moveFixMode", moveFixMode);
        setBool(p, "rotHumanizeEnabled", rotHumanizeEnabled);
        setInt(p, "rotSmoothSpeed", rotSmoothSpeed);
        setBool(p, "rotVisualSync", rotVisualSync);
        setBool(p, "rotLeadAim", rotLeadAim);
        setBool(p, "rotDeadzone", rotDeadzone);
        setBool(p, "packetLimiterEnabled", packetLimiterEnabled);
        setInt(p, "packetLimiterMaxPerSec", packetLimiterMaxPerSec);
        setBool(p, "noServerSlotEnabled", noServerSlotEnabled);
        setBool(p, "friendProtectEnabled", friendProtectEnabled);

        setBool(p, "lavaSpoofEnabled", lavaSpoofEnabled);
        setBool(p, "surfaceTakeoffEnabled", surfaceTakeoffEnabled);
        setInt(p, "holdTicks", holdTicks);
        setBool(p, "autoDeployEnabled", autoDeployEnabled);
        setBool(p, "airBrakeEnabled", airBrakeEnabled);
        setBool(p, "elytraControlEnabled", elytraControlEnabled);
        setInt(p, "elytraControlSpeedBps", elytraControlSpeedBps);
        setBool(p, "elytraBounceEnabled", elytraBounceEnabled);
        setBool(p, "autoBoostEnabled", autoBoostEnabled);
        setBool(p, "elytraPitchEnabled", elytraPitchEnabled);
        setBool(p, "noKineticDamageEnabled", noKineticDamageEnabled);
        setBool(p, "autoElytraSwapEnabled", autoElytraSwapEnabled);
        setBool(p, "elytraReplaceEnabled", elytraReplaceEnabled);
        setInt(p, "elytraReplaceDurability", elytraReplaceDurability);
        setBool(p, "uncapFireworkSpeed", uncapFireworkSpeed);
        setBool(p, "fireworkHyperEnabled", fireworkHyperEnabled);
        setInt(p, "fireworkHyperMaxBps", fireworkHyperMaxBps);
        setBool(p, "fireworkHyperBrake", fireworkHyperBrake);
        setBool(p, "fireworkHyperStrafe", fireworkHyperStrafe);
        setBool(p, "fireworkHyperLevelLock", fireworkHyperLevelLock);
        setBool(p, "fireworkHyperWallSafe", fireworkHyperWallSafe);
        setBool(p, "fireworkHyperPortal", fireworkHyperPortal);
        setBool(p, "fireworkHyperAutoRocket", fireworkHyperAutoRocket);
        setBool(p, "fireworkHyperAutoDiag", fireworkHyperAutoDiag);
        setBool(p, "fireworkHyperAutoPortal", fireworkHyperAutoPortal);
        setInt(p, "fireworkHyperPortalTick", fireworkHyperPortalTick);
        setInt(p, "maxFireworkSpeedBps", maxFireworkSpeedBps);
        setBool(p, "rocketExtenderEnabled", rocketExtenderEnabled);
        setInt(p, "rocketExtenderTimeoutSec", rocketExtenderTimeoutSec);
        setBool(p, "rocketExtenderHold", rocketExtenderHold);
        setBool(p, "elytraRecastEnabled", elytraRecastEnabled);

        setBool(p, "alwaysSprintEnabled", alwaysSprintEnabled);
        setBool(p, "noJumpDelayEnabled", noJumpDelayEnabled);
        setBool(p, "safeWalkEnabled", safeWalkEnabled);
        setBool(p, "safeWalkLegitShift", safeWalkLegitShift);
        setBool(p, "stepEnabled", stepEnabled);
        setInt(p, "stepHeightTenths", stepHeightTenths);
        setBool(p, "fastClimbEnabled", fastClimbEnabled);
        setBool(p, "airStrafeEnabled", airStrafeEnabled);
        setBool(p, "fastSneakEnabled", fastSneakEnabled);
        setBool(p, "spiderEnabled", spiderEnabled);
        setBool(p, "reverseStepEnabled", reverseStepEnabled);
        setBool(p, "highJumpEnabled", highJumpEnabled);
        setInt(p, "highJumpPercent", highJumpPercent);
        setBool(p, "guiMoveEnabled", guiMoveEnabled);
        setBool(p, "grimScaffoldEnabled", grimScaffoldEnabled);
        setBool(p, "grimAirPlaceEnabled", grimAirPlaceEnabled);
        setBool(p, "snapTapEnabled", snapTapEnabled);

        setBool(p, "autoFastSwimEnabled", autoFastSwimEnabled);
        setBool(p, "fastSinkEnabled", fastSinkEnabled);
        setBool(p, "fluidSpeedEnabled", fluidSpeedEnabled);
        setInt(p, "fluidSpeedPercent", fluidSpeedPercent);
        setBool(p, "jesusEnabled", jesusEnabled);
        setBool(p, "noFluidPushEnabled", noFluidPushEnabled);
        setBool(p, "waterDipRiptideEnabled", waterDipRiptideEnabled);

        setBool(p, "noHungerEnabled", noHungerEnabled);
        setBool(p, "noCollisionEnabled", noCollisionEnabled);
        setBool(p, "noFallEnabled", noFallEnabled);
        setInt(p, "noFallMode", noFallMode);
        setBool(p, "antiVelocityEnabled", antiVelocityEnabled);
        setInt(p, "velocityPercent", velocityPercent);
        setInt(p, "velocityMode", velocityMode);
        setInt(p, "velocityJumpChance", velocityJumpChance);
        setBool(p, "noSlowEnabled", noSlowEnabled);
        setInt(p, "noSlowMode", noSlowMode);
        setBool(p, "noSlowBlocksEnabled", noSlowBlocksEnabled);
        setBool(p, "noSlipEnabled", noSlipEnabled);
        setBool(p, "autoTotemEnabled", autoTotemEnabled);
        setInt(p, "autoTotemHealth", autoTotemHealth);
        setBool(p, "autoTotemStrict", autoTotemStrict);
        setBool(p, "autoTotemLethal", autoTotemLethal);
        setBool(p, "autoTotemMaceDive", autoTotemMaceDive);
        setBool(p, "autoTotemMainhand", autoTotemMainhand);
        setInt(p, "autoTotemOffhandMode", autoTotemOffhandMode);
        setBool(p, "autoTotemCrapple", autoTotemCrapple);

        setBool(p, "autoArmorEnabled", autoArmorEnabled);
        setInt(p, "autoArmorPriorityMode", autoArmorPriorityMode);
        setBool(p, "autoArmorBlastLeggings", autoArmorBlastLeggings);
        setBool(p, "autoArmorElytraPriority", autoArmorElytraPriority);
        setBool(p, "autoArmorNoBinding", autoArmorNoBinding);
        setBool(p, "autoArmorSaveArmor", autoArmorSaveArmor);
        setInt(p, "autoArmorMinDurability", autoArmorMinDurability);
        setInt(p, "autoArmorDelayTicks", autoArmorDelayTicks);

        setBool(p, "totemPopTrackerEnabled", totemPopTrackerEnabled);
        setBool(p, "totemPopChatNotify", totemPopChatNotify);

        setBool(p, "autoLogEnabled", autoLogEnabled);
        setInt(p, "autoLogHealth", autoLogHealth);
        setBool(p, "autoLogNoTotems", autoLogNoTotems);
        setBool(p, "autoLogOnEnemy", autoLogOnEnemy);
        setInt(p, "autoLogEnemyRange", autoLogEnemyRange);
        setBool(p, "autoLogLowArmor", autoLogLowArmor);
        setBool(p, "noRotateEnabled", noRotateEnabled);
        setBool(p, "autoEatEnabled", autoEatEnabled);
        setInt(p, "autoEatHunger", autoEatHunger);
        setInt(p, "autoEatHealth", autoEatHealth);

        setBool(p, "packetCriticalsEnabled", packetCriticalsEnabled);
        setBool(p, "superKnockbackEnabled", superKnockbackEnabled);
        setBool(p, "superKbLegit", superKbLegit);
        setBool(p, "maceSmashEnabled", maceSmashEnabled);
        setInt(p, "maceSmashHeight", maceSmashHeight);
        setBool(p, "maceElytraSwap", maceElytraSwap);
        setBool(p, "tpHitEnabled", tpHitEnabled);
        setInt(p, "tpHitRange", tpHitRange);
        setBool(p, "bowPearlBombEnabled", bowPearlBombEnabled);
        setInt(p, "bowPearlBombPower", bowPearlBombPower);
        setBool(p, "shieldBreakerEnabled", shieldBreakerEnabled);
        setBool(p, "breachSwapEnabled", breachSwapEnabled);
        setBool(p, "autoLootingEnabled", autoLootingEnabled);

        setBool(p, "auraEnabled", auraEnabled);
        setInt(p, "auraRangeTenths", auraRangeTenths);
        setInt(p, "auraDelayPercent", auraDelayPercent);
        setInt(p, "auraTargetMode", auraTargetMode);
        setInt(p, "auraSortMode", auraSortMode);
        setInt(p, "auraRotateMode", auraRotateMode);
        setInt(p, "auraSwapMode", auraSwapMode);
        setInt(p, "auraSprintMode", auraSprintMode);
        setBool(p, "auraStanceAbuse", auraStanceAbuse);
        setBool(p, "auraMultitask", auraMultitask);
        setBool(p, "auraSwing", auraSwing);
        setBool(p, "auraThroughWalls", auraWallRangeTenths > 0);
        setInt(p, "auraWallRangeTenths", auraWallRangeTenths);
        setInt(p, "auraMaxTargets", auraMaxTargets);
        setInt(p, "auraFov", auraFov);
        setBool(p, "auraIgnorePassive", auraIgnorePassive);
        setBool(p, "auraIgnoreTamed", auraIgnoreTamed);
        setBool(p, "auraIgnoreNamed", auraIgnoreNamed);
        setBool(p, "auraIgnoreBabies", auraIgnoreBabies);
        setBool(p, "auraIgnoreInvisible", auraIgnoreInvisible);
        setInt(p, "auraShieldMode", auraShieldMode);
        setBool(p, "auraAutoUnblock", auraAutoUnblock);
        setBool(p, "auraPauseElytra", auraPauseElytra);
        setBool(p, "auraPauseGui", auraPauseGui);
        setBool(p, "auraTpsSync", auraTpsSync);
        setBool(p, "auraSmartCrits", auraSmartCrits);

        setBool(p, "crystalAuraEnabled", crystalAuraEnabled);
        setBool(p, "crystalDoPlace", crystalDoPlace);
        setBool(p, "crystalDoBreak", crystalDoBreak);
        setInt(p, "crystalPlaceRangeTenths", crystalPlaceRangeTenths);
        setInt(p, "crystalBreakRangeTenths", crystalBreakRangeTenths);
        setInt(p, "crystalMinDmg", crystalMinDmg);
        setInt(p, "crystalMaxSelfDmg", crystalMaxSelfDmg);
        setBool(p, "crystalNoSelfPop", crystalNoSelfPop);
        setBool(p, "crystalFacePlace", crystalFacePlace);
        setInt(p, "crystalFacePlaceHp", crystalFacePlaceHp);
        setInt(p, "crystalPlaceDelay", crystalPlaceDelay);
        setInt(p, "crystalBreakDelay", crystalBreakDelay);
        setInt(p, "crystalInhibitTicks", crystalInhibitTicks);
        setBool(p, "crystalRotate", crystalRotate);
        setBool(p, "crystalStrictDirection", crystalStrictDirection);
        setBool(p, "crystalAutoSwap", crystalAutoSwap);
        setBool(p, "crystalAntiWeak", crystalAntiWeak);
        setBool(p, "crystalMultitask", crystalMultitask);
        setBool(p, "crystalSwing", crystalSwing);
        setBool(p, "crystalInstantBreak", crystalInstantBreak);
        setInt(p, "crystalExtrapolateTicks", crystalExtrapolateTicks);
        setBool(p, "crystalBasePlace", crystalBasePlace);
        setBool(p, "crystalMineIgnore", crystalMineIgnore);
        setInt(p, "crystalMinRatioTenths", crystalMinRatioTenths);
        setBool(p, "crystalNoFriendPop", crystalNoFriendPop);
        setInt(p, "crystalArmorBreakPct", crystalArmorBreakPct);
        setBool(p, "crystalSequential", crystalSequential);

        setBool(p, "surroundEnabled", surroundEnabled);
        setBool(p, "surroundAutoCenter", surroundAutoCenter);
        setBool(p, "surroundAutoDisableJump", surroundAutoDisableJump);
        setBool(p, "surroundRotate", surroundRotate);
        setBool(p, "surroundExtend", surroundExtend);
        setBool(p, "surroundBreakCrystals", surroundBreakCrystals);
        setBool(p, "surroundSequential", surroundSequential);
        setBool(p, "surroundDoubleHeight", surroundDoubleHeight);

        setBool(p, "blockerEnabled", blockerEnabled);
        setBool(p, "blockerSurround", blockerSurround);
        setBool(p, "blockerFace", blockerFace);
        setBool(p, "blockerAntiCev", blockerAntiCev);
        setInt(p, "blockerMinStage", blockerMinStage);

        setBool(p, "triggerBotEnabled", triggerBotEnabled);
        setInt(p, "triggerBotDelayPercent", triggerBotDelayPercent);
        setInt(p, "triggerBotTargetMode", triggerBotTargetMode);
        setBool(p, "triggerBotCritsOnly", triggerBotCritsOnly);
        setBool(p, "triggerBotOnlyWeapon", triggerBotOnlyWeapon);
        setBool(p, "triggerBotMultitask", triggerBotMultitask);

        setBool(p, "keepSprintEnabled", keepSprintEnabled);
        setInt(p, "keepSprintMotionPercent", keepSprintMotionPercent);
        setInt(p, "keepSprintHurtPercent", keepSprintHurtPercent);

        setBool(p, "noMissCooldownEnabled", noMissCooldownEnabled);
        setBool(p, "noMissRemoveDelay", noMissRemoveDelay);
        setBool(p, "noMissCancelAirSwing", noMissCancelAirSwing);

        setBool(p, "spearKillEnabled", spearKillEnabled);
        setInt(p, "spearMaxRange", spearMaxRange);
        setInt(p, "spearMaxSpeedTenths", spearMaxSpeedTenths);
        setBool(p, "spearBoostMode", spearBoostMode);

        setBool(p, "windHopEnabled", windHopEnabled);
        setBool(p, "windHopHorizontal", windHopHorizontal);
        setInt(p, "windHopPitch", windHopPitch);

        setBool(p, "anchorAuraEnabled", anchorAuraEnabled);
        setInt(p, "anchorRangeTenths", anchorRangeTenths);
        setInt(p, "anchorMinDmg", anchorMinDmg);
        setInt(p, "anchorMaxSelfDmg", anchorMaxSelfDmg);
        setInt(p, "anchorDelayTicks", anchorDelayTicks);
        setBool(p, "anchorRotate", anchorRotate);
        setBool(p, "anchorNoFriendPop", anchorNoFriendPop);
        setBool(p, "anchorStrictDirection", anchorStrictDirection);

        setBool(p, "holeSnapEnabled", holeSnapEnabled);
        setInt(p, "holeSnapRange", holeSnapRange);
        setBool(p, "holeSnapAutoDisable", holeSnapAutoDisable);

        setBool(p, "autoTrapEnabled", autoTrapEnabled);
        setBool(p, "selfTrapEnabled", selfTrapEnabled);
        setBool(p, "holeFillerEnabled", holeFillerEnabled);
        setBool(p, "antiPhaseEnabled", antiPhaseEnabled);
        setBool(p, "antiPearlEnabled", antiPearlEnabled);

        setBool(p, "autoBowReleaseEnabled", autoBowReleaseEnabled);
        setInt(p, "autoBowChargeTicks", autoBowChargeTicks);
        setBool(p, "autoBowCrossbow", autoBowCrossbow);
        setBool(p, "backtrackEnabled", backtrackEnabled);
        setInt(p, "backtrackDelayMs", backtrackDelayMs);
        setInt(p, "backtrackRangeTenths", backtrackRangeTenths);
        setBool(p, "backtrackAttackOnly", backtrackAttackOnly);

        setBool(p, "entitySpeedEnabled", entitySpeedEnabled);
        setInt(p, "entitySpeedPercent", entitySpeedPercent);
        setBool(p, "entityStepEnabled", entityStepEnabled);
        setBool(p, "maxHorseJumpEnabled", maxHorseJumpEnabled);
        setBool(p, "boatFlyEnabled", boatFlyEnabled);
        setBool(p, "striderPigFlyEnabled", striderPigFlyEnabled);
        setInt(p, "striderFlyStepHundredths", striderFlyStepHundredths);
        setInt(p, "striderFlyDummyTicks", striderFlyDummyTicks);
        setBool(p, "striderFlyClimb", striderFlyClimb);
        setBool(p, "striderFlyPitchDescend", striderFlyPitchDescend);
        setBool(p, "striderFlyAntiKick", striderFlyAntiKick);
        setBool(p, "middleClickExtraEnabled", middleClickExtraEnabled);
        setInt(p, "middleClickMode", middleClickMode);
        setBool(p, "portalGuiEnabled", portalGuiEnabled);
        setBool(p, "globalEventsEnabled", globalEventsEnabled);
        setBool(p, "visualRangeNotifierEnabled", visualRangeNotifierEnabled);
        setBool(p, "xCarryEnabled", xCarryEnabled);
        setBool(p, "speedMineEnabled", speedMineEnabled);
        setInt(p, "speedMineMode", speedMineMode);
        setInt(p, "speedMinePercent", speedMinePercent);
        setInt(p, "speedMineRangeTenths", speedMineRangeTenths);
        setBool(p, "speedMineGrim", speedMineGrim);
        setBool(p, "speedMineDoubleBreak", speedMineDoubleBreak);
        setBool(p, "speedMineInstantRebreak", speedMineInstantRebreak);
        setBool(p, "speedMineAutoSwap", speedMineAutoSwap);
        setBool(p, "speedMineRotate", speedMineRotate);
        setBool(p, "speedMineTpsSync", speedMineTpsSync);
        setBool(p, "speedMineMultitask", speedMineMultitask);

        setBool(p, "autoMineEnabled", autoMineEnabled);
        setInt(p, "autoMineRangeTenths", autoMineRangeTenths);
        setBool(p, "autoMineAntiCrawl", autoMineAntiCrawl);
        setBool(p, "autoMineAvoidSelf", autoMineAvoidSelf);
        setBool(p, "autoMineAntiRegear", autoMineAntiRegear);
        setBool(p, "fastPlaceEnabled", fastPlaceEnabled);
        setBool(p, "noBreakDelayEnabled", noBreakDelayEnabled);
        setBool(p, "ghostBlockFixerEnabled", ghostBlockFixerEnabled);
        setInt(p, "ghostFixDelayMs", ghostFixDelayMs);
        setBool(p, "replenishEnabled", replenishEnabled);
        setInt(p, "replenishPercent", replenishPercent);
        setInt(p, "replenishDelayTicks", replenishDelayTicks);
        setBool(p, "replenishAllowResistant", replenishAllowResistant);

        setBool(p, "autoXpEnabled", autoXpEnabled);
        setInt(p, "autoXpBottlesPerTick", autoXpBottlesPerTick);
        setInt(p, "autoXpDelayTicks", autoXpDelayTicks);
        setBool(p, "autoXpDurabilityCheck", autoXpDurabilityCheck);
        setBool(p, "autoXpRotate", autoXpRotate);
        setBool(p, "autoXpMultitask", autoXpMultitask);
        setBool(p, "autoXpSwing", autoXpSwing);

        setBool(p, "autoToolEnabled", autoToolEnabled);
        setBool(p, "autoToolSwitchBack", autoToolSwitchBack);
        setBool(p, "toolSaverEnabled", toolSaverEnabled);
        setInt(p, "toolSaverPercent", toolSaverPercent);

        setBool(p, "invResyncEnabled", invResyncEnabled);
        setInt(p, "invResyncDelayTicks", invResyncDelayTicks);

        setBool(p, "clutchEnabled", clutchEnabled);
        setBool(p, "chorusControlEnabled", chorusControlEnabled);
        setBool(p, "avoidEnabled", avoidEnabled);
        setBool(p, "avoidVoid", avoidVoid);
        setBool(p, "antiLevitationEnabled", antiLevitationEnabled);
        setBool(p, "noPacketKickEnabled", noPacketKickEnabled);
        setBool(p, "lockSlotsEnabled", lockSlotsEnabled);
        setInt(p, "lockedSlotsMask", lockedSlotsMask);

    }

    public static void load() {
        Path source = Files.exists(CONFIG_PATH) ? CONFIG_PATH : CONFIG_PATH.resolveSibling("vvvarioustweaks.properties");
        if (!Files.exists(source)) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(source)) {
            p.load(in);
            activeProfileName = source.equals(CONFIG_PATH) ? p.getProperty("activeProfileName", "").trim() : "";
            FRIENDS.clear();
            String friendsRaw = p.getProperty("friends", "");
            if (!friendsRaw.isBlank()) {
                for (String entry : friendsRaw.split(",")) {
                    addFriend(entry);
                }
            }

            readFeatureSettings(p);

            for (String propName : p.stringPropertyNames()) {
                if (propName.startsWith("bind.")) {
                    String modId = propName.substring(5);
                    int code = getInt(p, propName, BindManager.UNBOUND);
                    if (code != BindManager.UNBOUND) {
                        BindManager.setBindRaw(modId, code);
                    }
                } else if (propName.startsWith("bindhold.")) {
                    String modId = propName.substring(9);
                    if (getBool(p, propName, false)) {
                        BindManager.setHoldModeRaw(modId, true);
                    }
                }
            }
        } catch (IOException ignored) {
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("activeProfileName", activeProfileName == null ? "" : activeProfileName);
        p.setProperty("friends", String.join(",", FRIENDS));
        writeFeatureSettings(p);

        for (var bindEntry : BindManager.getAllBinds().entrySet()) {
            if (bindEntry.getValue() != null && bindEntry.getValue() != BindManager.UNBOUND) {
                setInt(p, "bind." + bindEntry.getKey(), bindEntry.getValue());
            }
        }
        for (String holdMod : BindManager.getAllHoldBinds()) {
            setBool(p, "bindhold." + holdMod, true);
        }

        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (OutputStream out = Files.newOutputStream(CONFIG_PATH)) {
                p.store(out, "VVVariousTweaks migration config");
            }
        } catch (IOException ignored) {
        }
    }

    private static boolean getBool(Properties p, String key, boolean def) {
        return Boolean.parseBoolean(p.getProperty(key, Boolean.toString(def)));
    }

    private static int getInt(Properties p, String key, int def) {
        try {
            return Integer.parseInt(p.getProperty(key, Integer.toString(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static void setBool(Properties p, String key, boolean val) {
        p.setProperty(key, Boolean.toString(val));
    }

    private static void setInt(Properties p, String key, int val) {
        p.setProperty(key, Integer.toString(val));
    }

    public static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
