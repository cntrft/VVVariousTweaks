package org.lavaelytraunfix.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lavaelytraunfix.AirFreezeState;
import org.lavaelytraunfix.BlinkState;
import org.lavaelytraunfix.CarriedItemSync;
import org.lavaelytraunfix.LavaSpoofState;
import org.lavaelytraunfix.ModConfig;
import org.lavaelytraunfix.Backtrack;
import org.lavaelytraunfix.GhostBlockFixer;
import org.lavaelytraunfix.GrimModules;
import org.lavaelytraunfix.KeepSprint;
import org.lavaelytraunfix.MovementFeatures;
import org.lavaelytraunfix.SpeedMine;
import org.lavaelytraunfix.ToolHelper;
import org.lavaelytraunfix.core.SlotManager;
import org.lavaelytraunfix.core.SprintController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Locale;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin implements CarriedItemSync {

    @Shadow
    private int destroyDelay;

    @Shadow
    private float destroyProgress;

    @Shadow
    private boolean isDestroying;

    @Shadow
    private void ensureHasSentCarriedItem() {
    }

    @Unique
    private boolean mv$acquiredCombatSwap = false;

    @Unique
    private boolean mv$stoppedSprintForCrit = false;

    @Unique
    private boolean mv$boostedKnockbackSprint = false;

    @Unique
    private boolean mv$needLegitWTap = false;

    @Unique
    private Vec3 mv$bowBombReturnPos = null;

    @Unique
    private Vec3 mv$pearlBombReturnPos = null;

    @Unique
    private int mv$lastPacketBurstTick = -1;

    @Override
    public void vv$syncCarriedItem() {
        this.ensureHasSentCarriedItem();
    }

    @Inject(method = "destroyBlock", at = @At("TAIL"), require = 0)
    private void onDestroyBlockTail(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) {
            GhostBlockFixer.onBlockBroken(pos);
        }
    }

    @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void onStartDestroyBlockHead(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer lp = net.minecraft.client.Minecraft.getInstance().player;
        if (ToolHelper.handleBlockBreak(lp, pos)) {
            cir.setReturnValue(false);
            return;
        }
        if (SpeedMine.startMining(lp, pos, direction, false)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void onContinueDestroyBlockHead(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer lp = net.minecraft.client.Minecraft.getInstance().player;
        if (ToolHelper.handleBlockBreak(lp, pos)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startDestroyBlock", at = @At("TAIL"), require = 0)
    private void onStartDestroyBlockTail(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (ModConfig.noBreakDelayEnabled) {
            this.destroyDelay = 0;
        }
    }

    @Inject(method = "continueDestroyBlock", at = @At("TAIL"), require = 0)
    private void onContinueDestroyBlockTail(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (ModConfig.noBreakDelayEnabled) {
            this.destroyDelay = 0;
        }
        if (ModConfig.speedMineEnabled && ModConfig.speedMineMode == 1 && this.isDestroying) {
            float threshold = ModConfig.clamp(ModConfig.speedMinePercent, 70, 100) / 100.0F;
            if (this.destroyProgress >= threshold && this.destroyProgress < 1.0F) {
                LocalPlayer lp = net.minecraft.client.Minecraft.getInstance().player;
                if (lp != null && lp.connection != null) {
                    int seq = GrimModules.nextPredictionSequence(lp.level());
                    lp.connection.send(new ServerboundPlayerActionPacket(
                            ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, pos, direction, seq
                    ));
                    GhostBlockFixer.onBlockBroken(pos);
                    this.isDestroying = false;
                    this.destroyProgress = 0.0F;
                    this.destroyDelay = 0;
                }
            }
        }
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void beforeAttack(Player player, Entity target, CallbackInfo ci) {
        this.mv$acquiredCombatSwap = false;
        this.mv$stoppedSprintForCrit = false;
        this.mv$boostedKnockbackSprint = false;
        this.mv$needLegitWTap = false;

        if (ModConfig.friendProtectEnabled
                && target instanceof Player targetPlayer
                && targetPlayer != player
                && ModConfig.isFriend(targetPlayer.getScoreboardName())) {
            ci.cancel();
            return;
        }

        if (!(player instanceof LocalPlayer localPlayer)
                || !(target instanceof LivingEntity livingTarget)
                || target == localPlayer
                || !localPlayer.isAlive()) {
            return;
        }

        if (ToolHelper.handleBeforeAttack(localPlayer)) {
            ci.cancel();
            return;
        }

        Backtrack.onAttack(livingTarget);
        KeepSprint.sprinting = localPlayer.isSprinting();

        // 1. Silent Swap через SlotManager (включая AutoMace при пикировании с элитр или падении)
        int currentSlot = localPlayer.getInventory().getSelectedSlot();
        int swapSlot = chooseSilentSwapSlot(localPlayer, livingTarget);
        if (swapSlot == -1
                && ModConfig.maceSmashEnabled
                && ModConfig.maceElytraSwap
                && !localPlayer.getMainHandItem().is(Items.MACE)
                && (localPlayer.isFallFlying() || (!localPlayer.onGround() && localPlayer.fallDistance >= 2.0F))) {
            for (int i = 0; i < 9; i++) {
                if (localPlayer.getInventory().getItem(i).is(Items.MACE)) {
                    swapSlot = i;
                    break;
                }
            }
        }
        if (swapSlot != -1 && swapSlot != currentSlot && !SlotManager.isLocked()) {
            this.mv$acquiredCombatSwap = SlotManager.acquireSilent(localPlayer, "CombatSwap", swapSlot);
        }

        boolean canPacketPos = !LavaSpoofState.isActive() && !BlinkState.active && !LavaSpoofState.inTpHit
                && this.mv$lastPacketBurstTick != localPlayer.tickCount;

        // 2. Mace Smash (только если цель уязвима и удар заряжен)
        boolean didMaceSmash = false;
        if (canPacketPos
                && ModConfig.maceSmashEnabled
                && !ModConfig.antiMovedWronglyEnabled
                && localPlayer.getMainHandItem().is(Items.MACE)
                && livingTarget.hurtTime == 0
                && localPlayer.getAttackStrengthScale(0.5F) > 0.85F
                && !localPlayer.isFallFlying()
                && !localPlayer.isInWater()
                && !localPlayer.isInLava()
                && !localPlayer.onClimbable()
                && !localPlayer.isPassenger()
                && !localPlayer.getAbilities().flying) {
            didMaceSmash = performMaceSmashBurst(localPlayer);
            if (didMaceSmash) {
                this.mv$lastPacketBurstTick = localPlayer.tickCount;
            }
        }

        // 3. Packet Criticals (криты с места без прыжка)
        boolean didCrit = false;
        if (canPacketPos
                && !didMaceSmash
                && localPlayer.connection != null
                && ModConfig.packetCriticalsEnabled
                && localPlayer.onGround()
                && localPlayer.getAttackStrengthScale(0.5F) > 0.9F
                && !localPlayer.isInWater()
                && !localPlayer.isInLava()
                && !localPlayer.onClimbable()
                && !localPlayer.isPassenger()
                && !localPlayer.getAbilities().flying
                && !localPlayer.isFallFlying()
                && !localPlayer.hasEffect(MobEffects.BLINDNESS)) {
            LavaSpoofState.sendingInternalPacket = true;
            try {
                if (localPlayer.isSprinting() && !ModConfig.moveFixEnabled) {
                    localPlayer.connection.send(new ServerboundPlayerCommandPacket(
                            localPlayer, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING
                    ));
                    this.mv$stoppedSprintForCrit = true;
                } else if (localPlayer.isSprinting() && ModConfig.moveFixEnabled) {
                    // Под GrimAC 2.3.75 BadPacketsX/F не шлём пару STOP+START спринта в одном тике
                    SprintController.requestAttackSprintStop(localPlayer, true);
                }
                double x = localPlayer.getX();
                double y = localPlayer.getY();
                double z = localPlayer.getZ();
                localPlayer.connection.send(new ServerboundMovePlayerPacket.Pos(x, y + 0.0625, z, false, false));
                localPlayer.connection.send(new ServerboundMovePlayerPacket.Pos(x, y, z, false, false));
                didCrit = true;
                this.mv$lastPacketBurstTick = localPlayer.tickCount;
            } finally {
                LavaSpoofState.sendingInternalPacket = false;
            }
        }

        // 4. Super Knockback через SprintController (без дублирования пакетов с KillAura)
        if (!didCrit
                && ModConfig.superKnockbackEnabled
                && !LavaSpoofState.isActive()
                && !localPlayer.isPassenger()) {
            if (ModConfig.superKbLegit || ModConfig.moveFixEnabled) {
                // В легитном режиме и при MoveFix используем чистый W-tap после удара (0 флагов BadPacketsX/F)
                this.mv$needLegitWTap = localPlayer.isSprinting();
            } else if (localPlayer.isSprinting() && localPlayer.connection != null) {
                this.mv$boostedKnockbackSprint = SprintController.requestAttackSprintStop(localPlayer, false);
                if (this.mv$boostedKnockbackSprint) {
                    LavaSpoofState.sendingInternalPacket = true;
                    try {
                        localPlayer.connection.send(new ServerboundPlayerCommandPacket(
                                localPlayer, ServerboundPlayerCommandPacket.Action.START_SPRINTING
                        ));
                    } finally {
                        LavaSpoofState.sendingInternalPacket = false;
                    }
                }
            }
        }
    }

    @Inject(method = "attack", at = @At("TAIL"))
    private void afterAttack(Player player, Entity target, CallbackInfo ci) {
        if (!(player instanceof LocalPlayer localPlayer)) {
            this.mv$acquiredCombatSwap = false;
            this.mv$stoppedSprintForCrit = false;
            this.mv$boostedKnockbackSprint = false;
            this.mv$needLegitWTap = false;
            return;
        }

        if (this.mv$needLegitWTap) {
            this.mv$needLegitWTap = false;
            SprintController.requestAttackSprintStop(localPlayer, true);
        }

        if (this.mv$boostedKnockbackSprint) {
            this.mv$boostedKnockbackSprint = false;
            if (!ModConfig.superKbLegit && !ModConfig.moveFixEnabled && localPlayer.connection != null
                    && (!localPlayer.isSprinting() || ModConfig.noHungerEnabled)) {
                LavaSpoofState.sendingInternalPacket = true;
                try {
                    localPlayer.connection.send(new ServerboundPlayerCommandPacket(
                            localPlayer, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING
                    ));
                } finally {
                    LavaSpoofState.sendingInternalPacket = false;
                }
            }
        }

        if (this.mv$stoppedSprintForCrit) {
            this.mv$stoppedSprintForCrit = false;
            if (localPlayer.isSprinting() && !ModConfig.noHungerEnabled && localPlayer.connection != null) {
                LavaSpoofState.sendingInternalPacket = true;
                try {
                    localPlayer.connection.send(new ServerboundPlayerCommandPacket(
                            localPlayer, ServerboundPlayerCommandPacket.Action.START_SPRINTING
                    ));
                } finally {
                    LavaSpoofState.sendingInternalPacket = false;
                }
            }
        }

        if (this.mv$acquiredCombatSwap) {
            this.mv$acquiredCombatSwap = false;
            SlotManager.release(localPlayer);
        }
        KeepSprint.sprinting = localPlayer.isSprinting();
    }

    // === Water-Dip Riptide + Bow & Trident Bomb ===

    @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
    private void beforeReleaseProjectile(Player player, CallbackInfo ci) {
        this.mv$bowBombReturnPos = null;
        if (!(player instanceof LocalPlayer lp) || !lp.isAlive() || !lp.isUsingItem()) {
            return;
        }

        if (!LavaSpoofState.sendingInternalRelease
                && (LavaSpoofState.phase == LavaSpoofState.Phase.RIPTIDE_GOING
                || LavaSpoofState.phase == LavaSpoofState.Phase.RIPTIDE_HOLD)) {
            ci.cancel();
            return;
        }

        ItemStack stack = lp.getUseItem();
        int usedTicks = lp.getTicksUsingItem();
        int riptideLvl = stack.is(Items.TRIDENT) ? getEnchantLevel(stack, "riptide") : 0;

        // Water-Dip Riptide: Тягун на суше через пакетный нырок в воду в радиусе 18 бл.
        if (!LavaSpoofState.sendingInternalRelease
                && riptideLvl > 0
                && usedTicks >= 10
                && ModConfig.waterDipRiptideEnabled
                && !ModConfig.antiMovedWronglyEnabled
                && !LavaSpoofState.isActive()
                && !BlinkState.active
                && !AirFreezeState.active
                && !lp.isPassenger()
                && !lp.isInWater()
                && !lp.level().isRainingAt(lp.blockPosition())) {
            Vec3 waterPos = LavaSpoofState.findWaterDipPos(lp);
            if (waterPos != null) {
                LavaSpoofState.startRiptideDip(lp.level(), lp.position(), waterPos);
                ci.cancel();
                return;
            }
        }

        if (!ModConfig.bowPearlBombEnabled
                || ModConfig.antiMovedWronglyEnabled
                || LavaSpoofState.isActive()
                || BlinkState.active
                || lp.isPassenger()) {
            return;
        }
        boolean isBow = stack.is(Items.BOW) && usedTicks >= 3;
        boolean isThrownTrident = stack.is(Items.TRIDENT) && usedTicks >= 10 && riptideLvl == 0;
        if (isBow || isThrownTrident) {
            this.mv$bowBombReturnPos = performProjectileBombStart(lp, true);
        }
    }

    @Inject(method = "releaseUsingItem", at = @At("TAIL"))
    private void afterReleaseProjectile(Player player, CallbackInfo ci) {
        if (this.mv$bowBombReturnPos != null) {
            Vec3 ret = this.mv$bowBombReturnPos;
            this.mv$bowBombReturnPos = null;
            if (player instanceof LocalPlayer lp && lp.isAlive()) {
                sendBombReturn(lp, ret);
            }
        }
    }

    // === Взлёт с воды/лавы + Pearl Bomb ===

    @Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
    private void onUseItemHead(
            Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir
    ) {
        this.mv$pearlBombReturnPos = null;

        if (!(player instanceof LocalPlayer localPlayer) || !localPlayer.isAlive()) {
            return;
        }

        ItemStack stack = localPlayer.getItemInHand(hand);

        if (!LavaSpoofState.sendingInternalUseItem
                && ModConfig.surfaceTakeoffEnabled
                && !ModConfig.antiMovedWronglyEnabled
                && !LavaSpoofState.isActive()
                && !localPlayer.isFallFlying()
                && (localPlayer.isInWater() || localPlayer.isInLava())
                && stack.is(Items.FIREWORK_ROCKET)) {
            if (!LavaSpoofState.hasUsableElytra(localPlayer) && ModConfig.autoElytraSwapEnabled) {
                MovementFeatures.equipElytraNow(localPlayer);
            }
            if (LavaSpoofState.hasUsableElytra(localPlayer)) {
                Vec3 surfacePos = LavaSpoofState.findSurfaceTakeoffPos(localPlayer);
                if (surfacePos != null) {
                    LavaSpoofState.startSurfaceTakeoff(localPlayer.level(), surfacePos, hand);
                    cir.setReturnValue(InteractionResult.CONSUME);
                    return;
                }
            }
        }

        if (ModConfig.bowPearlBombEnabled
                && !ModConfig.antiMovedWronglyEnabled
                && !LavaSpoofState.isActive()
                && !BlinkState.active
                && !LavaSpoofState.skipPearlBomb
                && !localPlayer.isPassenger()
                && stack.is(Items.ENDER_PEARL)
                && !localPlayer.getCooldowns().isOnCooldown(stack)) {
            this.mv$pearlBombReturnPos = performProjectileBombStart(localPlayer, false);
        }
    }

    @Inject(method = "useItem", at = @At("TAIL"))
    private void onUseItemTail(
            Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (this.mv$pearlBombReturnPos != null) {
            Vec3 ret = this.mv$pearlBombReturnPos;
            this.mv$pearlBombReturnPos = null;
            if (player instanceof LocalPlayer lp && lp.isAlive()) {
                sendBombReturn(lp, ret);
            }
        }
    }

    @Unique
    private static Vec3 performProjectileBombStart(LocalPlayer player, boolean avoidOvershootEntity) {
        Vec3 start = player.position();
        Vec3 look = player.getLookAngle().normalize();
        double desired = ModConfig.clamp(ModConfig.bowPearlBombPower, 1, 10) * 0.8;
        Level level = player.level();
        AABB baseBox = player.getBoundingBox();

        double backDist = findMaxClearDist(level, player, baseBox, look.scale(-1.0), desired);
        if (backDist >= desired * 0.75 && backDist >= 0.5) {
            Vec3 backPos = start.subtract(look.scale(backDist));
            sendBombHop(player, start, backPos, false);
            sendBombHop(player, backPos, start, player.onGround());
            return null;
        }

        double fwdLimit = Math.max(0.5, desired - backDist);
        if (avoidOvershootEntity) {
            fwdLimit = Math.min(fwdLimit, findEntityStopDist(level, player, look, fwdLimit));
        }
        double fwdDist = findMaxClearDist(level, player, baseBox, look, fwdLimit);

        if (backDist + fwdDist < 0.5) {
            Vec3 flat = new Vec3(look.x, 0.0, look.z);
            double flatLen = flat.length();
            if (flatLen > 1.0e-4) {
                Vec3 flatDir = flat.scale(1.0 / flatLen);
                double flatBack = findMaxClearDist(level, player, baseBox, flatDir.scale(-1.0), desired);
                if (flatBack >= 0.5) {
                    Vec3 backPos = start.subtract(flatDir.scale(flatBack));
                    sendBombHop(player, start, backPos, false);
                    sendBombHop(player, backPos, start, player.onGround());
                    return null;
                }
                double flatFwd = findMaxClearDist(level, player, baseBox, flatDir, desired);
                if (flatFwd >= 0.5) {
                    Vec3 fwdPos = start.add(flatDir.scale(flatFwd));
                    sendBombHop(player, start, fwdPos, false);
                    return start;
                }
            }
            return null;
        }

        Vec3 cur = start;
        if (backDist >= 0.25) {
            Vec3 backPos = start.subtract(look.scale(backDist));
            sendBombHop(player, cur, backPos, false);
            cur = backPos;
        }
        if (fwdDist >= 0.25) {
            Vec3 fwdPos = start.add(look.scale(fwdDist));
            sendBombHop(player, cur, fwdPos, false);
            return start;
        }
        sendBombHop(player, cur, start, player.onGround());
        return null;
    }

    @Unique
    private static double findMaxClearDist(Level level, LocalPlayer player, AABB baseBox, Vec3 dir, double maxDist) {
        double best = 0.0;
        for (double d = 0.4; d <= maxDist + 0.001; d += 0.4) {
            double clamped = Math.min(d, maxDist);
            if (!level.noCollision(player, baseBox.move(dir.scale(clamped)))) {
                break;
            }
            best = clamped;
        }
        return best;
    }

    @Unique
    private static double findEntityStopDist(Level level, LocalPlayer player, Vec3 look, double maxDist) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(look.scale(maxDist));
        AABB search = player.getBoundingBox().expandTowards(look.scale(maxDist)).inflate(1.0);
        double best = maxDist;
        for (Entity e : level.getEntities(player, search, ent -> ent instanceof LivingEntity && ent.isAlive() && !ent.isSpectator())) {
            var hit = e.getBoundingBox().inflate(0.3).clip(eye, end);
            if (hit.isPresent()) {
                double d = eye.distanceTo(hit.get()) - 0.9;
                if (d < best) {
                    best = Math.max(0.0, d);
                }
            }
        }
        return best;
    }

    @Unique
    private static void sendBombHop(LocalPlayer player, Vec3 from, Vec3 to, boolean onGround) {
        if (player.connection == null) return;
        LavaSpoofState.sendingInternalPacket = true;
        try {
            if (from.distanceToSqr(to) > 49.0) {
                player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(false, false));
            }
            player.connection.send(new ServerboundMovePlayerPacket.Pos(to.x, to.y, to.z, onGround, false));
        } finally {
            LavaSpoofState.sendingInternalPacket = false;
        }
    }

    @Unique
    private static void sendBombReturn(LocalPlayer player, Vec3 startPos) {
        if (player.connection == null) return;
        LavaSpoofState.sendingInternalPacket = true;
        try {
            player.connection.send(new ServerboundMovePlayerPacket.Pos(
                    startPos.x, startPos.y, startPos.z, player.onGround(), player.horizontalCollision
            ));
        } finally {
            LavaSpoofState.sendingInternalPacket = false;
        }
    }

    @Unique
    private static boolean performMaceSmashBurst(LocalPlayer player) {
        if (player.connection == null) return false;
        int maxH = ModConfig.clamp(ModConfig.maceSmashHeight, 5, 19);
        AABB box = player.getBoundingBox();
        double clearH = 0.0;
        for (int h = 1; h <= maxH; h++) {
            if (!player.level().noCollision(player, box.move(0.0, h, 0.0))) {
                break;
            }
            clearH = h;
        }
        if (clearH < 3.0) {
            return false;
        }

        LavaSpoofState.sendingInternalPacket = true;
        try {
            int statusCount = clearH > 10.0 ? 3 : 1;
            for (int i = 0; i < statusCount; i++) {
                player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(false, false));
            }
            double x = player.getX();
            double y = player.getY();
            double z = player.getZ();
            player.connection.send(new ServerboundMovePlayerPacket.Pos(x, y + clearH, z, false, false));
            player.connection.send(new ServerboundMovePlayerPacket.Pos(x, y, z, false, false));
            return true;
        } finally {
            LavaSpoofState.sendingInternalPacket = false;
        }
    }

    @Unique
    private static int chooseSilentSwapSlot(LocalPlayer player, LivingEntity target) {
        ItemStack held = player.getMainHandItem();

        if (ModConfig.shieldBreakerEnabled && target instanceof Player tp && tp.isBlocking()) {
            if (!held.is(ItemTags.AXES)) {
                for (int i = 0; i < 9; i++) {
                    if (player.getInventory().getItem(i).is(ItemTags.AXES)) {
                        return i;
                    }
                }
            }
            return -1;
        }

        if (ModConfig.autoLootingEnabled
                && !(target instanceof Player)
                && !(ModConfig.maceSmashEnabled && held.is(Items.MACE))
                && target.getHealth() <= 14.0F) {
            int heldLooting = getEnchantLevel(held, "looting");
            int bestSlot = -1;
            int bestLvl = heldLooting;
            for (int i = 0; i < 9; i++) {
                int lvl = getEnchantLevel(player.getInventory().getItem(i), "looting");
                if (lvl > bestLvl) {
                    bestLvl = lvl;
                    bestSlot = i;
                }
            }
            if (bestSlot != -1) {
                return bestSlot;
            }
        }

        if (ModConfig.breachSwapEnabled) {
            int heldBreach = held.is(Items.MACE) ? getEnchantLevel(held, "breach") : 0;
            int bestBreachSlot = -1;
            int bestBreachLvl = heldBreach;
            for (int i = 0; i < 9; i++) {
                ItemStack st = player.getInventory().getItem(i);
                if (st.is(Items.MACE)) {
                    int lvl = getEnchantLevel(st, "breach");
                    if (lvl > bestBreachLvl) {
                        bestBreachLvl = lvl;
                        bestBreachSlot = i;
                    }
                }
            }
            if (bestBreachSlot != -1) {
                return bestBreachSlot;
            }

            if (heldBreach == 0 && getEnchantLevel(held, "fire_aspect") == 0) {
                int bestFireSlot = -1;
                int bestFireLvl = 0;
                for (int i = 0; i < 9; i++) {
                    int lvl = getEnchantLevel(player.getInventory().getItem(i), "fire_aspect");
                    if (lvl > bestFireLvl) {
                        bestFireLvl = lvl;
                        bestFireSlot = i;
                    }
                }
                if (bestFireSlot != -1) {
                    return bestFireSlot;
                }
            }
        }

        return -1;
    }

    @Unique
    private static int getEnchantLevel(ItemStack stack, String enchantKeyword) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        ItemEnchantments enchants = stack.get(DataComponents.ENCHANTMENTS);
        if (enchants == null || enchants.isEmpty()) {
            return 0;
        }
        for (var entry : enchants.entrySet()) {
            if (entry.getKey().toString().toLowerCase(Locale.ROOT).contains(enchantKeyword)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }
}
