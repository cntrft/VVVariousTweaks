package org.lavaelytraunfix;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.lavaelytraunfix.core.BindManager;
import org.lavaelytraunfix.core.InventoryActionManager;
import org.lavaelytraunfix.core.ProfileManager;
import org.lavaelytraunfix.core.TickManager;
import org.lavaelytraunfix.core.TotemPopManager;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class ChatCommands {
    private static boolean chatLookupDone = false;
    private static boolean overlayLookupDone = false;
    private static Consumer<Component> chatSender = null;
    private static Consumer<Component> overlaySender = null;

    private static final String[] ALL_COMMANDS = {
            ".vt", ".help", ".safe", ".off", ".friend", ".bind", ".binds", ".profile",
            ".aura", ".ca", ".surround", ".blocker", ".am", ".sm", ".trigger", ".ks",
            ".spear", ".anchor", ".holesnap", ".windhop", ".rocket", ".fwh", ".fireworkhyper", ".striderfly", ".sf",
            ".bt", ".snaptap", ".xp", ".resync", ".tps", ".pops",
            ".blink", ".freeze", ".bb", ".phase", ".vclip", ".hclip", ".speed", ".lock", ".movefix"
    };

    private ChatCommands() {}

    /**
     * Живые автоподсказки для CommandSuggestionsMixin (Tab-дополнение всех "." команд).
     */
    public static CompletableFuture<Suggestions> complete(String fullInput, int cursor) {
        if (fullInput == null || !fullInput.startsWith(".")) {
            return Suggestions.empty();
        }
        int safeCursor = Math.max(0, Math.min(cursor, fullInput.length()));
        String prefixToCursor = fullInput.substring(0, safeCursor);

        int lastSpace = prefixToCursor.lastIndexOf(' ');
        if (lastSpace < 0) {
            SuggestionsBuilder builder = new SuggestionsBuilder(prefixToCursor, 0);
            String typed = prefixToCursor.toLowerCase(Locale.ROOT);
            for (String cmd : ALL_COMMANDS) {
                if (cmd.startsWith(typed)) {
                    builder.suggest(cmd);
                }
            }
            return builder.buildFuture();
        }

        String[] parts = prefixToCursor.split("\\s+", -1);
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        String currentToken = parts[parts.length - 1].toLowerCase(Locale.ROOT);
        int argStart = lastSpace + 1;
        SuggestionsBuilder builder = new SuggestionsBuilder(prefixToCursor, argStart);

        if (parts.length == 2) {
            switch (cmd) {
                case ".friend", ".f" -> suggestFiltered(builder, currentToken, "add", "remove", "list", "clear");
                case ".profile", ".cfg", ".config" -> suggestFiltered(builder, currentToken, "save", "load", "del", "list");
                case ".vclip" -> suggestFiltered(builder, currentToken, "up", "down", "5", "-5");
                case ".hclip", ".dash" -> suggestFiltered(builder, currentToken, "3", "5", "10");
                case ".speed" -> suggestFiltered(builder, currentToken, "33", "50", "80", "max");
                case ".movefix" -> suggestFiltered(builder, currentToken, "silent", "strict", "off");
                case ".bind", ".vt", ".mv" -> {
                    for (BindManager.ModuleBind mb : BindManager.getAllModules()) {
                        if (mb.id.startsWith(currentToken)) {
                            builder.suggest(mb.id);
                        }
                    }
                }
                default -> {}
            }
        } else if (parts.length == 3) {
            String sub = parts[1].toLowerCase(Locale.ROOT);
            if ((cmd.equals(".profile") || cmd.equals(".cfg") || cmd.equals(".config"))
                    && (sub.equals("load") || sub.equals("del") || sub.equals("delete"))) {
                for (String p : ProfileManager.listProfiles()) {
                    if (p.toLowerCase(Locale.ROOT).startsWith(currentToken)) {
                        builder.suggest(p);
                    }
                }
            } else if ((cmd.equals(".friend") || cmd.equals(".f")) && (sub.equals("remove") || sub.equals("del"))) {
                for (String f : ModConfig.getFriends()) {
                    if (f.toLowerCase(Locale.ROOT).startsWith(currentToken)) {
                        builder.suggest(f);
                    }
                }
            } else if (cmd.equals(".bind")) {
                suggestFiltered(builder, currentToken, "none", "r", "f", "v", "x", "c", "g", "mb4", "mb5");
            }
        }
        return builder.buildFuture();
    }

    private static void suggestFiltered(SuggestionsBuilder builder, String typed, String... options) {
        for (String opt : options) {
            if (opt.startsWith(typed)) {
                builder.suggest(opt);
            }
        }
    }

    public static boolean handle(String rawMessage) {
        if (rawMessage == null || !rawMessage.startsWith(".")) {
            return false;
        }

        String trimmed = rawMessage.trim();
        String[] parts = trimmed.split("\\s+");
        String cmd = parts[0].toLowerCase(Locale.ROOT);

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }

        switch (cmd) {
            case ".vt", ".mv" -> {
                var module = parts.length == 2 ? BindManager.findModule(parts[1]) : null;
                if (module == null || !module.id.equalsIgnoreCase(parts[1])) {
                    feedback("Использование: .vt <id модуля>. Введите .vt и пробел для подсказок.");
                } else if (module.blocked.getAsBoolean()) {
                    feedback(module.displayName + " заблокирован режимом защиты.");
                } else {
                    module.toggle.run();
                    if (!module.oneShot) ModConfig.save();
                    if (!module.selfAnnounces) feedback(module.displayName + (module.oneShot ? "" :
                            module.state.getAsBoolean() ? " ВКЛ" : " ВЫКЛ"));
                }
                return true;
            }
            case ".movefix" -> {
                if (parts.length > 1) {
                    switch (parts[1].toLowerCase(Locale.ROOT)) {
                        case "silent", "strict" -> {
                            ModConfig.moveFixEnabled = true;
                            ModConfig.moveFixMode = parts[1].equalsIgnoreCase("strict") ? 1 : 0;
                        }
                        case "off" -> ModConfig.moveFixEnabled = false;
                        default -> {
                            feedback("Использование: .movefix <silent | strict | off>");
                            return true;
                        }
                    }
                    ModConfig.save();
                }
                feedback("MoveFix: " + (!ModConfig.moveFixEnabled ? "ВЫКЛ" : ModConfig.moveFixMode == 0 ? "Silent" : "Strict"));
                return true;
            }

            case ".safe" -> {
                ModConfig.antiMovedWronglyEnabled = !ModConfig.antiMovedWronglyEnabled;
                if (ModConfig.antiMovedWronglyEnabled) {
                    if (BlinkState.active) {
                        BlinkState.flush(player);
                    }
                    AirFreezeState.disable();
                    BedrockBreaker.reset();
                    ModConfig.enforceAntiMovedWrongly();
                    LavaSpoofState.reset();
                }
                ModConfig.save();
                feedback("Режим «Без moved wrongly»: " + (ModConfig.antiMovedWronglyEnabled ? "§aВКЛ" : "§7ВЫКЛ"));
                return true;
            }

            case ".off" -> {
                if (BlinkState.active) {
                    BlinkState.flush(player);
                }
                AirFreezeState.disable();
                BedrockBreaker.reset();
                ModConfig.disableAll();
                ModConfig.save();
                feedback("Все функции выключены.");
                return true;
            }

            case ".blink" -> {
                BlinkState.toggle(player);
                return true;
            }

            case ".freeze", ".airfreeze" -> {
                AirFreezeState.toggle(player);
                return true;
            }

            case ".bb", ".bedrock" -> {
                BedrockBreaker.tryStart(player);
                return true;
            }

            case ".aura", ".ka", ".killaura" -> {
                KillAura.toggle();
                return true;
            }

            case ".ca", ".crystal", ".crystalaura" -> {
                CrystalAura.toggle();
                return true;
            }

            case ".surround", ".feettrap" -> {
                Surround.toggle();
                return true;
            }

            case ".blocker" -> {
                Blocker.toggle();
                return true;
            }

            case ".am", ".automine" -> {
                AutoMine.toggle();
                return true;
            }

            case ".sm", ".speedmine" -> {
                ModConfig.speedMineEnabled = !ModConfig.speedMineEnabled;
                if (!ModConfig.speedMineEnabled) SpeedMine.reset();
                ModConfig.save();
                feedback("SpeedMine: " + (ModConfig.speedMineEnabled ? "§aВКЛ" : "§7ВЫКЛ"));
                return true;
            }

            case ".trigger", ".triggerbot", ".tb" -> {
                TriggerBot.toggle();
                return true;
            }

            case ".keepsprint", ".ks" -> {
                ModConfig.keepSprintEnabled = !ModConfig.keepSprintEnabled;
                if (!ModConfig.keepSprintEnabled) KeepSprint.reset();
                ModConfig.save();
                feedback("KeepSprint: " + (ModConfig.keepSprintEnabled ? "§aВКЛ" : "§7ВЫКЛ"));
                return true;
            }

            case ".spear", ".spearkill" -> {
                SpearKill.toggle();
                return true;
            }

            case ".anchor", ".anchoraura" -> {
                AnchorAura.toggle();
                return true;
            }

            case ".holesnap", ".hs" -> {
                HoleSnap.toggle();
                return true;
            }

            case ".windhop", ".wind" -> {
                AutoWindCharge.toggle();
                return true;
            }

            case ".rocket", ".rocketextender" -> {
                RocketExtender.toggle();
                return true;
            }

            case ".fwh", ".fireworkhyper", ".fwhyper" -> {
                if (parts.length >= 2) {
                    String sub = parts[1].toLowerCase(Locale.ROOT);
                    if ("inf".equals(sub) || "latch".equals(sub) || "portal".equals(sub)) {
                        FireworkHyperSpeed.togglePortalLatchManual();
                        return true;
                    }
                    if ("clear".equals(sub) || "reset".equals(sub)) {
                        FireworkHyperSpeed.clearPortalLatch();
                        feedback("§7[FW-HYPER ∞] Портал-фиксация сброшена.");
                        return true;
                    }
                }
                FireworkHyperSpeed.toggle();
                return true;
            }

            case ".striderfly", ".pigfly", ".sf" -> {
                StriderPigFly.toggle();
                return true;
            }

            case ".lock" -> {
                if (parts.length < 2) {
                    int cur = player.getInventory().getSelectedSlot();
                    ModConfig.lockSlotsEnabled = true;
                    UtilityModules.toggleSlotLock(cur);
                    feedback("Слот " + (cur + 1) + ": " + (UtilityModules.isSlotLocked(cur) ? "§aзаблокирован" : "§7разблокирован"));
                    return true;
                }
                try {
                    int s = Integer.parseInt(parts[1]) - 1;
                    if (s >= 0 && s <= 8) {
                        ModConfig.lockSlotsEnabled = true;
                        UtilityModules.toggleSlotLock(s);
                        feedback("Слот " + (s + 1) + ": " + (UtilityModules.isSlotLocked(s) ? "§aзаблокирован" : "§7разблокирован"));
                    } else {
                        feedback("Укажите слот от 1 до 9.");
                    }
                } catch (NumberFormatException e) {
                    feedback("Использование: .lock [1-9]");
                }
                return true;
            }

            case ".xp", ".autoxp", ".mend" -> {
                AutoXP.toggle();
                return true;
            }

            case ".resync" -> {
                if (InventoryActionManager.resyncInventory(player)) {
                    feedback("Запрос пересинхронизации инвентаря отправлен.");
                } else {
                    feedback("§cНе удалось выполнить ресинк инвентаря.");
                }
                return true;
            }

            case ".tps" -> {
                float tps = TickManager.getTps();
                String col = tps >= 18.0F ? "§a" : (tps >= 14.0F ? "§e" : "§c");
                feedback(String.format(Locale.US, "TPS сервера: %s%.2f §7(%s)", col, tps, TickManager.hasData() ? "данные получены" : "ожидание пакетов"));
                return true;
            }

            case ".pops" -> {
                var snap = TotemPopManager.snapshotPops();
                if (snap.isEmpty()) {
                    feedback("Пока никто рядом не сливал тотемы.");
                } else {
                    StringBuilder sb = new StringBuilder("Слитые тотемы: ");
                    int idx = 0;
                    for (var e : snap.entrySet()) {
                        if (idx++ > 0) sb.append("§7, ");
                        sb.append("§f").append(TotemPopManager.getTrackedName(e.getKey()))
                                .append(" §6[-").append(e.getValue()).append("]");
                    }
                    feedback(sb.toString());
                }
                return true;
            }

            case ".backtrack", ".bt" -> {
                ModConfig.backtrackEnabled = !ModConfig.backtrackEnabled;
                if (!ModConfig.backtrackEnabled) Backtrack.reset(true);
                ModConfig.save();
                feedback("Backtrack: " + (ModConfig.backtrackEnabled ? "§aВКЛ" : "§7ВЫКЛ"));
                return true;
            }

            case ".snaptap", ".socd" -> {
                ModConfig.snapTapEnabled = !ModConfig.snapTapEnabled;
                if (!ModConfig.snapTapEnabled) SnapTap.reset();
                ModConfig.save();
                feedback("SnapTap (SOCD): " + (ModConfig.snapTapEnabled ? "§aВКЛ" : "§7ВЫКЛ"));
                return true;
            }

            case ".profile", ".cfg", ".config" -> {
                handleProfileCommand(parts);
                return true;
            }

            case ".bind" -> {
                handleBindCommand(parts);
                return true;
            }

            case ".binds" -> {
                List<BindManager.ModuleBind> bound = BindManager.getBoundModules();
                if (bound.isEmpty()) {
                    feedback("Бинды не назначены. Настройте их командой .bind <модуль> <клавиша>.");
                } else {
                    StringBuilder sb = new StringBuilder("Активные бинды (" + bound.size() + "): ");
                    for (int i = 0; i < bound.size(); i++) {
                        BindManager.ModuleBind mb = bound.get(i);
                        if (i > 0) sb.append("§7, ");
                        sb.append("§f").append(mb.displayName)
                                .append(" §d[").append(BindManager.formatKey(BindManager.getBind(mb.id))).append("]");
                    }
                    feedback(sb.toString());
                }
                return true;
            }

            case ".phase" -> {
                if (!MovementFeatures.performPearlPhase(player)) {
                    feedback("§cВ инвентаре нет эндер-жемчуга.");
                }
                return true;
            }

            case ".friend", ".f" -> {
                handleFriendCommand(parts);
                return true;
            }

            case ".help" -> {
                feedback("Команды VVVariousTweaks:");
                feedback("§e.vt <id> §7— переключить модуль, §e.movefix [silent | strict | off] §7— режим MoveFix");
                feedback("§e.safe §7— вкл/выкл режим «Без moved wrongly»");
                feedback("§e.blink §7— вкл/выкл Блинк (заморозка пакетов)");
                feedback("§e.freeze §7— зависание в воздухе (Air Freeze)");
                feedback("§e.bb §7— сломать блок бедрока под прицелом (поршень+рычаг+кирка)");
                feedback("§e.aura §7— вкл/выкл KillAura");
                feedback("§e.ca §7— вкл/выкл CrystalAura");
                feedback("§e.surround §7— Surround  |  §e.blocker §7— Blocker  |  §e.am §7— AutoMine  |  §e.sm §7— SpeedMine");
                feedback("§e.trigger §7— TriggerBot  |  §e.ks §7— KeepSprint  |  §e.bt §7— Backtrack  |  §e.xp §7— AutoXP");
                feedback("§e.spear §7— SpearKill  |  §e.anchor §7— AnchorAura  |  §e.holesnap §7— HoleSnap  |  §e.windhop §7— WindHop  |  §e.rocket §7— RocketExtender  |  §e.fwh §7— Firework Hyper  |  §e.sf §7— Strider/Pig Fly");
                feedback("§e.resync §7— ресинк инвентаря  |  §e.tps §7— TPS сервера  |  §e.pops §7— счётчик тотемов");
                feedback("§e.profile <save | load | del | list> [имя] §7— пользовательские профили");
                feedback("§e.bind <модуль> <клавиша | none> §7— назначить/снять бинд (список: §e.binds§7)");
                feedback("§e.phase §7— авто-фаза эндер-жемчугом сквозь стену");
                feedback("§e.friend add/remove/list/clear <ник> §7— список друзей");
                feedback("§e.vclip <число | up | down> §7— телепорт по вертикали сквозь блоки");
                feedback("§e.hclip <число> §7— рывок вперёд по взгляду (до 18 бл.)");
                feedback("§e.speed <5-100 | max> §7— скорость фейерверков");
                feedback("§e.off §7— выключить все функции");
                return true;
            }

            case ".speed" -> {
                if (parts.length < 2) {
                    feedback("Использование: .speed <5-100 | max>");
                    return true;
                }
                String arg = parts[1].toLowerCase(Locale.ROOT);
                if (arg.equals("max") || arg.equals("0") || arg.equals("unlimited")) {
                    if (ModConfig.antiMovedWronglyEnabled) {
                        ModConfig.maxFireworkSpeedBps = ModConfig.SAFE_MAX_FIREWORK_BPS;
                        ModConfig.uncapFireworkSpeed = true;
                        ModConfig.save();
                        feedback("Режим «Без moved wrongly»: скорость ограничена до 33 бл/с.");
                        return true;
                    }
                    ModConfig.maxFireworkSpeedBps = 0;
                    ModConfig.uncapFireworkSpeed = true;
                    ModConfig.save();
                    feedback("Скорость ракет: Без лимита (ВКЛ).");
                    return true;
                }
                try {
                    int val = Integer.parseInt(arg);
                    int maxCap = ModConfig.antiMovedWronglyEnabled
                            ? ModConfig.SAFE_MAX_FIREWORK_BPS
                            : ModConfig.MAX_FIREWORK_BPS;
                    ModConfig.maxFireworkSpeedBps = ModConfig.clamp(val, ModConfig.MIN_FIREWORK_BPS, maxCap);
                    ModConfig.uncapFireworkSpeed = true;
                    ModConfig.save();
                    feedback("Скорость ракет: " + ModConfig.maxFireworkSpeedBps + " бл/с (ВКЛ).");
                } catch (NumberFormatException e) {
                    feedback("Укажите число от 5 до 100 или max.");
                }
                return true;
            }

            case ".vclip" -> {
                if (ModConfig.antiMovedWronglyEnabled) {
                    feedback("§cЗаблокировано активным режимом защиты.");
                    return true;
                }
                if (parts.length < 2) {
                    feedback("Использование: .vclip <число | up | down>");
                    return true;
                }
                String arg = parts[1].toLowerCase(Locale.ROOT);
                Vec3 start = player.position();
                Vec3 target;
                if (arg.equals("up") || arg.equals("down")) {
                    target = LavaSpoofState.findVerticalClipTarget(player, arg.equals("up"));
                    if (target == null) {
                        feedback("Свободное место " + (arg.equals("up") ? "сверху" : "снизу") + " не найдено.");
                        return true;
                    }
                } else {
                    try {
                        double dy = Double.parseDouble(arg);
                        dy = Math.max(-90.0, Math.min(90.0, dy));
                        target = new Vec3(start.x, start.y + dy, start.z);
                    } catch (NumberFormatException e) {
                        feedback("Укажите число, up или down.");
                        return true;
                    }
                }

                List<Vec3> steps = LavaSpoofState.buildLinearClipPath(start, target, 18.0);
                LavaSpoofState.startDirectClip(player.level(), start, steps);
                feedback(String.format("VClip -> Y=%.1f (%d шаг.)", target.y, steps.size()));
                return true;
            }

            case ".hclip", ".dash" -> {
                if (ModConfig.antiMovedWronglyEnabled) {
                    feedback("§cЗаблокировано активным режимом защиты.");
                    return true;
                }
                if (parts.length < 2) {
                    feedback("Использование: .hclip <число до 18>");
                    return true;
                }
                try {
                    double dist = Double.parseDouble(parts[1]);
                    dist = Math.max(-18.0, Math.min(18.0, dist));
                    double rad = Math.toRadians(player.getYRot());
                    Vec3 start = player.position();
                    Vec3 target = new Vec3(
                            start.x - Math.sin(rad) * dist,
                            start.y,
                            start.z + Math.cos(rad) * dist
                    );
                    List<Vec3> steps = LavaSpoofState.buildLinearClipPath(start, target, 16.0);
                    LavaSpoofState.startDirectClip(player.level(), start, steps);
                    feedback(String.format("HClip на %.1f бл.", dist));
                } catch (NumberFormatException e) {
                    feedback("Укажите число блоков (например, .hclip 5).");
                }
                return true;
            }

            default -> {
                return false;
            }
        }
    }

    private static void handleProfileCommand(String[] parts) {
        if (parts.length < 2) {
            feedback("Использование: .profile <save | load | del | list> [имя]");
            return;
        }
        String action = parts[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "save" -> {
                if (parts.length < 3) {
                    feedback("Укажите имя профиля: .profile save <имя>");
                    return;
                }
                String saved = ProfileManager.saveProfile(parts[2]);
                if (saved != null) {
                    feedback("Профиль §d" + saved + " §fсохранён.");
                } else {
                    feedback("§cНекорректное имя профиля.");
                }
            }
            case "load" -> {
                if (parts.length < 3) {
                    feedback("Укажите имя профиля: .profile load <имя>");
                    return;
                }
                String loaded = ProfileManager.loadProfile(parts[2]);
                if (loaded != null) {
                    feedback("Профиль §d" + loaded + " §fзагружен (активно функций: " + ModConfig.countActiveFeatures() + ").");
                } else {
                    feedback("§cПрофиль «" + parts[2] + "» не найден.");
                }
            }
            case "del", "delete", "remove" -> {
                if (parts.length < 3) {
                    feedback("Укажите имя профиля: .profile del <имя>");
                    return;
                }
                if (ProfileManager.deleteProfile(parts[2])) {
                    feedback("Профиль §7" + parts[2] + " §fудалён.");
                } else {
                    feedback("§cПрофиль «" + parts[2] + "» не найден.");
                }
            }
            case "list" -> {
                List<String> list = ProfileManager.listProfiles();
                if (list.isEmpty()) {
                    feedback("Сохранённых профилей нет. Создайте профиль командой .profile save <имя>.");
                } else {
                    feedback("Профили (" + list.size() + "): §d" + String.join("§7, §d", list));
                }
            }
            default -> feedback("Использование: .profile <save | load | del | list> [имя]");
        }
    }

    private static void handleBindCommand(String[] parts) {
        if (parts.length < 3) {
            feedback("Использование: .bind <модуль> <клавиша | none>  (пример: .bind killaura r, .bind surround mb4)");
            return;
        }
        String keyToken = parts[parts.length - 1];
        StringBuilder modQuery = new StringBuilder();
        for (int i = 1; i < parts.length - 1; i++) {
            if (i > 1) modQuery.append(' ');
            modQuery.append(parts[i]);
        }
        BindManager.ModuleBind mb = BindManager.findModule(modQuery.toString());
        if (mb == null) {
            feedback("§cМодуль «" + modQuery + "» не найден (или найдено несколько). Уточните имя.");
            return;
        }
        int code = BindManager.parseKey(keyToken);
        if (code == Integer.MIN_VALUE) {
            feedback("§cНеизвестная клавиша «" + keyToken + "». Примеры: r, f6, tab, mb4, mb5, none.");
            return;
        }
        BindManager.setBind(mb.id, code);
        if (code == BindManager.UNBOUND) {
            feedback("Бинд для §f" + mb.displayName + " §7снят.");
        } else {
            feedback("Бинд для §f" + mb.displayName + " §7назначен на §d[" + BindManager.formatKey(code) + "]§7.");
        }
    }

    private static void handleFriendCommand(String[] parts) {
        if (parts.length < 2) {
            feedback("Использование: .friend <add | remove | list | clear> [ник]");
            return;
        }
        String action = parts[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "add" -> {
                if (parts.length < 3) {
                    feedback("Укажите ник: .friend add <ник>");
                    return;
                }
                if (ModConfig.addFriend(parts[2])) {
                    ModConfig.save();
                    feedback("Игрок §b" + parts[2] + " §fдобавлен в друзья.");
                } else {
                    feedback("Игрок §b" + parts[2] + " §fуже в списке друзей.");
                }
            }
            case "remove", "del" -> {
                if (parts.length < 3) {
                    feedback("Укажите ник: .friend remove <ник>");
                    return;
                }
                if (ModConfig.removeFriend(parts[2])) {
                    ModConfig.save();
                    feedback("Игрок §b" + parts[2] + " §fудалён из друзей.");
                } else {
                    feedback("Игрока §b" + parts[2] + " §fнет в списке друзей.");
                }
            }
            case "list" -> {
                List<String> list = ModConfig.getFriends();
                if (list.isEmpty()) {
                    feedback("Список друзей пуст.");
                } else {
                    feedback("Друзья (" + list.size() + "): §b" + String.join("§7, §b", list));
                }
            }
            case "clear" -> {
                ModConfig.clearFriends();
                ModConfig.save();
                feedback("Список друзей очищен.");
            }
            default -> feedback("Использование: .friend <add | remove | list | clear> [ник]");
        }
    }

    public static void sendChat(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (!chatLookupDone && mc.player != null && mc.gui != null) {
            chatLookupDone = true;
            chatSender = resolveMessageSender(false);
        }
        if (chatSender != null) {
            try {
                chatSender.accept(Component.literal(text));
            } catch (Throwable ignored) {
            }
        }
    }

    public static void sendOverlay(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (!overlayLookupDone && mc.player != null && mc.gui != null) {
            overlayLookupDone = true;
            overlaySender = resolveMessageSender(true);
        }
        if (overlaySender != null) {
            try {
                overlaySender.accept(Component.literal(text));
            } catch (Throwable ignored) {
            }
        }
    }

    private static void feedback(String message) {
        sendChat("§b[VVVariousTweaks] §f" + message);
    }

    private static Consumer<Component> resolveMessageSender(boolean overlay) {
        Minecraft mc = Minecraft.getInstance();

        LocalPlayer player = mc.player;
        if (player != null) {
            Class<?> pCls = player.getClass();

            Method exact1 = findMethod(pCls, overlay ? "sendOverlayMessage" : "sendSystemMessage", Component.class);
            if (exact1 != null) {
                return comp -> invokeSafe(exact1, Minecraft.getInstance().player, comp);
            }

            Method display = findMethod(pCls, "displayClientMessage", Component.class, boolean.class);
            if (display != null) {
                return comp -> invokeSafe(display, Minecraft.getInstance().player, comp, overlay);
            }

            for (Method m : pCls.getMethods()) {
                Class<?>[] pt = m.getParameterTypes();
                String low = m.getName().toLowerCase(Locale.ROOT);
                if (pt.length == 2 && pt[0] == Component.class && pt[1] == boolean.class && low.contains("message")) {
                    return comp -> invokeSafe(m, Minecraft.getInstance().player, comp, overlay);
                }
                if (pt.length == 1 && pt[0] == Component.class) {
                    if (overlay && (low.contains("overlay") || low.contains("actionbar"))) {
                        return comp -> invokeSafe(m, Minecraft.getInstance().player, comp);
                    }
                    if (!overlay && (low.contains("systemmessage") || low.contains("clientmessage"))) {
                        return comp -> invokeSafe(m, Minecraft.getInstance().player, comp);
                    }
                }
            }
        }

        Object gui = mc.gui;
        if (gui != null) {
            Class<?> gCls = gui.getClass();
            if (overlay) {
                for (Method m : gCls.getMethods()) {
                    Class<?>[] pt = m.getParameterTypes();
                    String low = m.getName().toLowerCase(Locale.ROOT);
                    if (low.contains("overlay") || low.contains("actionbar")) {
                        if (pt.length == 2 && pt[0] == Component.class && pt[1] == boolean.class) {
                            return comp -> invokeSafe(m, Minecraft.getInstance().gui, comp, false);
                        }
                        if (pt.length == 1 && pt[0] == Component.class) {
                            return comp -> invokeSafe(m, Minecraft.getInstance().gui, comp);
                        }
                    }
                }
            } else {
                Consumer<Component> viaGuiChat = findChatComponentSender(gCls);
                if (viaGuiChat != null) {
                    return viaGuiChat;
                }
            }
        }

        return findChatListenerSender(mc.getClass(), overlay);
    }

    private static Consumer<Component> findChatComponentSender(Class<?> guiClass) {
        for (Method getter : guiClass.getMethods()) {
            if (getter.getParameterCount() == 0
                    && getter.getReturnType().getSimpleName().toLowerCase(Locale.ROOT).contains("chat")) {
                Method add = findAddMessageMethod(getter.getReturnType());
                if (add != null) {
                    return comp -> {
                        Object chat = invokeReturn(getter, Minecraft.getInstance().gui);
                        invokeSafe(add, chat, comp);
                    };
                }
            }
        }
        for (Field f : guiClass.getDeclaredFields()) {
            if (f.getType().getSimpleName().toLowerCase(Locale.ROOT).contains("chat")) {
                Method add = findAddMessageMethod(f.getType());
                if (add != null) {
                    f.setAccessible(true);
                    return comp -> {
                        Object chat = getFieldSafe(f, Minecraft.getInstance().gui);
                        invokeSafe(add, chat, comp);
                    };
                }
            }
        }
        return null;
    }

    private static Method findAddMessageMethod(Class<?> chatClass) {
        Method m = findMethod(chatClass, "addClientSystemMessage", Component.class);
        if (m != null) return m;
        m = findMethod(chatClass, "addMessage", Component.class);
        if (m != null) return m;
        for (Method candidate : chatClass.getMethods()) {
            if (candidate.getParameterCount() == 1
                    && candidate.getParameterTypes()[0] == Component.class
                    && candidate.getName().toLowerCase(Locale.ROOT).startsWith("add")) {
                return candidate;
            }
        }
        return null;
    }

    private static Consumer<Component> findChatListenerSender(Class<?> mcClass, boolean overlay) {
        for (Method getter : mcClass.getMethods()) {
            if (getter.getParameterCount() == 0
                    && getter.getReturnType().getSimpleName().toLowerCase(Locale.ROOT).contains("chatlistener")) {
                Method handler = findChatListenerMethod(getter.getReturnType(), overlay);
                if (handler != null) {
                    boolean twoArgs = handler.getParameterCount() == 2;
                    return comp -> {
                        Object listener = invokeReturn(getter, Minecraft.getInstance());
                        if (twoArgs) {
                            invokeSafe(handler, listener, comp, overlay);
                        } else {
                            invokeSafe(handler, listener, comp);
                        }
                    };
                }
            }
        }
        return null;
    }

    private static Method findChatListenerMethod(Class<?> listenerClass, boolean overlay) {
        for (Method m : listenerClass.getMethods()) {
            Class<?>[] pt = m.getParameterTypes();
            if (pt.length == 2 && pt[0] == Component.class && pt[1] == boolean.class) {
                return m;
            }
        }
        for (Method m : listenerClass.getMethods()) {
            Class<?>[] pt = m.getParameterTypes();
            String low = m.getName().toLowerCase(Locale.ROOT);
            if (pt.length == 1 && pt[0] == Component.class) {
                if (overlay && low.contains("overlay")) return m;
                if (!overlay && low.contains("system")) return m;
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> cls, String name, Class<?>... params) {
        try {
            return cls.getMethod(name, params);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static void invokeSafe(Method m, Object target, Object... args) {
        if (m == null || target == null) return;
        try {
            m.invoke(target, args);
        } catch (Throwable ignored) {
        }
    }

    private static Object invokeReturn(Method m, Object target) {
        if (m == null || target == null) return null;
        try {
            return m.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object getFieldSafe(Field f, Object target) {
        if (f == null || target == null) return null;
        try {
            return f.get(target);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
