package org.lavaelytraunfix.core;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lavaelytraunfix.AirFreezeState;
import org.lavaelytraunfix.AutoArmor;
import org.lavaelytraunfix.AutoEat;
import org.lavaelytraunfix.AutoXP;
import org.lavaelytraunfix.ElytraReplace;
import org.lavaelytraunfix.Replenish;
import org.lavaelytraunfix.ToolHelper;
import org.lavaelytraunfix.Backtrack;
import org.lavaelytraunfix.BedrockBreaker;
import org.lavaelytraunfix.BlinkState;
import org.lavaelytraunfix.ChatCommands;
import org.lavaelytraunfix.CrystalAura;
import org.lavaelytraunfix.FireworkHyperSpeed;
import org.lavaelytraunfix.GhostBlockFixer;
import org.lavaelytraunfix.KillAura;
import org.lavaelytraunfix.ModConfig;
import org.lavaelytraunfix.MovementFeatures;
import org.lavaelytraunfix.SnapTap;
import org.lavaelytraunfix.AutoMine;
import org.lavaelytraunfix.Blocker;
import org.lavaelytraunfix.KeepSprint;
import org.lavaelytraunfix.SpeedMine;
import org.lavaelytraunfix.Surround;
import org.lavaelytraunfix.AnchorAura;
import org.lavaelytraunfix.AutoBowRelease;
import org.lavaelytraunfix.AutoWindCharge;
import org.lavaelytraunfix.HoleSnap;
import org.lavaelytraunfix.RocketExtender;
import org.lavaelytraunfix.SpearKill;
import org.lavaelytraunfix.StriderPigFly;
import org.lavaelytraunfix.TacticalTrap;
import org.lavaelytraunfix.TriggerBot;
import org.lavaelytraunfix.UtilityModules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Универсальный менеджер биндов для всех модулей VVVariousTweaks (Minecraft 26.3 / InputConstants).
 * Кодировка клавиш:
 *   0   = нет бинда
 *   > 0 = InputConstants key code (клавиатура)
 *   < 0 = кнопка мыши: -(button + 1), где button >= 2 (MMB = -3, MB4 = -4, MB5 = -5...)
 */
public final class BindManager {
    public static final int UNBOUND = 0;

    private static final Map<String, Integer> BINDS = new LinkedHashMap<>();
    private static final java.util.Set<String> HOLD_BINDS = new java.util.LinkedHashSet<>();
    private static final Map<String, ModuleBind> REGISTRY = new LinkedHashMap<>();
    private static final Map<Integer, Boolean> INGAME_WAS_DOWN = new HashMap<>();
    private static boolean registryInitialized = false;

    private static final Map<String, String> KEY_ALIASES = new HashMap<>();
    static {
        KEY_ALIASES.put("lshift", "left.shift");
        KEY_ALIASES.put("shift", "left.shift");
        KEY_ALIASES.put("rshift", "right.shift");
        KEY_ALIASES.put("lctrl", "left.control");
        KEY_ALIASES.put("ctrl", "left.control");
        KEY_ALIASES.put("rctrl", "right.control");
        KEY_ALIASES.put("lalt", "left.alt");
        KEY_ALIASES.put("alt", "left.alt");
        KEY_ALIASES.put("ralt", "right.alt");
        KEY_ALIASES.put("caps", "caps.lock");
        KEY_ALIASES.put("ins", "insert");
        KEY_ALIASES.put("pgup", "page.up");
        KEY_ALIASES.put("pgdn", "page.down");
        KEY_ALIASES.put("grave", "grave.accent");
        KEY_ALIASES.put("~", "grave.accent");
        KEY_ALIASES.put("-", "minus");
        KEY_ALIASES.put("=", "equal");
        KEY_ALIASES.put("[", "left.bracket");
        KEY_ALIASES.put("]", "right.bracket");
        KEY_ALIASES.put("\\", "backslash");
        KEY_ALIASES.put(";", "semicolon");
        KEY_ALIASES.put("'", "apostrophe");
        KEY_ALIASES.put(",", "comma");
        KEY_ALIASES.put(".", "period");
        KEY_ALIASES.put("/", "slash");
        for (int i = 0; i <= 9; i++) {
            KEY_ALIASES.put("num" + i, "keypad." + i);
        }
        KEY_ALIASES.put("num+", "keypad.add");
        KEY_ALIASES.put("num-", "keypad.subtract");
        KEY_ALIASES.put("num*", "keypad.multiply");
        KEY_ALIASES.put("num/", "keypad.divide");
    }

    private BindManager() {}

    public static int encodeMouse(int mouseButton) {
        return -(mouseButton + 1);
    }

    public static boolean isCodeDown(int code) {
        if (code == UNBOUND) return false;
        if (code > 0) return InputState.isKeyDown(code);
        int btn = -code - 1;
        return btn >= 2 && InputState.isMouseDown(btn);
    }

    public static String formatKey(int code) {
        if (code == UNBOUND) return "Нет";
        if (code < 0) {
            int btn = -code - 1;
            if (btn == InputConstants.MOUSE_BUTTON_MIDDLE) return "MMB";
            return "MB" + (btn + 1);
        }
        try {
            InputConstants.Key k = InputConstants.Type.KEYBOARD.getOrCreate(code);
            String name = k.getDisplayName().getString();
            if (name != null && !name.isBlank()) {
                return name.length() <= 7 ? name.toUpperCase(Locale.ROOT) : shortenKeyName(k.getName(), name);
            }
        } catch (Throwable ignored) {
        }
        return "K" + code;
    }

    private static String shortenKeyName(String transKey, String fallback) {
        if (transKey != null) {
            String low = transKey.toLowerCase(Locale.ROOT);
            if (low.endsWith("left.shift")) return "LSHIFT";
            if (low.endsWith("right.shift")) return "RSHIFT";
            if (low.endsWith("left.control")) return "LCTRL";
            if (low.endsWith("right.control")) return "RCTRL";
            if (low.endsWith("left.alt")) return "LALT";
            if (low.endsWith("right.alt")) return "RALT";
            if (low.endsWith("caps.lock")) return "CAPS";
            if (low.endsWith("page.up")) return "PGUP";
            if (low.endsWith("page.down")) return "PGDN";
            if (low.endsWith("insert")) return "INS";
            if (low.contains("keypad.")) return "NUM" + low.substring(low.indexOf("keypad.") + 7).toUpperCase(Locale.ROOT);
        }
        return fallback.length() > 8 ? fallback.substring(0, 8).toUpperCase(Locale.ROOT) : fallback.toUpperCase(Locale.ROOT);
    }

    public static int parseKey(String raw) {
        if (raw == null || raw.isBlank()) return Integer.MIN_VALUE;
        String low = raw.trim().toLowerCase(Locale.ROOT);
        if (low.equals("none") || low.equals("clear") || low.equals("del")
                || low.equals("delete") || low.equals("off") || low.equals("нет")) {
            return UNBOUND;
        }
        if (low.equals("mmb") || low.equals("mouse3") || low.equals("m3")) {
            return encodeMouse(InputConstants.MOUSE_BUTTON_MIDDLE);
        }
        if (low.equals("mb4") || low.equals("mouse4") || low.equals("m4")) {
            return encodeMouse(InputConstants.MOUSE_BUTTON_4);
        }
        if (low.equals("mb5") || low.equals("mouse5") || low.equals("m5")) {
            return encodeMouse(InputConstants.MOUSE_BUTTON_4 + 1);
        }
        if (low.equals("mb6") || low.equals("mouse6")) {
            return encodeMouse(5);
        }
        if (low.equals("mb7") || low.equals("mouse7")) {
            return encodeMouse(6);
        }
        if (low.equals("mb8") || low.equals("mouse8")) {
            return encodeMouse(InputConstants.MOUSE_BUTTON_8);
        }

        String mapped = KEY_ALIASES.getOrDefault(low, low.replace('_', '.'));
        String trans = mapped.startsWith("key.keyboard.") ? mapped : ("key.keyboard." + mapped);
        try {
            InputConstants.Key k = InputConstants.getKey(trans);
            if (k != null && !k.equals(InputConstants.UNKNOWN) && k.getValue() > 0) {
                return k.getValue();
            }
        } catch (Throwable ignored) {
        }
        return Integer.MIN_VALUE;
    }

    public static void setBindRaw(String id, int code) {
        if (id == null || id.isBlank()) return;
        String key = id.trim().toLowerCase(Locale.ROOT);
        ensureRegistry();
        if (!REGISTRY.containsKey(key)) return;
        if (code == UNBOUND) {
            BINDS.remove(key);
        } else {
            BINDS.put(key, code);
        }
    }

    public static void setBind(String id, int code) {
        setBindRaw(id, code);
        ModConfig.save();
    }

    public static int getBind(String id) {
        if (id == null) return UNBOUND;
        return BINDS.getOrDefault(id.toLowerCase(Locale.ROOT), UNBOUND);
    }

    public static Map<String, Integer> getAllBinds() {
        return Collections.unmodifiableMap(BINDS);
    }

    public static void setHoldModeRaw(String id, boolean hold) {
        if (id == null || id.isBlank()) return;
        String key = id.trim().toLowerCase(Locale.ROOT);
        ensureRegistry();
        if (!REGISTRY.containsKey(key)) return;
        if (hold) HOLD_BINDS.add(key);
        else HOLD_BINDS.remove(key);
    }

    public static void setHoldMode(String id, boolean hold) {
        setHoldModeRaw(id, hold);
        ModConfig.save();
    }

    public static boolean isHoldMode(String id) {
        if (id == null) return false;
        return HOLD_BINDS.contains(id.toLowerCase(Locale.ROOT));
    }

    public static java.util.Set<String> getAllHoldBinds() {
        return Collections.unmodifiableSet(HOLD_BINDS);
    }

    public static void clearAllBinds() {
        BINDS.clear();
        HOLD_BINDS.clear();
        ModConfig.save();
    }

    private static boolean isRiskyBlocked() {
        return ModConfig.antiMovedWronglyEnabled;
    }

    public static void ensureRegistry() {
        if (registryInitialized) return;
        registryInitialized = true;

        // Бой
        reg("killaura", "KillAura", () -> false, () -> ModConfig.auraEnabled, KillAura::toggle, true, false);
        reg("crystalaura", "CrystalAura", () -> false, () -> ModConfig.crystalAuraEnabled, CrystalAura::toggle, true, false);
        reg("surround", "Surround", () -> false, () -> ModConfig.surroundEnabled, Surround::toggle, true, false);
        reg("blocker", "Blocker", () -> false, () -> ModConfig.blockerEnabled, Blocker::toggle, true, false);
        reg("triggerbot", "TriggerBot", () -> false, () -> ModConfig.triggerBotEnabled, TriggerBot::toggle, true, false);
        reg("keepsprint", "KeepSprint", () -> false, () -> ModConfig.keepSprintEnabled, () -> {
            ModConfig.keepSprintEnabled = !ModConfig.keepSprintEnabled;
            if (!ModConfig.keepSprintEnabled) KeepSprint.reset();
        }, false, false);
        reg("nomisscooldown", "NoMissCooldown", () -> false, () -> ModConfig.noMissCooldownEnabled,
                () -> ModConfig.noMissCooldownEnabled = !ModConfig.noMissCooldownEnabled, false, false);
        reg("spearkill", "SpearKill", BindManager::isRiskyBlocked, () -> ModConfig.spearKillEnabled, SpearKill::toggle, true, false);
        reg("anchoraura", "AnchorAura", () -> false, () -> ModConfig.anchorAuraEnabled, AnchorAura::toggle, true, false);
        reg("autotrap", "AutoTrap", () -> false, () -> ModConfig.autoTrapEnabled,
                () -> ModConfig.autoTrapEnabled = !ModConfig.autoTrapEnabled, false, false);
        reg("selftrap", "SelfTrap", () -> false, () -> ModConfig.selfTrapEnabled,
                () -> ModConfig.selfTrapEnabled = !ModConfig.selfTrapEnabled, false, false);
        reg("holefiller", "HoleFiller", () -> false, () -> ModConfig.holeFillerEnabled,
                () -> ModConfig.holeFillerEnabled = !ModConfig.holeFillerEnabled, false, false);
        reg("antiphase", "AntiPhase", () -> false, () -> ModConfig.antiPhaseEnabled,
                () -> ModConfig.antiPhaseEnabled = !ModConfig.antiPhaseEnabled, false, false);
        reg("antipearl", "AntiPearl", () -> false, () -> ModConfig.antiPearlEnabled, () -> {
            ModConfig.antiPearlEnabled = !ModConfig.antiPearlEnabled;
            if (!ModConfig.antiPearlEnabled) TacticalTrap.reset();
        }, false, false);
        reg("autobow", "AutoBowRelease", () -> false, () -> ModConfig.autoBowReleaseEnabled, () -> {
            ModConfig.autoBowReleaseEnabled = !ModConfig.autoBowReleaseEnabled;
            if (!ModConfig.autoBowReleaseEnabled) AutoBowRelease.reset();
        }, false, false);
        reg("backtrack", "Backtrack", () -> false, () -> ModConfig.backtrackEnabled, () -> {
            ModConfig.backtrackEnabled = !ModConfig.backtrackEnabled;
            if (!ModConfig.backtrackEnabled) Backtrack.reset(true);
        }, false, false);
        reg("criticals", "Пакет-криты", () -> false, () -> ModConfig.packetCriticalsEnabled,
                () -> ModConfig.packetCriticalsEnabled = !ModConfig.packetCriticalsEnabled, false, false);
        reg("superkb", "Супер-откид", () -> false, () -> ModConfig.superKnockbackEnabled,
                () -> ModConfig.superKnockbackEnabled = !ModConfig.superKnockbackEnabled, false, false);
        reg("macesmash", "Удар булавой", BindManager::isRiskyBlocked, () -> ModConfig.maceSmashEnabled,
                () -> ModConfig.maceSmashEnabled = !ModConfig.maceSmashEnabled, false, false);
        reg("tphit", "TP-Hit", BindManager::isRiskyBlocked, () -> ModConfig.tpHitEnabled,
                () -> ModConfig.tpHitEnabled = !ModConfig.tpHitEnabled, false, false);
        reg("bowbomb", "Bow/Pearl Bomb", BindManager::isRiskyBlocked, () -> ModConfig.bowPearlBombEnabled,
                () -> ModConfig.bowPearlBombEnabled = !ModConfig.bowPearlBombEnabled, false, false);
        reg("shieldbreaker", "Ломатель щитов", () -> false, () -> ModConfig.shieldBreakerEnabled,
                () -> ModConfig.shieldBreakerEnabled = !ModConfig.shieldBreakerEnabled, false, false);
        reg("breachswap", "Свап на удар", () -> false, () -> ModConfig.breachSwapEnabled,
                () -> ModConfig.breachSwapEnabled = !ModConfig.breachSwapEnabled, false, false);
        reg("autolooting", "Авто-добыча", () -> false, () -> ModConfig.autoLootingEnabled,
                () -> ModConfig.autoLootingEnabled = !ModConfig.autoLootingEnabled, false, false);
        reg("blink", "Блинк (Blink)", BindManager::isRiskyBlocked, () -> BlinkState.active,
                () -> BlinkState.toggle(Minecraft.getInstance().player), true, false);

        // Элитры
        reg("autodeploy", "Автораскрытие", () -> false, () -> ModConfig.autoDeployEnabled,
                () -> ModConfig.autoDeployEnabled = !ModConfig.autoDeployEnabled, false, false);
        reg("autoelytraswap", "Авто-броня", () -> false, () -> ModConfig.autoElytraSwapEnabled,
                () -> ModConfig.autoElytraSwapEnabled = !ModConfig.autoElytraSwapEnabled, false, false);
        reg("elytrareplace", "Замена элитр", () -> false, () -> ModConfig.elytraReplaceEnabled, () -> {
            ModConfig.elytraReplaceEnabled = !ModConfig.elytraReplaceEnabled;
            if (!ModConfig.elytraReplaceEnabled) ElytraReplace.reset();
        }, false, false);
        reg("autoboost", "Авто-ракета", () -> false, () -> ModConfig.autoBoostEnabled,
                () -> ModConfig.autoBoostEnabled = !ModConfig.autoBoostEnabled, false, false);
        reg("pitch40", "Pitch40", () -> false, () -> ModConfig.elytraPitchEnabled,
                () -> ModConfig.elytraPitchEnabled = !ModConfig.elytraPitchEnabled, false, false);
        reg("fireworkspeed", "Ракеты", () -> false, () -> ModConfig.uncapFireworkSpeed,
                () -> ModConfig.uncapFireworkSpeed = !ModConfig.uncapFireworkSpeed, false, false);
        reg("fireworkhyper", "Firework Hyper", () -> false, () -> ModConfig.fireworkHyperEnabled,
                FireworkHyperSpeed::toggle, true, false);
        reg("rocketextender", "RocketExtender", BindManager::isRiskyBlocked, () -> ModConfig.rocketExtenderEnabled, RocketExtender::toggle, true, false);
        reg("elytrarecast", "ElytraRecast", () -> false, () -> ModConfig.elytraRecastEnabled,
                () -> ModConfig.elytraRecastEnabled = !ModConfig.elytraRecastEnabled, false, false);
        reg("nokinetic", "Анти-удар стен", () -> false, () -> ModConfig.noKineticDamageEnabled,
                () -> ModConfig.noKineticDamageEnabled = !ModConfig.noKineticDamageEnabled, false, false);
        reg("elytrabounce", "Элитры-прыжки", () -> false, () -> ModConfig.elytraBounceEnabled,
                () -> ModConfig.elytraBounceEnabled = !ModConfig.elytraBounceEnabled, false, false);
        reg("lavaspoof", "Взлёт в лаве", BindManager::isRiskyBlocked, () -> ModConfig.lavaSpoofEnabled,
                () -> ModConfig.lavaSpoofEnabled = !ModConfig.lavaSpoofEnabled, false, false);
        reg("surfacetakeoff", "С воды/лавы", BindManager::isRiskyBlocked, () -> ModConfig.surfaceTakeoffEnabled,
                () -> ModConfig.surfaceTakeoffEnabled = !ModConfig.surfaceTakeoffEnabled, false, false);
        reg("airbrake", "Тормоз (Shift)", BindManager::isRiskyBlocked, () -> ModConfig.airBrakeEnabled,
                () -> ModConfig.airBrakeEnabled = !ModConfig.airBrakeEnabled, false, false);
        reg("elytracontrol", "Контроль полёта", BindManager::isRiskyBlocked, () -> ModConfig.elytraControlEnabled,
                () -> ModConfig.elytraControlEnabled = !ModConfig.elytraControlEnabled, false, false);

        // Движение
        reg("alwayssprint", "Всегда спринт", () -> false, () -> ModConfig.alwaysSprintEnabled,
                () -> ModConfig.alwaysSprintEnabled = !ModConfig.alwaysSprintEnabled, false, false);
        reg("nojumpdelay", "Прыжок без кд", () -> false, () -> ModConfig.noJumpDelayEnabled,
                () -> ModConfig.noJumpDelayEnabled = !ModConfig.noJumpDelayEnabled, false, false);
        reg("safewalk", "SafeWalk", () -> false, () -> ModConfig.safeWalkEnabled,
                () -> ModConfig.safeWalkEnabled = !ModConfig.safeWalkEnabled, false, false);
        reg("grimscaffold", "GrimScaffold", () -> false, () -> ModConfig.grimScaffoldEnabled,
                () -> ModConfig.grimScaffoldEnabled = !ModConfig.grimScaffoldEnabled, false, false);
        reg("grimairplace", "GrimAirPlace", () -> false, () -> ModConfig.grimAirPlaceEnabled,
                () -> ModConfig.grimAirPlaceEnabled = !ModConfig.grimAirPlaceEnabled, false, false);
        reg("snaptap", "SnapTap (SOCD)", () -> false, () -> ModConfig.snapTapEnabled, () -> {
            ModConfig.snapTapEnabled = !ModConfig.snapTapEnabled;
            if (!ModConfig.snapTapEnabled) SnapTap.reset();
        }, false, false);
        reg("windhop", "WindHop", () -> false, () -> ModConfig.windHopEnabled, AutoWindCharge::toggle, true, false);
        reg("holesnap", "HoleSnap", BindManager::isRiskyBlocked, () -> ModConfig.holeSnapEnabled, HoleSnap::toggle, true, false);
        reg("guimove", "Gui Move", () -> false, () -> ModConfig.guiMoveEnabled,
                () -> ModConfig.guiMoveEnabled = !ModConfig.guiMoveEnabled, false, false);
        reg("step", "Авто-шаг (Step)", BindManager::isRiskyBlocked, () -> ModConfig.stepEnabled,
                () -> ModConfig.stepEnabled = !ModConfig.stepEnabled, false, false);
        reg("highjump", "Высокий прыжок", BindManager::isRiskyBlocked, () -> ModConfig.highJumpEnabled,
                () -> ModConfig.highJumpEnabled = !ModConfig.highJumpEnabled, false, false);
        reg("fastsneak", "Быстр. присед", BindManager::isRiskyBlocked, () -> ModConfig.fastSneakEnabled,
                () -> ModConfig.fastSneakEnabled = !ModConfig.fastSneakEnabled, false, false);
        reg("fastclimb", "Быстр. лестницы", BindManager::isRiskyBlocked, () -> ModConfig.fastClimbEnabled,
                () -> ModConfig.fastClimbEnabled = !ModConfig.fastClimbEnabled, false, false);
        reg("airstrafe", "Контр. воздуха", BindManager::isRiskyBlocked, () -> ModConfig.airStrafeEnabled,
                () -> ModConfig.airStrafeEnabled = !ModConfig.airStrafeEnabled, false, false);
        reg("spider", "Паук (стены)", BindManager::isRiskyBlocked, () -> ModConfig.spiderEnabled,
                () -> ModConfig.spiderEnabled = !ModConfig.spiderEnabled, false, false);
        reg("reversestep", "Быстр. спуск", BindManager::isRiskyBlocked, () -> ModConfig.reverseStepEnabled,
                () -> ModConfig.reverseStepEnabled = !ModConfig.reverseStepEnabled, false, false);
        reg("airfreeze", "Air Freeze", BindManager::isRiskyBlocked, () -> AirFreezeState.active,
                () -> AirFreezeState.toggle(Minecraft.getInstance().player), true, false);

        // Вода
        reg("fastswim", "Быстр. плавание", () -> false, () -> ModConfig.autoFastSwimEnabled,
                () -> ModConfig.autoFastSwimEnabled = !ModConfig.autoFastSwimEnabled, false, false);
        reg("fastsink", "Быстр. погруж.", BindManager::isRiskyBlocked, () -> ModConfig.fastSinkEnabled,
                () -> ModConfig.fastSinkEnabled = !ModConfig.fastSinkEnabled, false, false);
        reg("jesus", "Ходьба по воде", BindManager::isRiskyBlocked, () -> ModConfig.jesusEnabled,
                () -> ModConfig.jesusEnabled = !ModConfig.jesusEnabled, false, false);
        reg("nofluidpush", "Нет течения", BindManager::isRiskyBlocked, () -> ModConfig.noFluidPushEnabled,
                () -> ModConfig.noFluidPushEnabled = !ModConfig.noFluidPushEnabled, false, false);
        reg("fluidspeed", "Скор. жидкостей", BindManager::isRiskyBlocked, () -> ModConfig.fluidSpeedEnabled,
                () -> ModConfig.fluidSpeedEnabled = !ModConfig.fluidSpeedEnabled, false, false);
        reg("waterdip", "Тягун на суше", BindManager::isRiskyBlocked, () -> ModConfig.waterDipRiptideEnabled,
                () -> ModConfig.waterDipRiptideEnabled = !ModConfig.waterDipRiptideEnabled, false, false);

        // Защита
        reg("autototem", "AutoTotem", () -> false, () -> ModConfig.autoTotemEnabled,
                () -> ModConfig.autoTotemEnabled = !ModConfig.autoTotemEnabled, false, false);
        reg("autoarmor", "AutoArmor", () -> false, () -> ModConfig.autoArmorEnabled, () -> {
            ModConfig.autoArmorEnabled = !ModConfig.autoArmorEnabled;
            if (!ModConfig.autoArmorEnabled) AutoArmor.reset();
        }, false, false);
        reg("totempop", "Учёт тотемов", () -> false, () -> ModConfig.totemPopTrackerEnabled,
                () -> ModConfig.totemPopTrackerEnabled = !ModConfig.totemPopTrackerEnabled, false, false);
        reg("autoeat", "AutoEat", () -> false, () -> ModConfig.autoEatEnabled, () -> {
            ModConfig.autoEatEnabled = !ModConfig.autoEatEnabled;
            if (!ModConfig.autoEatEnabled) AutoEat.reset();
        }, false, false);
        reg("autolog", "AutoLog", () -> false, () -> ModConfig.autoLogEnabled,
                () -> ModConfig.autoLogEnabled = !ModConfig.autoLogEnabled, false, false);
        reg("velocity", "Анти-откид.", () -> false, () -> ModConfig.antiVelocityEnabled,
                () -> ModConfig.antiVelocityEnabled = !ModConfig.antiVelocityEnabled, false, false);
        reg("noslow", "NoSlow", () -> false, () -> ModConfig.noSlowEnabled,
                () -> ModConfig.noSlowEnabled = !ModConfig.noSlowEnabled, false, false);
        reg("norotate", "NoRotate", () -> false, () -> ModConfig.noRotateEnabled,
                () -> ModConfig.noRotateEnabled = !ModConfig.noRotateEnabled, false, false);
        reg("noserverslot", "NoServerSlot", () -> false, () -> ModConfig.noServerSlotEnabled,
                () -> ModConfig.noServerSlotEnabled = !ModConfig.noServerSlotEnabled, false, false);
        reg("packetlimiter", "PacketLimiter", () -> false, () -> ModConfig.packetLimiterEnabled, () -> {
            ModConfig.packetLimiterEnabled = !ModConfig.packetLimiterEnabled;
            if (!ModConfig.packetLimiterEnabled) PacketRateLimiter.reset();
        }, false, false);
        reg("visualrange", "Радар игроков", () -> false, () -> ModConfig.visualRangeNotifierEnabled,
                () -> ModConfig.visualRangeNotifierEnabled = !ModConfig.visualRangeNotifierEnabled, false, false);
        reg("friendprotect", "Защита друзей", () -> false, () -> ModConfig.friendProtectEnabled,
                () -> ModConfig.friendProtectEnabled = !ModConfig.friendProtectEnabled, false, false);
        reg("nohunger", "Нет голода", () -> false, () -> ModConfig.noHungerEnabled,
                () -> ModConfig.noHungerEnabled = !ModConfig.noHungerEnabled, false, false);
        reg("nocollision", "Нет коллизии", () -> false, () -> ModConfig.noCollisionEnabled,
                () -> ModConfig.noCollisionEnabled = !ModConfig.noCollisionEnabled, false, false);
        reg("nofall", "Без ур. падения", () -> false, () -> ModConfig.noFallEnabled,
                () -> ModConfig.noFallEnabled = !ModConfig.noFallEnabled, false, false);
        reg("noslip", "Нет скольжения", () -> false, () -> ModConfig.noSlipEnabled,
                () -> ModConfig.noSlipEnabled = !ModConfig.noSlipEnabled, false, false);

        // Прочее
        reg("speedmine", "SpeedMine", () -> false, () -> ModConfig.speedMineEnabled, () -> {
            ModConfig.speedMineEnabled = !ModConfig.speedMineEnabled;
            if (!ModConfig.speedMineEnabled) SpeedMine.reset();
        }, false, false);
        reg("automine", "AutoMine", () -> false, () -> ModConfig.autoMineEnabled, AutoMine::toggle, true, false);
        reg("ghostblockfixer", "GhostBlockFixer", () -> false, () -> ModConfig.ghostBlockFixerEnabled, () -> {
            ModConfig.ghostBlockFixerEnabled = !ModConfig.ghostBlockFixerEnabled;
            if (!ModConfig.ghostBlockFixerEnabled) GhostBlockFixer.reset();
        }, false, false);
        reg("autoxp", "AutoXP", () -> false, () -> ModConfig.autoXpEnabled, AutoXP::toggle, true, false);
        reg("replenish", "Replenish", () -> false, () -> ModConfig.replenishEnabled, () -> {
            ModConfig.replenishEnabled = !ModConfig.replenishEnabled;
            if (!ModConfig.replenishEnabled) Replenish.reset();
        }, false, false);
        reg("autotool", "AutoTool", () -> false, () -> ModConfig.autoToolEnabled, () -> {
            ModConfig.autoToolEnabled = !ModConfig.autoToolEnabled;
            if (!ModConfig.autoToolEnabled) ToolHelper.reset();
        }, false, false);
        reg("toolsaver", "ToolSaver", () -> false, () -> ModConfig.toolSaverEnabled,
                () -> ModConfig.toolSaverEnabled = !ModConfig.toolSaverEnabled, false, false);
        reg("invresync", "InvResync", () -> false, () -> ModConfig.invResyncEnabled,
                () -> ModConfig.invResyncEnabled = !ModConfig.invResyncEnabled, false, false);
        reg("clutch", "Clutch (MLG)", () -> false, () -> ModConfig.clutchEnabled,
                () -> ModConfig.clutchEnabled = !ModConfig.clutchEnabled, false, false);
        reg("choruscontrol", "ChorusControl", () -> false, () -> ModConfig.chorusControlEnabled, () -> {
            ModConfig.chorusControlEnabled = !ModConfig.chorusControlEnabled;
            if (!ModConfig.chorusControlEnabled) UtilityModules.releaseChorus(true);
        }, false, false);
        reg("avoid", "Avoid", () -> false, () -> ModConfig.avoidEnabled,
                () -> ModConfig.avoidEnabled = !ModConfig.avoidEnabled, false, false);
        reg("antilevitation", "AntiLevitation", () -> false, () -> ModConfig.antiLevitationEnabled,
                () -> ModConfig.antiLevitationEnabled = !ModConfig.antiLevitationEnabled, false, false);
        reg("nopacketkick", "NoPacketKick", () -> false, () -> ModConfig.noPacketKickEnabled,
                () -> ModConfig.noPacketKickEnabled = !ModConfig.noPacketKickEnabled, false, false);
        reg("lockslots", "LockSlots", () -> false, () -> ModConfig.lockSlotsEnabled,
                () -> ModConfig.lockSlotsEnabled = !ModConfig.lockSlotsEnabled, false, false);
        reg("fastplace", "FastPlace", () -> false, () -> ModConfig.fastPlaceEnabled,
                () -> ModConfig.fastPlaceEnabled = !ModConfig.fastPlaceEnabled, false, false);
        reg("nobreakdelay", "NoBreakDelay", () -> false, () -> ModConfig.noBreakDelayEnabled,
                () -> ModConfig.noBreakDelayEnabled = !ModConfig.noBreakDelayEnabled, false, false);
        reg("middleclick", "Средн. клик", () -> false, () -> ModConfig.middleClickExtraEnabled,
                () -> ModConfig.middleClickExtraEnabled = !ModConfig.middleClickExtraEnabled, false, false);
        reg("xcarry", "XCarry", () -> false, () -> ModConfig.xCarryEnabled,
                () -> ModConfig.xCarryEnabled = !ModConfig.xCarryEnabled, false, false);
        reg("bedrockbreaker", "Ломатель бедрока", () -> false, BedrockBreaker::isActive, () -> {
            LocalPlayer lp = Minecraft.getInstance().player;
            if (lp == null) return;
            if (BedrockBreaker.isActive()) {
                BedrockBreaker.reset();
                ChatCommands.sendChat("§b[VVVariousTweaks] §7Ломатель бедрока остановлен.");
            } else {
                BedrockBreaker.tryStart(lp);
            }
        }, true, true);
        reg("pearlphase", "Авто-фаза", () -> false, () -> false, () -> {
            LocalPlayer lp = Minecraft.getInstance().player;
            if (lp != null && !MovementFeatures.performPearlPhase(lp)) {
                ChatCommands.sendChat("§b[VVVariousTweaks] §cНет эндер-жемчуга в инвентаре.");
            }
        }, true, true);
        reg("globalevents", "Радар событий", () -> false, () -> ModConfig.globalEventsEnabled,
                () -> ModConfig.globalEventsEnabled = !ModConfig.globalEventsEnabled, false, false);
        reg("portalgui", "GUI в портале", () -> false, () -> ModConfig.portalGuiEnabled,
                () -> ModConfig.portalGuiEnabled = !ModConfig.portalGuiEnabled, false, false);
        reg("horsejump", "Прыжок лошади", () -> false, () -> ModConfig.maxHorseJumpEnabled,
                () -> ModConfig.maxHorseJumpEnabled = !ModConfig.maxHorseJumpEnabled, false, false);
        reg("entityspeed", "Скор. транспорта", BindManager::isRiskyBlocked, () -> ModConfig.entitySpeedEnabled,
                () -> ModConfig.entitySpeedEnabled = !ModConfig.entitySpeedEnabled, false, false);
        reg("entitystep", "Шаг транспорта", BindManager::isRiskyBlocked, () -> ModConfig.entityStepEnabled,
                () -> ModConfig.entityStepEnabled = !ModConfig.entityStepEnabled, false, false);
        reg("boatfly", "Полёт на лодке", BindManager::isRiskyBlocked, () -> ModConfig.boatFlyEnabled,
                () -> ModConfig.boatFlyEnabled = !ModConfig.boatFlyEnabled, false, false);
        reg("striderfly", "Strider/Pig Fly", () -> false, () -> ModConfig.striderPigFlyEnabled,
                StriderPigFly::toggle, true, false);
    }

    private static void reg(
            String id, String displayName, BooleanSupplier blocked, BooleanSupplier state,
            Runnable toggle, boolean selfAnnounces, boolean oneShot
    ) {
        REGISTRY.put(id, new ModuleBind(id, displayName, blocked, state, toggle, selfAnnounces, oneShot));
    }

    public static ModuleBind findModule(String query) {
        ensureRegistry();
        if (query == null || query.isBlank()) return null;
        String q = query.trim().toLowerCase(Locale.ROOT);
        ModuleBind exact = REGISTRY.get(q);
        if (exact != null) return exact;
        for (ModuleBind mb : REGISTRY.values()) {
            if (mb.displayName.toLowerCase(Locale.ROOT).equals(q)) return mb;
        }
        ModuleBind partial = null;
        for (ModuleBind mb : REGISTRY.values()) {
            if (mb.id.contains(q) || mb.displayName.toLowerCase(Locale.ROOT).contains(q)) {
                if (partial != null) return null; // неоднозначное совпадение
                partial = mb;
            }
        }
        return partial;
    }

    public static List<ModuleBind> getAllModules() {
        ensureRegistry();
        return new ArrayList<>(REGISTRY.values());
    }

    public static List<ModuleBind> getBoundModules() {
        ensureRegistry();
        List<ModuleBind> res = new ArrayList<>();
        for (ModuleBind mb : REGISTRY.values()) {
            if (getBind(mb.id) != UNBOUND) {
                res.add(mb);
            }
        }
        return res;
    }

    public static void tick(LocalPlayer player, boolean screenOpen) {
        ensureRegistry();
        if (BINDS.isEmpty()) {
            return;
        }
        if (screenOpen || player == null || !player.isAlive()) {
            // Синхронизируем состояние и корректно отпускаем активные Hold-бинды, если клавишу отпустили в GUI/чате
            for (Map.Entry<String, Integer> entry : BINDS.entrySet()) {
                int code = entry.getValue();
                boolean now = isCodeDown(code);
                boolean was = Boolean.TRUE.equals(INGAME_WAS_DOWN.put(code, now));
                if (was && !now && player != null && player.isAlive() && isHoldMode(entry.getKey())) {
                    ModuleBind mb = REGISTRY.get(entry.getKey());
                    if (mb != null && !mb.oneShot && mb.state.getAsBoolean()) {
                        mb.toggle.run();
                    }
                }
            }
            return;
        }

        // Собираем уникальные коды: фиксируем и нажатие (rising), и отпускание (falling) для Hold-режима
        Map<Integer, Boolean> pressedNow = new HashMap<>();
        Map<Integer, Boolean> releasedNow = new HashMap<>();
        for (int code : BINDS.values()) {
            if (code == UNBOUND || pressedNow.containsKey(code)) continue;
            boolean now = isCodeDown(code);
            boolean was = Boolean.TRUE.equals(INGAME_WAS_DOWN.put(code, now));
            pressedNow.put(code, now && !was);
            releasedNow.put(code, !now && was);
        }

        for (Map.Entry<String, Integer> entry : BINDS.entrySet()) {
            String modId = entry.getKey();
            int code = entry.getValue();
            boolean pressed = Boolean.TRUE.equals(pressedNow.get(code));
            boolean released = Boolean.TRUE.equals(releasedNow.get(code));
            if (!pressed && !released) continue;

            ModuleBind mb = REGISTRY.get(modId);
            if (mb == null) continue;
            boolean hold = !mb.oneShot && isHoldMode(modId);

            if (hold) {
                boolean active = mb.state.getAsBoolean();
                if (pressed && !active) {
                    if (mb.blocked.getAsBoolean()) {
                        ChatCommands.sendChat("§b[VVVariousTweaks] §c" + mb.displayName + " заблокирован режимом защиты.");
                        continue;
                    }
                    mb.toggle.run();
                } else if (released && active) {
                    mb.toggle.run();
                }
                continue;
            }

            if (!pressed) continue;
            if (mb.blocked.getAsBoolean()) {
                ChatCommands.sendChat("§b[VVVariousTweaks] §c" + mb.displayName + " заблокирован режимом защиты.");
                continue;
            }
            mb.toggle.run();
            if (!mb.oneShot) {
                ModConfig.save();
            }
            if (!mb.selfAnnounces) {
                boolean active = mb.state.getAsBoolean();
                ChatCommands.sendChat("§b[VVVariousTweaks] §f" + mb.displayName + ": " + (active ? "§aВКЛ" : "§7ВЫКЛ"));
            }
        }
    }

    public static final class ModuleBind {
        public final String id;
        public final String displayName;
        public final BooleanSupplier blocked;
        public final BooleanSupplier state;
        public final Runnable toggle;
        public final boolean selfAnnounces;
        public final boolean oneShot;

        ModuleBind(String id, String displayName, BooleanSupplier blocked, BooleanSupplier state,
                   Runnable toggle, boolean selfAnnounces, boolean oneShot) {
            this.id = id;
            this.displayName = displayName;
            this.blocked = blocked;
            this.state = state;
            this.toggle = toggle;
            this.selfAnnounces = selfAnnounces;
            this.oneShot = oneShot;
        }
    }
}
