package com.aliahmed.stones.mixin;

import com.aliahmed.stones.StonesClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Best-effort cyan sky. Two descriptors are targeted because the return type
 * of getSkyColor differs between versions; whichever does not exist is skipped (require = 0).
 */
@Mixin(ClientLevel.class)
public class ClientLevelMixin {

    @Inject(method = "getSkyColor(Lnet/minecraft/world/phys/Vec3;F)I",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void stones$skyInt(Vec3 cameraPos, float partialTick, CallbackInfoReturnable<Integer> cir) {
        if (StonesClient.SKY_ON) cir.setReturnValue(0xFF26E6FF);
    }

    @Inject(method = "getSkyColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void stones$skyVec(Vec3 cameraPos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (StonesClient.SKY_ON) cir.setReturnValue(new Vec3(0.15, 0.9, 1.0));
    }
}
