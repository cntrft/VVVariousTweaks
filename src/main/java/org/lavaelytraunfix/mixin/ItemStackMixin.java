package org.lavaelytraunfix.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.lavaelytraunfix.UtilityModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    @Inject(method = "finishUsingItem", at = @At("HEAD"), require = 0)
    private void onFinishUsingItem(Level level, LivingEntity entity, CallbackInfoReturnable<ItemStack> cir) {
        if (entity == net.minecraft.client.Minecraft.getInstance().player) {
            UtilityModules.onFinishUsingItem((ItemStack) (Object) this);
        }
    }
}
