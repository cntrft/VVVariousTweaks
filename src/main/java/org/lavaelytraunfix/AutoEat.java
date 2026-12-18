package org.lavaelytraunfix;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import com.mojang.blaze3d.platform.InputConstants;
import org.lavaelytraunfix.core.SlotManager;
import org.lavaelytraunfix.core.InputState;

public final class AutoEat {
    private static boolean eating = false;
    private static boolean eatingOffhand = false;
    private static int prevSlot = -1;
    private static int eatingTicks = 0;
    private static int retryCooldownTicks = 0;

    private AutoEat() {}

    public static boolean isEatingNow() {
        return eating;
    }

    public static void reset() {
        if (eating) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.options != null) {
                mc.options.keyUse.setDown(InputState.isMouseDown(InputConstants.MOUSE_BUTTON_RIGHT));
            }
        }
        eating = false;
        eatingOffhand = false;
        prevSlot = -1;
        eatingTicks = 0;
        retryCooldownTicks = 0;
    }

    public static void tick(LocalPlayer player) {
        if (retryCooldownTicks > 0) retryCooldownTicks--;
        Minecraft mc = Minecraft.getInstance();
        if (!ModConfig.autoEatEnabled
                || player == null
                || !player.isAlive()
                || player.isCreative()
                || player.isSpectator()
                || mc.options == null
                || mc.gui.screen() != null) {
            stopEating(player, mc);
            return;
        }

        int food = player.getFoodData().getFoodLevel();
        float hp = player.getHealth() + player.getAbsorptionAmount();
        float maxHp = Math.max(20.0F, player.getMaxHealth());
        boolean lowHp = hp <= ModConfig.autoEatHealth;
        boolean lowFood = food <= ModConfig.autoEatHunger;

        if (!eating) {
            if (retryCooldownTicks > 0 || (!lowHp && !lowFood)) {
                return;
            }
            // Сначала проверяем оффхэнд (отличная связка с AutoTotem Offhand Gapple — не дёргаем хотбар)
            ItemStack off = player.getOffhandItem();
            if (canEatNow(off, food) && (!lowHp || isAlwaysEdible(off))) {
                eating = true;
                eatingOffhand = true;
                prevSlot = -1;
                eatingTicks = 0;
                beginEatInput(player, mc, InteractionHand.OFF_HAND);
                return;
            }

            int foodSlot = findBestFoodSlot(player, lowHp, food);
            if (foodSlot == -1 || SlotManager.isLocked()) {
                return;
            }
            prevSlot = player.getInventory().getSelectedSlot();
            if (foodSlot != prevSlot) {
                SlotManager.selectNormal(player, "AutoEat", foodSlot);
            }
            eating = true;
            eatingOffhand = false;
            eatingTicks = 0;
            beginEatInput(player, mc, InteractionHand.MAIN_HAND);
        } else {
            eatingTicks++;
            ItemStack cur = eatingOffhand ? player.getOffhandItem() : player.getMainHandItem();
            boolean edibleNow = canEatNow(cur, food);
            boolean alwaysEdible = isAlwaysEdible(cur);

            float hpTarget = Math.min(maxHp - 0.5F, ModConfig.autoEatHealth + 2.0F);
            int foodTarget = Math.min(20, ModConfig.autoEatHunger + 2);

            boolean foodSatisfied = food >= foodTarget || food >= 20;
            boolean hpSatisfied = hp >= hpTarget || (!alwaysEdible && food >= 20);
            boolean stuck = (eatingTicks > 12 && !player.isUsingItem()) || eatingTicks > 90;

            if (!edibleNow || stuck || (foodSatisfied && hpSatisfied)) {
                if (stuck) {
                    retryCooldownTicks = 12;
                }
                stopEating(player, mc);
            } else if (!player.isUsingItem()) {
                beginEatInput(player, mc, eatingOffhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            } else {
                mc.options.keyUse.setDown(true);
            }
        }
    }

    private static void beginEatInput(LocalPlayer player, Minecraft mc, InteractionHand hand) {
        // Если прицел наведён на сундук/шалкер/верстак — стартуем useItem напрямую, чтобы не открыть контейнер
        if (mc.hitResult instanceof BlockHitResult bhr
                && player.level() != null
                && MovementFeatures.isInteractiveBlock(player.level(), bhr.getBlockPos(), player.level().getBlockState(bhr.getBlockPos()))) {
            if (mc.gameMode != null) {
                LavaSpoofState.sendingInternalUseItem = true;
                try {
                    mc.gameMode.useItem(player, hand);
                } finally {
                    LavaSpoofState.sendingInternalUseItem = false;
                }
            }
        }
        mc.options.keyUse.setDown(true);
    }

    private static void stopEating(LocalPlayer player, Minecraft mc) {
        if (!eating) return;
        eating = false;
        eatingOffhand = false;
        eatingTicks = 0;
        if (mc != null && mc.options != null) {
            mc.options.keyUse.setDown(InputState.isMouseDown(InputConstants.MOUSE_BUTTON_RIGHT));
        }
        if (player != null && prevSlot >= 0 && prevSlot <= 8
                && player.getInventory().getSelectedSlot() != prevSlot) {
            SlotManager.selectNormal(player, "AutoEat", prevSlot);
        }
        prevSlot = -1;
    }

    private static int findBestFoodSlot(LocalPlayer player, boolean preferGapple, int foodLevel) {
        int bestSlot = -1;
        int bestScore = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!canEatNow(st, foodLevel)) continue;
            int sc = foodScore(st, preferGapple);
            if (sc > bestScore) {
                bestScore = sc;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static boolean isAlwaysEdible(ItemStack st) {
        if (st == null || st.isEmpty()) return false;
        return st.is(Items.GOLDEN_APPLE) || st.is(Items.ENCHANTED_GOLDEN_APPLE);
    }

    private static boolean canEatNow(ItemStack st, int foodLevel) {
        if (!isSafeFood(st)) return false;
        return foodLevel < 20 || isAlwaysEdible(st);
    }

    private static boolean isSafeFood(ItemStack st) {
        if (st == null || st.isEmpty() || !st.has(DataComponents.FOOD)) {
            return false;
        }
        return !st.is(Items.ROTTEN_FLESH)
                && !st.is(Items.SPIDER_EYE)
                && !st.is(Items.PUFFERFISH)
                && !st.is(Items.POISONOUS_POTATO)
                && !st.is(Items.CHORUS_FRUIT)
                && !st.is(Items.SUSPICIOUS_STEW);
    }

    private static int foodScore(ItemStack st, boolean preferGapple) {
        if (!isSafeFood(st)) return 0;
        if (st.is(Items.ENCHANTED_GOLDEN_APPLE)) return preferGapple ? 120 : 60;
        if (st.is(Items.GOLDEN_APPLE)) return preferGapple ? 110 : 75;
        if (st.is(Items.GOLDEN_CARROT)) return 95;
        if (st.is(Items.COOKED_BEEF) || st.is(Items.COOKED_PORKCHOP)) return 90;
        if (st.is(Items.COOKED_MUTTON) || st.is(Items.COOKED_SALMON)) return 80;
        if (st.is(Items.BAKED_POTATO) || st.is(Items.BREAD) || st.is(Items.COOKED_CHICKEN)) return 70;
        return 40;
    }
}
