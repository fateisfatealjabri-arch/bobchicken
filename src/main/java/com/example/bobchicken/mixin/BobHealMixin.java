package com.example.bobchicken.mixin;

import com.example.bobchicken.BobChicken;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.chicken.Chicken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class BobHealMixin {
    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void cancelNormalHealingOnBob(float amount, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Chicken && self.entityTags().contains(BobChicken.BOB_TAG)) {
            ci.cancel();
        }
    }
}
