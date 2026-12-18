package org.lavaelytraunfix.core;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.player.Player;
import org.lavaelytraunfix.ChatCommands;
import org.lavaelytraunfix.ModConfig;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Трекер срабатываний тотемов (LiquidBounce TotemPopTracker + Shoreline TotemManager для 26.3).
 * Отслеживает EntityEvent.PROTECTED_FROM_DEATH и EntityEvent.DEATH для чата и AutoTotem.
 */
public final class TotemPopManager {
    private static final ConcurrentHashMap<UUID, Integer> POPS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, String> NAMES = new ConcurrentHashMap<>();
    private static volatile long lastSelfPopMs = 0L;

    private TotemPopManager() {}

    public static void reset() {
        POPS.clear();
        NAMES.clear();
        lastSelfPopMs = 0L;
    }

    public static int getPops(UUID uuid) {
        if (uuid == null) return 0;
        return POPS.getOrDefault(uuid, 0);
    }

    public static long getLastSelfPopMs() {
        return lastSelfPopMs;
    }

    public static Map<UUID, Integer> snapshotPops() {
        return Collections.unmodifiableMap(POPS);
    }

    public static String getTrackedName(UUID uuid) {
        return NAMES.getOrDefault(uuid, "?");
    }

    public static void onEntityEventPacket(ClientboundEntityEventPacket packet) {
        if (packet == null) return;
        byte id = packet.getEventId();
        if (id != EntityEvent.PROTECTED_FROM_DEATH && id != EntityEvent.DEATH) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        Runnable handle = () -> handleOnMainThread(mc, packet, id);
        if (mc.isSameThread()) {
            handle.run();
        } else {
            mc.execute(handle);
        }
    }

    private static void handleOnMainThread(Minecraft mc, ClientboundEntityEventPacket packet, byte eventId) {
        if (mc.level == null) return;
        Entity entity = packet.getEntity(mc.level);
        if (!(entity instanceof Player player)) return;

        UUID uuid = player.getUUID();
        String name = player.getScoreboardName();
        boolean isSelf = (player == mc.player);
        boolean isFriend = !isSelf && ModConfig.isFriend(name);

        if (eventId == EntityEvent.PROTECTED_FROM_DEATH) {
            int count = POPS.merge(uuid, 1, Integer::sum);
            NAMES.put(uuid, name);
            if (isSelf) {
                lastSelfPopMs = System.currentTimeMillis();
            }
            if (ModConfig.totemPopTrackerEnabled && ModConfig.totemPopChatNotify) {
                String tag = isSelf ? "§eВы" : (isFriend ? ("§b★ " + name) : ("§d" + name));
                ChatCommands.sendChat(
                        "§b[Тотемы] " + tag + " §7слил тотем §6(#" + count + ")"
                );
            }
        } else if (eventId == EntityEvent.DEATH) {
            Integer prev = POPS.remove(uuid);
            NAMES.remove(uuid);
            if (prev != null && prev > 0 && ModConfig.totemPopTrackerEnabled && ModConfig.totemPopChatNotify) {
                String tag = isSelf ? "§eВы" : (isFriend ? ("§b★ " + name) : ("§c" + name));
                ChatCommands.sendChat(
                        "§b[Тотемы] " + tag + " §7погиб после §6" + prev + " §7тотем."
                );
            }
        }
    }
}
