package org.lavaelytraunfix.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.lavaelytraunfix.ModConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Screen.class)
public abstract class ScreenMixin {

    @Inject(method = "isAllowedInPortal", at = @At("HEAD"), cancellable = true, require = 0)
    private void allowScreenInPortal(CallbackInfoReturnable<Boolean> cir) {
        if (ModConfig.portalGuiEnabled) {
            cir.setReturnValue(true);
        }
    }
}
