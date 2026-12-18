package org.lavaelytraunfix.core;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lavaelytraunfix.AirFreezeState;
import org.lavaelytraunfix.AutoArmor;
import org.lavaelytraunfix.AutoEat;
import org.lavaelytraunfix.AutoXP;
import org.lavaelytraunfix.ElytraRecast;
import org.lavaelytraunfix.ElytraReplace;
import org.lavaelytraunfix.Replenish;
import org.lavaelytraunfix.ToolHelper;
import org.lavaelytraunfix.Backtrack;
import org.lavaelytraunfix.BedrockBreaker;
import org.lavaelytraunfix.BlinkState;
import org.lavaelytraunfix.CrystalAura;
import org.lavaelytraunfix.FireworkHyperSpeed;
import org.lavaelytraunfix.GhostBlockFixer;
import org.lavaelytraunfix.GrimModules;
import org.lavaelytraunfix.KillAura;
import org.lavaelytraunfix.LavaSpoofState;
import org.lavaelytraunfix.ModConfig;
import org.lavaelytraunfix.NamiModules;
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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * Менеджер пользовательских профилей VVVariousTweaks.
 * Сохраняет и загружает состояние всех включённых модулей и их настроек в отдельные файлы
 * (не затрагивая список друзей и назначенные бинды).
 */
public final class ProfileManager {
    private static final Path PROFILES_DIR =
            FabricLoader.getInstance().getConfigDir().resolve("vvvarioustweaks_prep_profiles");

    private ProfileManager() {}

    public static String sanitizeName(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < trimmed.length() && sb.length() < 24; i++) {
            char c = trimmed.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == ' ') {
                sb.append(c == ' ' ? '_' : c);
            }
        }
        return sb.toString();
    }

    public static List<String> listProfiles() {
        if (!Files.isDirectory(PROFILES_DIR)) {
            return Collections.emptyList();
        }
        List<String> list = new ArrayList<>();
        try (Stream<Path> stream = Files.list(PROFILES_DIR)) {
            stream.forEach(path -> {
                String fn = path.getFileName().toString();
                if (Files.isRegularFile(path) && fn.endsWith(".properties") && fn.length() > 11) {
                    list.add(fn.substring(0, fn.length() - 11));
                }
            });
        } catch (IOException ignored) {
        }
        Collections.sort(list, String.CASE_INSENSITIVE_ORDER);
        return list;
    }

    public static boolean exists(String rawName) {
        String name = sanitizeName(rawName);
        if (name.isEmpty()) return false;
        return Files.isRegularFile(PROFILES_DIR.resolve(name + ".properties"));
    }

    public static String saveProfile(String rawName) {
        String name = sanitizeName(rawName);
        if (name.isEmpty()) {
            return null;
        }
        Properties p = new Properties();
        ModConfig.writeFeatureSettings(p);
        try {
            Files.createDirectories(PROFILES_DIR);
            Path target = PROFILES_DIR.resolve(name + ".properties");
            try (OutputStream out = Files.newOutputStream(target)) {
                p.store(out, "VVVariousTweaks Profile: " + name);
            }
            ModConfig.activeProfileName = name;
            ModConfig.save();
            return name;
        } catch (IOException ignored) {
            return null;
        }
    }

    public static String loadProfile(String rawName) {
        String name = sanitizeName(rawName);
        if (name.isEmpty()) {
            return null;
        }
        Path target = PROFILES_DIR.resolve(name + ".properties");
        if (!Files.isRegularFile(target)) {
            // Поиск без учёта регистра
            for (String existing : listProfiles()) {
                if (existing.equalsIgnoreCase(name)) {
                    name = existing;
                    target = PROFILES_DIR.resolve(name + ".properties");
                    break;
                }
            }
            if (!Files.isRegularFile(target)) {
                return null;
            }
        }

        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(target)) {
            p.load(in);
        } catch (IOException ignored) {
            return null;
        }

        // Аккуратно сбрасываем транзиентные состояния до применения нового профиля
        LocalPlayer player = Minecraft.getInstance().player;
        if (BlinkState.active) BlinkState.flush(player);
        AirFreezeState.disable();
        BedrockBreaker.reset();
        LavaSpoofState.reset();
        KillAura.reset();
        CrystalAura.reset();
        Surround.reset();
        Blocker.reset();
        SpeedMine.reset();
        AutoMine.reset();
        TriggerBot.reset();
        KeepSprint.reset();
        SpearKill.reset();
        StriderPigFly.reset();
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
        InventoryActionManager.reset();
        GhostBlockFixer.reset();
        GrimModules.reset();
        NamiModules.reset();
        RotationManager.reset();
        SprintController.reset();
        SlotManager.reset();
        Backtrack.reset(true);
        SnapTap.reset();
        PostRotationExecutor.reset();
        SetbackTracker.reset();

        ModConfig.readFeatureSettings(p);
        ModConfig.activeProfileName = name;
        ModConfig.save();
        return name;
    }

    public static boolean deleteProfile(String rawName) {
        String name = sanitizeName(rawName);
        if (name.isEmpty()) {
            return false;
        }
        Path target = PROFILES_DIR.resolve(name + ".properties");
        if (!Files.isRegularFile(target)) {
            for (String existing : listProfiles()) {
                if (existing.equalsIgnoreCase(name)) {
                    name = existing;
                    target = PROFILES_DIR.resolve(name + ".properties");
                    break;
                }
            }
        }
        try {
            if (Files.deleteIfExists(target)) {
                if (name.equalsIgnoreCase(ModConfig.activeProfileName)) {
                    ModConfig.activeProfileName = "";
                    ModConfig.save();
                }
                return true;
            }
        } catch (IOException ignored) {
        }
        return false;
    }
}
