package org.lavaelytraunfix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import org.lavaelytraunfix.AutoWindCharge;
import org.lavaelytraunfix.ElytraRecast;
import org.lavaelytraunfix.GrimModules;
import org.lavaelytraunfix.SnapTap;
import org.lavaelytraunfix.core.InventoryActionManager;
import org.lavaelytraunfix.core.RotationManager;
import org.lavaelytraunfix.core.SprintController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "NEW", target = "(ZZZZZZZ)Lnet/minecraft/world/entity/player/Input;"),
            require = 0
    )
    private Input modifyKeyboardInput(Input original) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc != null ? mc.player : null;

        Input res = SnapTap.apply(original);
        // 0. Аварийная 1-тиковая пауза WASD/Shift/Sprint для GrimAC 2.3.75 MultiActionsC (AutoTotem из инвентаря)
        if (res != null && InventoryActionManager.shouldFreezeMoveInputForClick()) {
            res = new Input(false, false, false, false, res.jump(), false, false);
        }
        // 1. Нативный MoveFix (Silent/Strict): пересчитываем WASD до SprintController, чтобы спринт совпадал с GrimAC
        res = RotationManager.remapKeyboardInput(player, res);
        // 2. Ванильный SprintController (учитывает уже пересчитанный forward)
        res = SprintController.modifyInput(res);
        // 3. Прыжки (WindHop / GrimNoFall / JumpReset)
        if (res != null) {
            boolean forceJump = GrimModules.consumeGrimNoFallJump()
                    || GrimModules.consumeJumpReset(player);
            if (AutoWindCharge.shouldHoldJump() && res.jump()) {
                res = new Input(
                        res.forward(), res.backward(), res.left(), res.right(),
                        false, res.shift(), res.sprint()
                );
            } else if (forceJump && !res.jump()) {
                res = new Input(
                        res.forward(), res.backward(), res.left(), res.right(),
                        true, res.shift(), res.sprint()
                );
            }
        }
        // 4. GrimAC 2.3.75 ElytraB импульс jump (jump=false -> jump=true + START_FALL_FLYING)
        res = ElytraRecast.applyGlideJumpPulse(player, res);
        return res;
    }
}
