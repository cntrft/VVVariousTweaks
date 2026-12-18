package org.lavaelytraunfix;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import org.lavaelytraunfix.core.BindManager;
import org.lavaelytraunfix.core.InventoryActionManager;
import org.lavaelytraunfix.core.TickManager;
import org.lavaelytraunfix.core.TotemPopManager;
import org.lavaelytraunfix.core.PacketRateLimiter;
import org.lavaelytraunfix.core.PostRotationExecutor;
import org.lavaelytraunfix.core.RotationManager;
import org.lavaelytraunfix.core.SetbackTracker;
import org.lavaelytraunfix.core.SlotManager;
import org.lavaelytraunfix.core.SprintController;
import org.lavaelytraunfix.core.InputState;

public final class MovementFeatures {
    public static final float BOUNCE_OPTIMAL_PITCH = 78.0F;

    private static int autoBoostCooldown = 0;
    private static int swapCooldown = 0;
    private static int mceCooldown = 0;
    private static int tpHitCooldown = 0;
    private static boolean wasMiddleDown = false;
    private static boolean guiMoveHoldingKeys = false;
    private static boolean grimSafeWalkSneaking = false;

    private static int groundedTicks = 0;
    private static boolean wasOnGroundLastTick = false;
    private static double smoothStepTargetY = Double.NaN;
    private static int lastArmorSlot = -1;
    private static int hoverAntiKickTicks = 0;
    private static int boatAntiKickTicks = 0;

    private static boolean pitch40Climbing = false;
    private static double pitch40PeakY = Double.NaN;

    private MovementFeatures() {}

    public static void resetCounters() {
        autoBoostCooldown = 0;
        swapCooldown = 0;
        mceCooldown = 0;
        tpHitCooldown = 0;
        wasMiddleDown = false;
        guiMoveHoldingKeys = false;
        grimSafeWalkSneaking = false;
        groundedTicks = 0;
        wasOnGroundLastTick = false;
        smoothStepTargetY = Double.NaN;
        pitch40Climbing = false;
        pitch40PeakY = Double.NaN;
        hoverAntiKickTicks = 0;
        boatAntiKickTicks = 0;
        GrimModules.reset();
        NamiModules.reset();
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
        RocketExtender.reset();
        FireworkHyperSpeed.reset();
        AnchorAura.reset();
        HoleSnap.reset();
        TacticalTrap.reset();
        AutoBowRelease.reset();
        UtilityModules.reset();
        PacketRateLimiter.reset();
        AutoEat.reset();
        GhostBlockFixer.reset();
        RotationManager.reset();
        SprintController.reset();
        SlotManager.reset();
        Backtrack.reset(false);
        SnapTap.reset();
        PostRotationExecutor.reset();
        SetbackTracker.reset();
        InventoryActionManager.reset();
        TickManager.reset();
        TotemPopManager.reset();
        AutoArmor.reset();
        Replenish.reset();
        AutoXP.reset();
        ToolHelper.reset();
        ElytraRecast.reset();
        ElytraReplace.reset();
        InputState.resetMouseState();
    }

    public static boolean isElytraBouncing(LocalPlayer player) {
        if (!ModConfig.elytraBounceEnabled
                || LavaSpoofState.isActive()
                || player == null
                || !player.isAlive()
                || player.isPassenger()
                || player.getAbilities().flying
                || player.isInWater()
                || player.isInLava()
                || player.input == null
                || !player.input.keyPresses.jump()
                || Minecraft.getInstance().gui.screen() != null) {
            return false;
        }
        return LavaSpoofState.hasUsableElytra(player);
    }

    /**
     * TP-Hit (ЛКМ): удар по мобу или игроку на расстоянии 3..16 блоков
     * со строгим бюджетом <= 5 пакетов движения за тик.
     */
    public static boolean tryTpHitAttack(Minecraft mc) {
        if (!ModConfig.tpHitEnabled
                || ModConfig.antiMovedWronglyEnabled
                || LavaSpoofState.isActive()
                || BlinkState.active
                || tpHitCooldown > 0) {
            return false;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null || mc.gui.screen() != null
                || !player.isAlive() || player.isPassenger() || player.isSpectator()) {
            return false;
        }

        double range = ModConfig.clamp(ModConfig.tpHitRange, 5, 16);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        Level level = player.level();

        BlockHitResult blockHit = level.clip(new ClipContext(
                eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player
        ));
        double maxDistSq = blockHit.getType() != HitResult.Type.MISS
                ? eye.distanceToSqr(blockHit.getLocation())
                : range * range;

        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.2);
        LivingEntity bestTarget = null;
        double bestDistSq = maxDistSq;

        for (Entity entity : level.getEntities(player, searchBox, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
            if (ModConfig.friendProtectEnabled
                    && entity instanceof Player tp
                    && ModConfig.isFriend(tp.getScoreboardName())) {
                continue;
            }
            Optional<Vec3> hit = entity.getBoundingBox().inflate(0.35).clip(eye, end);
            if (hit.isPresent()) {
                double dSq = eye.distanceToSqr(hit.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    bestTarget = (LivingEntity) entity;
                }
            }
        }

        if (bestTarget == null || bestDistSq <= 9.61) {
            return false;
        }

        Vec3 start = player.position();
        Vec3 tpPos = findSafeTpPosNearEntity(player, start, bestTarget);
        if (tpPos == null) {
            return false;
        }

        double distSq = start.distanceToSqr(tpPos);
        if (distSq > 324.0) {
            return false;
        }

        int statusCount = requiredStatusPackets(distSq);
        boolean doCrit = ModConfig.packetCriticalsEnabled
                && !ModConfig.superKnockbackEnabled
                && statusCount <= 2
                && player.getAttackStrengthScale(0.5F) > 0.9F
                && !player.hasEffect(MobEffects.BLINDNESS);

        LavaSpoofState.sendingInternalPacket = true;
        try {
            for (int i = 0; i < statusCount; i++) {
                player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(false, false));
            }
            if (doCrit) {
                player.connection.send(new ServerboundMovePlayerPacket.Pos(tpPos.x, tpPos.y + 0.0625, tpPos.z, false, false));
            }
            player.connection.send(new ServerboundMovePlayerPacket.Pos(tpPos.x, tpPos.y, tpPos.z, false, false));
        } finally {
            LavaSpoofState.sendingInternalPacket = false;
        }

        LavaSpoofState.inTpHit = true;
        try {
            mc.gameMode.attack(player, bestTarget);
            player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
            if (player.connection != null) {
                player.connection.send(ServerboundPunchPacket.INSTANCE);
            }
        } finally {
            LavaSpoofState.inTpHit = false;
        }

        LavaSpoofState.sendingInternalPacket = true;
        try {
            player.connection.send(new ServerboundMovePlayerPacket.Pos(
                    start.x, start.y, start.z, player.onGround(), player.horizontalCollision
            ));
        } finally {
            LavaSpoofState.sendingInternalPacket = false;
        }

        tpHitCooldown = 4;
        return true;
    }

    /**
     * TP-Hit (ПКМ): нажатие на рычаги, кнопки, двери, сундуки и т. п. на расстоянии 4.5..16 блоков.
     */
    public static boolean tryTpHitInteract(Minecraft mc) {
        if (!ModConfig.tpHitEnabled
                || ModConfig.antiMovedWronglyEnabled
                || LavaSpoofState.isActive()
                || BlinkState.active
                || tpHitCooldown > 0) {
            return false;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null || mc.gui.screen() != null
                || !player.isAlive() || player.isPassenger() || player.isSpectator()
                || player.isUsingItem()) {
            return false;
        }

        double range = ModConfig.clamp(ModConfig.tpHitRange, 5, 16);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        Level level = player.level();

        BlockHitResult blockHit = level.clip(new ClipContext(
                eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player
        ));
        if (blockHit.getType() != HitResult.Type.BLOCK) {
            return false;
        }

        if (eye.distanceToSqr(blockHit.getLocation()) <= 20.25) {
            return false;
        }

        BlockPos pos = blockHit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!isInteractiveBlock(level, pos, state)) {
            return false;
        }

        Vec3 start = player.position();
        Vec3 tpPos = findSafeTpPosNearBlock(player, start, blockHit);
        if (tpPos == null) {
            return false;
        }

        double distSq = start.distanceToSqr(tpPos);
        if (distSq > 324.0) {
            return false;
        }

        int statusCount = requiredStatusPackets(distSq);
        LavaSpoofState.sendingInternalPacket = true;
        try {
            for (int i = 0; i < statusCount; i++) {
                player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(false, false));
            }
            player.connection.send(new ServerboundMovePlayerPacket.Pos(tpPos.x, tpPos.y, tpPos.z, false, false));
        } finally {
            LavaSpoofState.sendingInternalPacket = false;
        }

        LavaSpoofState.inTpHit = true;
        try {
            mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, blockHit);
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        } finally {
            LavaSpoofState.inTpHit = false;
        }

        LavaSpoofState.sendingInternalPacket = true;
        try {
            player.connection.send(new ServerboundMovePlayerPacket.Pos(
                    start.x, start.y, start.z, player.onGround(), player.horizontalCollision
            ));
        } finally {
            LavaSpoofState.sendingInternalPacket = false;
        }

        tpHitCooldown = 4;
        return true;
    }

    private static int requiredStatusPackets(double distSq) {
        if (distSq <= 72.25) return 0;
        if (distSq <= 156.25) return 1;
        if (distSq <= 260.0) return 2;
        return 3;
    }

    private static Vec3 findSafeTpPosNearEntity(LocalPlayer player, Vec3 start, LivingEntity target) {
        Level level = player.level();
        AABB baseBox = player.getBoundingBox();
        Vec3 tPos = target.position();
        Vec3 toPlayer = start.subtract(tPos);
        double len = toPlayer.length();
        Vec3 dir = len > 1.0e-4 ? toPlayer.scale(1.0 / len) : new Vec3(0.0, 0.0, 1.0);

        double[] offsets = {2.0, 1.4, 2.5, 0.9, 2.8};
        for (double dist : offsets) {
            Vec3 cand = tPos.add(dir.scale(dist));
            if (isClearPos(level, player, baseBox, start, cand)) {
                return cand;
            }
            Vec3 higher = new Vec3(cand.x, tPos.y + 0.5, cand.z);
            if (isClearPos(level, player, baseBox, start, higher)) {
                return higher;
            }
        }

        Vec3 above = new Vec3(tPos.x, tPos.y + target.getBbHeight() + 0.1, tPos.z);
        if (isClearPos(level, player, baseBox, start, above)) {
            return above;
        }
        return null;
    }

    private static Vec3 findSafeTpPosNearBlock(LocalPlayer player, Vec3 start, BlockHitResult hit) {
        Level level = player.level();
        AABB baseBox = player.getBoundingBox();
        Direction face = hit.getDirection();
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 hitLoc = hit.getLocation();
        Vec3 blockCenter = Vec3.atCenterOf(hit.getBlockPos());
        Vec3 toPlayer = start.subtract(hitLoc);
        double len = toPlayer.length();
        Vec3 backDir = len > 1.0e-4 ? toPlayer.scale(1.0 / len) : normal;

        double[] dists = {0.8, 1.5, 2.3, 3.1, 3.8};
        for (double d : dists) {
            Vec3 cand = hitLoc.add(backDir.scale(d));
            if (cand.distanceToSqr(blockCenter) <= 20.25 && isClearPos(level, player, baseBox, start, cand)) {
                return cand;
            }
            Vec3 aligned = new Vec3(cand.x, hit.getBlockPos().getY(), cand.z);
            if (aligned.distanceToSqr(blockCenter) <= 20.25 && isClearPos(level, player, baseBox, start, aligned)) {
                return aligned;
            }
        }

        Vec3 facePos = hitLoc.add(normal.scale(0.65));
        if (isClearPos(level, player, baseBox, start, facePos)) {
            return facePos;
        }
        return null;
    }

    private static boolean isClearPos(Level level, LocalPlayer player, AABB baseBox, Vec3 start, Vec3 target) {
        return level.noCollision(player, baseBox.move(target.x - start.x, target.y - start.y, target.z - start.z));
    }

    public static boolean isInteractiveBlock(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return false;
        }
        if (state.getMenuProvider(level, pos) != null) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("button")
                || path.equals("lever")
                || (path.contains("door") && !path.contains("iron_"))
                || path.contains("fence_gate")
                || path.equals("bell")
                || path.equals("note_block")
                || path.equals("repeater")
                || path.equals("comparator")
                || path.equals("jukebox")
                || path.equals("ender_chest")
                || path.contains("chest")
                || path.equals("barrel")
                || path.contains("shulker_box")
                || path.contains("bed")
                || path.equals("respawn_anchor")
                || path.equals("crafting_table")
                || path.contains("anvil")
                || path.equals("enchanting_table")
                || path.equals("grindstone")
                || path.equals("stonecutter")
                || path.equals("loom")
                || path.equals("cartography_table")
                || path.equals("smithing_table")
                || path.equals("beacon")
                || path.equals("lectern")
                || path.equals("crafter");
    }

    public static void onAiStepHead(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.gui != null ? mc.gui.screen() : null;

        // Пре-тиковая синергия ДО KeyboardInput.tick(), jumpFromGround() и travel():
        // убирает 1-тиковый рассинхрон между поворотами аур/строительства/NoSlow/WindHop/Clutch и MoveFix под GrimAC.
        PostRotationExecutor.beginTick();
        SlotManager.tickDeferredRestore(player);
        ElytraRecast.onTickStart(player);
        InventoryActionManager.beginTick();
        if (player != null && player.isAlive() && mc.level != null) {
            NamiModules.tick(player);
            ElytraReplace.tick(player);
            AutoArmor.tick(player);
            AutoEat.tick(player);
            AutoXP.tick(player);
            Replenish.tick(player);
            ToolHelper.tick(player);
            InventoryActionManager.tickResync(player);
            GhostBlockFixer.tick(player);

            GrimModules.tickPreTravel(player);
            AutoWindCharge.tick(player);
            UtilityModules.tickPreTravel(player);

            BedrockBreaker.tick(player);
            Blocker.tick(player);
            Surround.tick(player);
            TacticalTrap.tick(player);
            AutoMine.tick(player);
            SpeedMine.tick(player);
            AnchorAura.tick(player);
            CrystalAura.tick(player);
            KillAura.tick(player);
            TriggerBot.tick(player);
            FireworkHyperSpeed.tickPreRotation(player);
            RotationManager.tick(player);
            FireworkHyperSpeed.applyPreTravelVelocity(player);
        } else {
            FireworkHyperSpeed.reset();
            RotationManager.reset();
        }

        SprintController.onAiStepHead(player);

        // Легитный SafeWalk для GrimAC: зажимает настоящий Shift на самом краю блока
        if (ModConfig.safeWalkEnabled
                && ModConfig.safeWalkLegitShift
                && screen == null
                && mc.options != null
                && player.isAlive()
                && player.onGround()
                && !player.isFallFlying()
                && !player.isPassenger()
                && !player.isInWater()
                && !player.isInLava()) {
            AABB footCheck = player.getBoundingBox().move(0.0, -0.5, 0.0).inflate(-0.02, 0.0, -0.02);
            boolean atEdge = player.level().noCollision(player, footCheck);
            if (atEdge) {
                mc.options.keyShift.setDown(true);
                grimSafeWalkSneaking = true;
            } else if (grimSafeWalkSneaking) {
                syncKeyMapping(mc.options.keyShift);
                grimSafeWalkSneaking = false;
            }
        } else if (grimSafeWalkSneaking) {
            if (mc.options != null) {
                syncKeyMapping(mc.options.keyShift);
            }
            grimSafeWalkSneaking = false;
        }

        boolean grimDraggingItem = ModConfig.moveFixEnabled
                && player.containerMenu != null
                && !player.containerMenu.getCarried().isEmpty();

        if (!ModConfig.guiMoveEnabled || screen == null || !player.isAlive() || isTypingScreen(screen) || grimDraggingItem) {
            if (guiMoveHoldingKeys && screen != null) {
                releaseGuiMoveKeys(mc);
            }
            guiMoveHoldingKeys = false;
            return;
        }

        if (mc.options == null) {
            return;
        }

        guiMoveHoldingKeys = true;
        syncKeyMapping(mc.options.keyUp);
        syncKeyMapping(mc.options.keyDown);
        syncKeyMapping(mc.options.keyLeft);
        syncKeyMapping(mc.options.keyRight);
        syncKeyMapping(mc.options.keyJump);
        syncKeyMapping(mc.options.keySprint);

        float turnSpeed = 4.0F;
        if (isPhysicalKeyCodeDown(InputConstants.KEY_LEFT)) {
            player.setYRot(player.getYRot() - turnSpeed);
        }
        if (isPhysicalKeyCodeDown(InputConstants.KEY_RIGHT)) {
            player.setYRot(player.getYRot() + turnSpeed);
        }
        if (isPhysicalKeyCodeDown(InputConstants.KEY_UP)) {
            player.setXRot(Mth.clamp(player.getXRot() - turnSpeed, -90.0F, 90.0F));
        }
        if (isPhysicalKeyCodeDown(InputConstants.KEY_DOWN)) {
            player.setXRot(Mth.clamp(player.getXRot() + turnSpeed, -90.0F, 90.0F));
        }
    }

    public static void onAiStepTail(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        Screen currentScreen = mc.gui.screen();

        BindManager.tick(player, currentScreen != null);

        // Пост-вводные модули (зависящие от обновлённого player.input) + доприменение поздних ротаций
        SpearKill.tick(player);
        AutoBowRelease.tick(player);
        HoleSnap.tick(player);
        RocketExtender.tick(player);
        KeepSprint.onPostTick(player);
        Backtrack.tick(player);
        GrimModules.tick(player);
        UtilityModules.tick(player);
        RotationManager.onPostTravel(player);

        boolean jumpDown = player.input != null && player.input.keyPresses.jump();
        boolean jumpPressed = jumpDown && !LavaSpoofState.wasJumping;
        LavaSpoofState.wasJumping = jumpDown;
        LavaSpoofState.jumpDownThisTick = jumpDown;
        LavaSpoofState.jumpPressedThisTick = jumpPressed;

        if (autoBoostCooldown > 0) autoBoostCooldown--;
        if (swapCooldown > 0) swapCooldown--;
        if (mceCooldown > 0) mceCooldown--;
        if (tpHitCooldown > 0) tpHitCooldown--;

        if (!player.isAlive()) {
            BlinkState.abort();
            AirFreezeState.disable();
            BedrockBreaker.reset();
            groundedTicks = 0;
                wasOnGroundLastTick = false;
            smoothStepTargetY = Double.NaN;
            pitch40Climbing = false;
            pitch40PeakY = Double.NaN;
            return;
        }

        boolean midAirJumpPressed = jumpPressed && !wasOnGroundLastTick && !player.onGround();

        if (player.onGround() && !player.isFallFlying() && !jumpDown) {
            groundedTicks = Math.min(groundedTicks + 1, 20);
        } else {
            groundedTicks = 0;
        }

        boolean screenOpen = mc.gui.screen() != null;

        handleMiddleClickExtra(player, mc, screenOpen);

        if (!LavaSpoofState.isActive()) {
            handleFluidFeatures(player, jumpDown);
            handleMovementHelpers(player, jumpDown, screenOpen);
            handleElytraFeatures(player, jumpDown, midAirJumpPressed, screenOpen);
            handleVehicleFeatures(player, jumpDown);
        } else {
            smoothStepTargetY = Double.NaN;
        }

        ElytraRecast.tickPendingDeploy(player);
        ElytraRecast.onTickEnd(player);
        wasOnGroundLastTick = player.onGround();
    }

    public static boolean performPearlPhase(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        if (player == null || mc.gameMode == null || !player.isAlive()) {
            return false;
        }

        boolean hasPearl = player.getMainHandItem().is(Items.ENDER_PEARL)
                || player.getOffhandItem().is(Items.ENDER_PEARL);
        if (!hasPearl) {
            for (int i = 0; i < 36; i++) {
                if (player.getInventory().getItem(i).is(Items.ENDER_PEARL)) {
                    hasPearl = true;
                    break;
                }
            }
        }
        if (!hasPearl) {
            return false;
        }

        float prevYaw = player.getYRot();
        float prevPitch = player.getXRot();
        float targetYaw = detectWallYaw(player, prevYaw);
        float targetPitch = 81.5F;

        if (ModConfig.moveFixEnabled) {
            RotationManager.request("PearlPhase", RotationManager.PRIO_PEARL_PHASE, targetYaw, targetPitch, 2, false);
            PostRotationExecutor.schedulePriority(() -> {
                Minecraft m = Minecraft.getInstance();
                LocalPlayer lp = m.player;
                if (lp == null || m.gameMode == null || !lp.isAlive()) return;
                float py = lp.getYRot();
                float pp = lp.getXRot();
                LavaSpoofState.skipPearlBomb = true;
                try {
                    lp.setYRot(RotationManager.getEffectiveYaw());
                    lp.setXRot(RotationManager.getEffectivePitch());
                    useItemFromAnywhere(lp, m, st -> st.is(Items.ENDER_PEARL));
                } finally {
                    LavaSpoofState.skipPearlBomb = false;
                    lp.setYRot(py);
                    lp.setXRot(pp);
                }
            });
            return true;
        }

        player.setYRot(targetYaw);
        player.setXRot(targetPitch);

        boolean thrown;
        LavaSpoofState.skipPearlBomb = true;
        try {
            if (player.connection != null) {
                LavaSpoofState.sendingInternalPacket = true;
                try {
                    player.connection.send(new ServerboundMovePlayerPacket.Rot(
                            targetYaw, targetPitch, player.onGround(), player.horizontalCollision
                    ));
                    RotationManager.onSentRotation(targetYaw, targetPitch);
                } finally {
                    LavaSpoofState.sendingInternalPacket = false;
                }
            }
            thrown = useItemFromAnywhere(player, mc, st -> st.is(Items.ENDER_PEARL));
        } finally {
            LavaSpoofState.skipPearlBomb = false;
            player.setYRot(prevYaw);
            player.setXRot(prevPitch);
        }
        return thrown;
    }

    private static float detectWallYaw(LocalPlayer player, float fallbackYaw) {
        Level level = player.level();
        AABB box = player.getBoundingBox();
        double rad = Math.toRadians(fallbackYaw);
        double lookX = -Math.sin(rad);
        double lookZ = Math.cos(rad);

        double[][] dirs = {
                {1.0, 0.0, -90.0},
                {-1.0, 0.0, 90.0},
                {0.0, 1.0, 0.0},
                {0.0, -1.0, 180.0}
        };

        double bestDot = 0.25;
        float bestYaw = fallbackYaw;
        for (double[] d : dirs) {
            double dot = lookX * d[0] + lookZ * d[1];
            if (dot > bestDot) {
                if (!level.noCollision(player, box.move(d[0] * 0.35, 0.0, d[1] * 0.35))) {
                    bestDot = dot;
                    bestYaw = (float) d[2];
                }
            }
        }
        return bestYaw;
    }

    private static void handleMiddleClickExtra(LocalPlayer player, Minecraft mc, boolean screenOpen) {
        if (mc.options == null) {
            wasMiddleDown = false;
            return;
        }

        boolean middleDown = mc.options.keyPickItem.isDown();
        boolean middlePressed = middleDown && !wasMiddleDown;
        wasMiddleDown = middleDown;

        boolean queuedClick = false;
        if (ModConfig.middleClickExtraEnabled && !screenOpen) {
            while (mc.options.keyPickItem.consumeClick()) {
                queuedClick = true;
            }
        }

        if (!ModConfig.middleClickExtraEnabled || (!middlePressed && !queuedClick) || screenOpen || mceCooldown > 0) {
            return;
        }

        int mode = ModConfig.middleClickMode;
        if (mode == 7) {
            if (equipOffhandItem(player, st -> st.is(Items.TOTEM_OF_UNDYING))) {
                mceCooldown = 8;
            }
            return;
        }
        if (mode == 8) {
            if (performPearlPhase(player)) {
                mceCooldown = 12;
            }
            return;
        }

        Predicate<ItemStack> matcher = switch (mode) {
            case 0 -> player.isFallFlying()
                    ? st -> st.is(Items.FIREWORK_ROCKET)
                    : st -> st.is(Items.ENDER_PEARL);
            case 1 -> st -> st.is(Items.FIREWORK_ROCKET);
            case 2 -> st -> st.is(Items.ENDER_PEARL);
            case 3 -> st -> st.is(Items.EXPERIENCE_BOTTLE);
            case 4 -> st -> st.is(Items.SPLASH_POTION);
            case 5 -> st -> st.is(Items.WIND_CHARGE);
            case 6 -> st -> st.is(Items.SNOWBALL) || st.is(Items.EGG);
            default -> st -> false;
        };

        if (useItemFromAnywhere(player, mc, matcher)) {
            mceCooldown = 8;
            autoBoostCooldown = Math.max(autoBoostCooldown, 20);
        }
    }

    private static boolean useItemFromAnywhere(LocalPlayer player, Minecraft mc, Predicate<ItemStack> matcher) {
        MultiPlayerGameMode gm = mc.gameMode;
        if (gm == null) {
            return false;
        }

        if (matcher.test(player.getMainHandItem())) {
            callUseItemInternal(gm, player, InteractionHand.MAIN_HAND);
            return true;
        }
        if (matcher.test(player.getOffhandItem())) {
            callUseItemInternal(gm, player, InteractionHand.OFF_HAND);
            return true;
        }

        for (int slot = 0; slot < 9; slot++) {
            if (matcher.test(player.getInventory().getItem(slot))) {
                int prevSlot = player.getInventory().getSelectedSlot();
                player.getInventory().setSelectedSlot(slot);
                callUseItemInternal(gm, player, InteractionHand.MAIN_HAND);
                player.getInventory().setSelectedSlot(prevSlot);
                if (gm instanceof CarriedItemSync sync) {
                    sync.vv$syncCarriedItem();
                }
                return true;
            }
        }

        if (!InventoryActionManager.canOperateInventory(player)) {
            return false;
        }
        int selectedHotbar = player.getInventory().getSelectedSlot();
        for (int slot = 9; slot < 36; slot++) {
            if (matcher.test(player.getInventory().getItem(slot))) {
                if (InventoryActionManager.swapSlotWithHotbar(
                        player, slot, selectedHotbar, InventoryActionManager.PRIO_TOTEM, false
                )) {
                    callUseItemInternal(gm, player, InteractionHand.MAIN_HAND);
                    InventoryActionManager.swapSlotWithHotbar(
                            player, slot, selectedHotbar, InventoryActionManager.PRIO_TOTEM, false
                    );
                    return true;
                }
            }
        }
        return false;
    }

    private static void callUseItemInternal(MultiPlayerGameMode gm, LocalPlayer player, InteractionHand hand) {
        LavaSpoofState.sendingInternalUseItem = true;
        try {
            gm.useItem(player, hand);
        } finally {
            LavaSpoofState.sendingInternalUseItem = false;
        }
    }

    public static boolean equipOffhandItem(LocalPlayer player, Predicate<ItemStack> matcher) {
        if (matcher.test(player.getOffhandItem()) || !InventoryActionManager.canOperateInventory(player)) {
            return false;
        }
        for (int i = 0; i < 36; i++) {
            if (matcher.test(player.getInventory().getItem(i))) {
                int containerSlot = InventoryActionManager.toContainerSlot(i);
                return InventoryActionManager.swapSlotWithOffhand(
                        player, containerSlot, InventoryActionManager.PRIO_TOTEM, false
                );
            }
        }
        return false;
    }

    private static void handleFluidFeatures(LocalPlayer player, boolean jumpDown) {
        if (player.isFallFlying() || player.isPassenger() || player.getAbilities().flying) {
            return;
        }

        boolean inWater = player.isInWater();
        boolean inLava = player.isInLava();
        boolean shiftDown = player.input != null && player.input.keyPresses.shift();

        if (ModConfig.jesusEnabled && !shiftDown && (inWater || inLava)) {
            Vec3 dm = player.getDeltaMovement();
            player.setDeltaMovement(dm.x, Math.max(dm.y, 0.16), dm.z);
            return;
        }

        if (ModConfig.fastSinkEnabled && (inWater || inLava) && shiftDown && !player.onGround()) {
            Vec3 dm = player.getDeltaMovement();
            player.setDeltaMovement(dm.x, Math.min(dm.y, -0.35), dm.z);
        }

        if (ModConfig.fluidSpeedEnabled && (inWater || inLava)) {
            Vec3 moveDir = getHorizontalMoveDir(player);
            if (moveDir != null) {
                double mult = ModConfig.fluidSpeedPercent / 100.0;
                double targetSpeed = Math.min(0.65, (inLava ? 0.16 : 0.22) * mult);
                Vec3 dm = player.getDeltaMovement();
                double newY = dm.y;
                if (player.isSwimming() && !shiftDown && !jumpDown) {
                    double lookY = player.getLookAngle().y;
                    newY = Math.max(-0.45, Math.min(0.45, lookY * targetSpeed));
                }
                player.setDeltaMovement(moveDir.x * targetSpeed, newY, moveDir.z * targetSpeed);
            }
        }
    }

    private static void handleMovementHelpers(LocalPlayer player, boolean jumpDown, boolean screenOpen) {
        if (player.isPassenger() || player.isFallFlying() || player.getAbilities().flying) {
            smoothStepTargetY = Double.NaN;
            return;
        }

        boolean inFluid = player.isInWater() || player.isInLava();
        boolean shiftDown = player.input != null && player.input.keyPresses.shift();
        Vec3 moveDir = getHorizontalMoveDir(player);

        handleSmoothStep(player, moveDir, jumpDown, shiftDown, inFluid);

        if (ModConfig.fastClimbEnabled && player.onClimbable()) {
            Vec3 dm = player.getDeltaMovement();
            if (!shiftDown) {
                if (jumpDown || (player.input != null && player.input.keyPresses.forward() && player.horizontalCollision)) {
                    player.setDeltaMovement(dm.x, 0.28, dm.z);
                } else if (moveDir == null && dm.y < 0.0) {
                    player.setDeltaMovement(dm.x, 0.0, dm.z);
                }
            }
        }

        if (ModConfig.spiderEnabled && !inFluid && !player.onClimbable()
                && Double.isNaN(smoothStepTargetY)
                && player.horizontalCollision && moveDir != null && !shiftDown) {
            Vec3 dm = player.getDeltaMovement();
            player.setDeltaMovement(dm.x, Math.max(dm.y, 0.22), dm.z);
        }

        if (ModConfig.airStrafeEnabled && !player.onGround() && !inFluid && !player.onClimbable()
                && Double.isNaN(smoothStepTargetY) && !isElytraBouncing(player)) {
            Vec3 dm = player.getDeltaMovement();
            double horizSpeed = Math.hypot(dm.x, dm.z);
            if (moveDir != null) {
                double desired = Math.max(horizSpeed, player.isSprinting() ? 0.28 : 0.21);
                player.setDeltaMovement(moveDir.x * desired, dm.y, moveDir.z * desired);
            } else if (horizSpeed > 0.02) {
                player.setDeltaMovement(dm.x * 0.55, dm.y, dm.z * 0.55);
            }
        }

        if (ModConfig.reverseStepEnabled && !player.onGround()
                && Double.isNaN(smoothStepTargetY)
                && !jumpDown && !inFluid && !player.onClimbable() && !shiftDown
                && player.fallDistance < 2.0F) {
            Vec3 dm = player.getDeltaMovement();
            if ((wasOnGroundLastTick || dm.y < -0.04) && dm.y <= 0.0 && dm.y > -0.34) {
                AABB box = player.getBoundingBox();
                boolean hasFloorBelow = !player.level().noCollision(player, box.move(0.0, -1.5, 0.0))
                        && player.level().noCollision(player, box.move(0.0, -0.04, 0.0));
                if (hasFloorBelow) {
                    player.setDeltaMovement(dm.x, Math.max(-0.34, dm.y - 0.14), dm.z);
                }
            }
        }

    }

    private static void handleSmoothStep(
            LocalPlayer player, Vec3 moveDir, boolean jumpDown, boolean shiftDown, boolean inFluid
    ) {
        if (!ModConfig.stepEnabled || shiftDown || jumpDown || inFluid || player.onClimbable() || moveDir == null) {
            smoothStepTargetY = Double.NaN;
            return;
        }

        Level level = player.level();
        AABB box = player.getBoundingBox();

        if (!Double.isNaN(smoothStepTargetY)) {
            double rem = smoothStepTargetY - player.getY();
            if (rem <= 0.01) {
                smoothStepTargetY = Double.NaN;
                return;
            }
            double lift = Math.min(0.35, rem);
            if (!level.noCollision(player, box.move(0.0, lift, 0.0))) {
                smoothStepTargetY = Double.NaN;
                return;
            }
            double nx = player.getX();
            double nz = player.getZ();
            double ny = player.getY() + lift;

            if (rem <= 0.35) {
                double nudge = 0.08;
                if (level.noCollision(player, box.move(moveDir.x * nudge, lift, moveDir.z * nudge))) {
                    nx += moveDir.x * nudge;
                    nz += moveDir.z * nudge;
                }
                smoothStepTargetY = Double.NaN;
            }

            player.setPos(nx, ny, nz);
            Vec3 dm = player.getDeltaMovement();
            double horiz = Math.max(Math.hypot(dm.x, dm.z), player.isSprinting() ? 0.24 : 0.18);
            player.setDeltaMovement(moveDir.x * horiz, 0.0, moveDir.z * horiz);
            player.resetFallDistance();
            return;
        }

        if (!player.onGround()) {
            return;
        }

        double maxStep = ModConfig.stepHeightTenths / 10.0;
        if (maxStep <= 0.6) {
            return;
        }

        double probe = 0.22;
        if (level.noCollision(player, box.move(moveDir.x * probe, 0.02, moveDir.z * probe))) {
            return;
        }

        for (double dy = 0.625; dy <= maxStep + 0.001; dy += 0.0625) {
            if (!level.noCollision(player, box.move(0.0, dy, 0.0))) {
                break;
            }
            if (level.noCollision(player, box.move(moveDir.x * probe, dy, moveDir.z * probe))) {
                smoothStepTargetY = player.getY() + dy;
                double firstLift = Math.min(0.35, dy);
                player.setPos(player.getX(), player.getY() + firstLift, player.getZ());
                Vec3 dm = player.getDeltaMovement();
                double horiz = Math.max(Math.hypot(dm.x, dm.z), player.isSprinting() ? 0.24 : 0.18);
                player.setDeltaMovement(moveDir.x * horiz, 0.0, moveDir.z * horiz);
                player.resetFallDistance();
                if (dy <= 0.35) {
                    smoothStepTargetY = Double.NaN;
                }
                return;
            }
        }
    }

    private static void handleElytraFeatures(
            LocalPlayer player, boolean jumpDown, boolean midAirJumpPressed, boolean screenOpen
    ) {
        if (player.isPassenger() || player.getAbilities().flying) {
            pitch40Climbing = false;
            pitch40PeakY = Double.NaN;
            return;
        }

        boolean inFluid = player.isInWater() || player.isInLava();

        if (ModConfig.autoElytraSwapEnabled && !screenOpen) {
            handleAutoElytraSwap(player, midAirJumpPressed, inFluid);
        }

        boolean hasElytra = LavaSpoofState.hasUsableElytra(player);

        if (ModConfig.autoDeployEnabled && !player.isFallFlying() && !player.onGround()
                && !inFluid && player.fallDistance >= 3.5F && player.getDeltaMovement().y < -0.35) {
            handleLastMomentAutoDeploy(player);
            hasElytra = LavaSpoofState.hasUsableElytra(player);
        }

        if (ModConfig.elytraBounceEnabled && !screenOpen && jumpDown && !inFluid) {
            if (!hasElytra && ModConfig.autoElytraSwapEnabled) {
                equipElytraNow(player);
                hasElytra = LavaSpoofState.hasUsableElytra(player);
            }
            if (hasElytra) {
                if (player.input != null && player.input.keyPresses.forward()) {
                    player.setSprinting(true);
                }
                if (player.onGround()) {
                    triggerJump(player, false);
                } else if (!player.isFallFlying()) {
                    sendStartGlide(player);
                }
            }
        }

        if (!player.isFallFlying()) {
            hoverAntiKickTicks = 0;
            pitch40Climbing = false;
            pitch40PeakY = Double.NaN;
            return;
        }

        boolean shiftDown = player.input != null && player.input.keyPresses.shift();

        if (ModConfig.elytraPitchEnabled && !ModConfig.elytraControlEnabled
                && !shiftDown && !isElytraBouncing(player)) {
            handleElytraPitch40(player);
        } else {
            pitch40Climbing = false;
            pitch40PeakY = Double.NaN;
        }

        if (ModConfig.elytraControlEnabled) {
            double speed = ModConfig.elytraControlSpeedBps / 20.0;
            Vec3 moveDir = getHorizontalMoveDir(player);
            double vx = moveDir != null ? moveDir.x * speed : 0.0;
            double vz = moveDir != null ? moveDir.z * speed : 0.0;
            double vy;
            if (jumpDown && !shiftDown) {
                vy = speed * 0.65;
                hoverAntiKickTicks = 0;
            } else if (shiftDown && !jumpDown) {
                vy = -speed * 0.65;
                hoverAntiKickTicks = 0;
            } else {
                hoverAntiKickTicks++;
                if (hoverAntiKickTicks >= 40) {
                    hoverAntiKickTicks = 0;
                    vy = -0.04;
                } else {
                    vy = 0.0;
                }
            }
            player.setDeltaMovement(vx, vy, vz);
        } else if (ModConfig.airBrakeEnabled && shiftDown && !FireworkHyperSpeed.isBrakingNow()) {
            Vec3 dm = player.getDeltaMovement();
            double nx = Math.abs(dm.x) < 0.04 ? 0.0 : dm.x * 0.42;
            double nz = Math.abs(dm.z) < 0.04 ? 0.0 : dm.z * 0.42;
            hoverAntiKickTicks++;
            double ny = (hoverAntiKickTicks % 40 == 0) ? -0.04 : (Math.abs(dm.y) < 0.04 ? 0.0 : dm.y * 0.42);
            player.setDeltaMovement(nx, ny, nz);
        } else {
            hoverAntiKickTicks = 0;
        }

        if (ModConfig.autoBoostEnabled && !ModConfig.elytraControlEnabled
                && !ModConfig.elytraPitchEnabled
                && !(ModConfig.airBrakeEnabled && shiftDown)
                && !FireworkHyperSpeed.isBrakingNow()
                && !FireworkHyperSpeed.isPortalLatchedActive()
                && !isElytraBouncing(player)
                && autoBoostCooldown <= 0 && !screenOpen) {
            double speedBps = player.getDeltaMovement().length() * 20.0;
            double threshold = ModConfig.uncapFireworkSpeed && ModConfig.maxFireworkSpeedBps > 0
                    ? Math.max(8.0, ModConfig.maxFireworkSpeedBps * 0.65)
                    : 22.0;
            if (speedBps < threshold) {
                InteractionHand hand = LavaSpoofState.findFireworkHand(player);
                Minecraft mc = Minecraft.getInstance();
                if (hand != null && mc.gameMode != null) {
                    callUseItemInternal(mc.gameMode, player, hand);
                    autoBoostCooldown = 25;
                }
            }
        }

        if (ModConfig.noKineticDamageEnabled) {
            Vec3 dm = player.getDeltaMovement();
            double speedSq = dm.lengthSqr();
            if (speedSq > 0.36) {
                AABB predicted = player.getBoundingBox().move(dm.scale(1.5));
                if (!player.level().noCollision(player, predicted)) {
                    double scale = 0.25 / Math.sqrt(speedSq);
                    player.setDeltaMovement(dm.scale(scale));
                }
            }
        }
    }

    private static void handleElytraPitch40(LocalPlayer player) {
        Vec3 dm = player.getDeltaMovement();
        double speed = dm.length();
        double curY = player.getY();

        if (Double.isNaN(pitch40PeakY)) {
            pitch40PeakY = curY;
            pitch40Climbing = speed >= 1.75;
        }

        if (!pitch40Climbing) {
            player.setXRot(approachAngle(player.getXRot(), 38.0F, 6.0F));
            boolean nearGround = measureDistanceToGround(player, 9.0) <= 8.5;
            if (speed >= 1.82
                    || (curY <= pitch40PeakY - 19.0 && speed >= 1.48)
                    || (nearGround && speed >= 1.05)) {
                pitch40Climbing = true;
            }
        } else {
            player.setXRot(approachAngle(player.getXRot(), -42.0F, 8.0F));
            if (player.getXRot() <= -34.0F && (dm.y <= 0.04 || speed <= 0.72)) {
                pitch40PeakY = curY;
                pitch40Climbing = false;
            }
        }
    }

    private static float approachAngle(float current, float target, float maxStep) {
        float diff = target - current;
        if (Math.abs(diff) <= maxStep) {
            return target;
        }
        return current + Math.signum(diff) * maxStep;
    }

    private static void handleLastMomentAutoDeploy(LocalPlayer player) {
        Vec3 dm = player.getDeltaMovement();
        double fallSpeed = -dm.y;
        double distToGround = measureDistanceToGround(player, 20.0);
        double triggerDist = Math.max(2.6, fallSpeed * 3.8 + 1.4);
        if (distToGround > triggerDist) {
            return;
        }

        if (!LavaSpoofState.hasUsableElytra(player)) {
            equipElytraNow(player);
        }
        if (!LavaSpoofState.hasUsableElytra(player)) {
            return;
        }

        sendStartGlide(player);
        if (distToGround < 3.2) {
            player.setDeltaMovement(dm.x, Math.max(dm.y, -0.22), dm.z);
        }
    }

    private static double measureDistanceToGround(LocalPlayer player, double maxScan) {
        AABB box = player.getBoundingBox();
        for (double d = 0.25; d <= maxScan; d += 0.25) {
            if (!player.level().noCollision(player, box.move(0.0, -d, 0.0))) {
                return d;
            }
        }
        return maxScan + 1.0;
    }

    private static void handleAutoElytraSwap(
            LocalPlayer player, boolean midAirJumpPressed, boolean inFluid
    ) {
        if (swapCooldown > 0
                || player.containerMenu != player.inventoryMenu
                || !player.containerMenu.getCarried().isEmpty()) {
            return;
        }

        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        boolean wearingElytra = chest.has(DataComponents.GLIDER);

        if (!wearingElytra && !inFluid && !player.isFallFlying() && midAirJumpPressed) {
            if (equipElytraNow(player)) {
                swapCooldown = 4;
                sendStartGlide(player);
            }
            return;
        }

        if (wearingElytra && !player.isFallFlying() && groundedTicks >= 3) {
            if (equipChestplateNow(player)) {
                swapCooldown = 4;
            }
        }
    }

    public static boolean equipElytraNow(LocalPlayer player) {
        if (LavaSpoofState.hasUsableElytra(player)) {
            return true;
        }
        if (!InventoryActionManager.canOperateInventory(player)) {
            return false;
        }
        int slot = findUsableElytraSlot(player);
        if (slot != -1 && InventoryActionManager.swapTwoSlots(
                player, slot, 6, InventoryActionManager.PRIO_ELYTRA, false
        )) {
            lastArmorSlot = slot;
            return true;
        }
        return false;
    }

    public static boolean equipChestplateNow(LocalPlayer player) {
        if (!InventoryActionManager.canOperateInventory(player)) {
            return false;
        }
        int slot = findChestplateSlot(player);
        return slot != -1 && InventoryActionManager.swapTwoSlots(
                player, slot, 6, InventoryActionManager.PRIO_ELYTRA, false
        );
    }

    private static int findUsableElytraSlot(LocalPlayer player) {
        for (int i = 0; i < 36; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.has(DataComponents.GLIDER)
                    && (!st.isDamageableItem() || st.getDamageValue() < st.getMaxDamage() - 1)) {
                return i < 9 ? 36 + i : i;
            }
        }
        return -1;
    }

    private static int findChestplateSlot(LocalPlayer player) {
        if (lastArmorSlot >= 9 && lastArmorSlot <= 44) {
            int invIdx = lastArmorSlot >= 36 ? lastArmorSlot - 36 : lastArmorSlot;
            ItemStack st = player.getInventory().getItem(invIdx);
            if (isChestplateItem(st)) {
                return lastArmorSlot;
            }
        }
        for (int i = 0; i < 36; i++) {
            if (isChestplateItem(player.getInventory().getItem(i))) {
                return i < 9 ? 36 + i : i;
            }
        }
        return -1;
    }

    private static boolean isChestplateItem(ItemStack st) {
        if (st.isEmpty() || st.has(DataComponents.GLIDER)) {
            return false;
        }
        Equippable eq = st.get(DataComponents.EQUIPPABLE);
        return eq != null && eq.slot() == EquipmentSlot.CHEST;
    }

    private static boolean isTypingScreen(Screen screen) {
        if (screen instanceof ChatScreen) {
            return true;
        }
        if (screen.getFocused() instanceof EditBox) {
            return true;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox box && box.canConsumeInput()) {
                return true;
            }
        }
        String name = screen.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        return name.contains("sign")
                || name.contains("book")
                || name.contains("commandblock")
                || name.contains("structureblock")
                || name.contains("jigsaw");
    }

    private static void releaseGuiMoveKeys(Minecraft mc) {
        if (mc.options == null) return;
        mc.options.keyUp.setDown(false);
        mc.options.keyDown.setDown(false);
        mc.options.keyLeft.setDown(false);
        mc.options.keyRight.setDown(false);
        mc.options.keyJump.setDown(false);
        mc.options.keySprint.setDown(false);
    }

    private static void syncKeyMapping(KeyMapping mapping) {
        if (mapping == null) return;
        InputConstants.Key key = InputConstants.getKey(mapping.saveString());
        if (key.getType() == InputConstants.Type.KEYBOARD) {
            mapping.setDown(isPhysicalKeyCodeDown(key.getValue()));
        } else {
            mapping.setDown(false);
        }
    }

    private static boolean isPhysicalKeyCodeDown(int keyCode) {
        if (keyCode <= 0 || keyCode == InputConstants.UNKNOWN.getValue()) {
            return false;
        }
        try {
            return InputConstants.isKeyDown(keyCode);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void handleVehicleFeatures(LocalPlayer player, boolean jumpDown) {
        StriderPigFly.tick(player, jumpDown);
        if (StriderPigFly.isControllingVehicle()) {
            boatAntiKickTicks = 0;
            return;
        }
        if (!player.isPassenger()) {
            boatAntiKickTicks = 0;
            return;
        }
        Entity vehicle = player.getVehicle();
        if (vehicle == null || vehicle.getControllingPassenger() != player) {
            return;
        }

        boolean shiftDown = player.input != null && player.input.keyPresses.shift();
        Vec3 moveDir = getHorizontalMoveDir(player);

        if (ModConfig.entitySpeedEnabled && moveDir != null) {
            double speed = 0.35 * (ModConfig.entitySpeedPercent / 100.0);
            Vec3 vdm = vehicle.getDeltaMovement();
            vehicle.setDeltaMovement(moveDir.x * speed, vdm.y, moveDir.z * speed);
        }

        if (ModConfig.boatFlyEnabled) {
            Vec3 vdm = vehicle.getDeltaMovement();
            double horizSpeed = ModConfig.entitySpeedEnabled ? 0.35 * (ModConfig.entitySpeedPercent / 100.0) : 0.45;
            double vx = moveDir != null ? moveDir.x * horizSpeed : vdm.x * 0.6;
            double vz = moveDir != null ? moveDir.z * horizSpeed : vdm.z * 0.6;
            double vy;
            if (jumpDown && !shiftDown) {
                vy = 0.35;
                boatAntiKickTicks = 0;
            } else if (shiftDown && !jumpDown) {
                vy = -0.35;
                boatAntiKickTicks = 0;
            } else {
                boatAntiKickTicks++;
                if (boatAntiKickTicks >= 35) {
                    boatAntiKickTicks = 0;
                    vy = -0.04;
                } else {
                    vy = 0.0;
                }
            }
            vehicle.setDeltaMovement(vx, vy, vz);
            vehicle.resetFallDistance();
        }
    }

    public static void sendStartGlide(LocalPlayer player) {
        if (ModConfig.moveFixEnabled) {
            // GrimAC 2.3.75 ElytraB/C/F: корректный импульс jump=false -> jump=true + START_FALL_FLYING
            ElytraRecast.requestSafeDeploy(player);
            return;
        }
        player.connection.send(new ServerboundMovePlayerPacket.Pos(
                player.getX(), player.getY(), player.getZ(), false, false
        ));
        player.connection.send(new ServerboundPlayerCommandPacket(
                player,
                ServerboundPlayerCommandPacket.Action.START_FALL_FLYING
        ));
        player.setOnGround(false);
        player.startFallFlying();
    }

    public static void triggerJump(LocalPlayer player, boolean allowHighJump) {
        double jumpY = 0.42;
        if (allowHighJump && ModConfig.highJumpEnabled) {
            jumpY *= (ModConfig.highJumpPercent / 100.0);
        }
        Vec3 dm = player.getDeltaMovement();
        double dx = dm.x;
        double dz = dm.z;
        if (player.isSprinting()) {
            double rad = Math.toRadians(player.getYRot());
            dx -= Math.sin(rad) * 0.2;
            dz += Math.cos(rad) * 0.2;
        }
        player.setDeltaMovement(dx, jumpY, dz);
        player.setOnGround(false);
    }

    public static Vec3 getHorizontalMoveDir(LocalPlayer player) {
        if (player.input == null) {
            return null;
        }
        double forward = (player.input.keyPresses.forward() ? 1.0 : 0.0)
                - (player.input.keyPresses.backward() ? 1.0 : 0.0);
        double strafe = (player.input.keyPresses.left() ? 1.0 : 0.0)
                - (player.input.keyPresses.right() ? 1.0 : 0.0);
        if (forward == 0.0 && strafe == 0.0) {
            return null;
        }

        float yaw = player.getYRot();
        double rad = Math.toRadians(yaw);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);

        double x = strafe * cos - forward * sin;
        double z = forward * cos + strafe * sin;
        double len = Math.hypot(x, z);
        return len > 1.0e-6 ? new Vec3(x / len, 0.0, z / len) : null;
    }
}
