package org.lavaelytraunfix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lavaelytraunfix.GrimModules;
import org.lavaelytraunfix.LavaSpoofState;
import org.lavaelytraunfix.ModConfig;
import org.lavaelytraunfix.core.RotationManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "isInWater", at = @At("HEAD"), cancellable = true)
    private void spoofWaterForRiptide(CallbackInfoReturnable<Boolean> cir) {
        if (LavaSpoofState.spoofInWaterForRiptide && (Object) this instanceof LocalPlayer) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void disableEntityPush(Entity other, CallbackInfo ci) {
        if (ModConfig.noCollisionEnabled
                && ((Object) this instanceof LocalPlayer || other instanceof LocalPlayer)) {
            ci.cancel();
        }
    }

    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void disableBlockSlowdown(BlockState state, Vec3 motionMultiplier, CallbackInfo ci) {
        if (ModConfig.noSlowEnabled && ModConfig.noSlowBlocksEnabled && (Object) this instanceof LocalPlayer) {
            ci.cancel();
        }
    }

    @Inject(method = "getBlockSpeedFactor", at = @At("RETURN"), cancellable = true)
    private void disableSoulSandHoneySlow(CallbackInfoReturnable<Float> cir) {
        if (ModConfig.noSlowEnabled
                && ModConfig.noSlowBlocksEnabled
                && (Object) this instanceof LocalPlayer
                && cir.getReturnValueF() < 1.0F) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "maxUpStep", at = @At("RETURN"), cancellable = true)
    private void applyBoatStepHeight(CallbackInfoReturnable<Float> cir) {
        Entity self = (Entity) (Object) this;
        if (ModConfig.entityStepEnabled && self.getControllingPassenger() instanceof LocalPlayer) {
            if (cir.getReturnValueF() < 1.1F) {
                cir.setReturnValue(1.1F);
            }
        }
    }

    @WrapOperation(
            method = "moveRelative",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getYRot()F"),
            require = 0
    )
    private float redirectMoveRelativeYaw(Entity instance, Operation<Float> original) {
        if (instance instanceof LocalPlayer player && RotationManager.isMoveFixActive(player)) {
            return RotationManager.getCurrentYaw();
        }
        return original.call(instance);
    }

    @ModifyVariable(method = "moveRelative", at = @At("HEAD"), argsOnly = true)
    private Vec3 modifyRelativeMovement(Vec3 relative) {
        if (!((Object) this instanceof LocalPlayer player)
                || player.input == null
                || player.isPassenger()) {
            return relative;
        }

        Vec3 result = relative;
        boolean boostSneak = ModConfig.fastSneakEnabled && player.isShiftKeyDown();
        boolean allowNoSlow = ModConfig.noSlowEnabled
                && (ModConfig.noSlowMode == 0 || GrimModules.noSlowAllowThisTick);
        boolean boostItem = allowNoSlow && player.isUsingItem()
                && (!player.isShiftKeyDown() || ModConfig.fastSneakEnabled);
        if ((boostSneak || boostItem) && (result.x * result.x + result.z * result.z >= 1.0e-6)) {
            double rx = (player.input.keyPresses.left() ? 1.0 : 0.0) - (player.input.keyPresses.right() ? 1.0 : 0.0);
            double rz = (player.input.keyPresses.forward() ? 1.0 : 0.0) - (player.input.keyPresses.backward() ? 1.0 : 0.0);
            if (rx != 0.0 || rz != 0.0) {
                result = new Vec3(rx * 0.98, result.y, rz * 0.98);
            }
        }

        return result;
    }
}
