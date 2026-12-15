package net.beamex.shamaschizm.mixin;

import net.beamex.shamaschizm.providence.Birthright;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class ProvidenceLaunchMixin {
    // LocalPlayer uses this result to send START_FALL_FLYING. The server independently checks it.
    @Inject(method="tryToStartFallFlying()Z", at=@At("HEAD"), cancellable=true)
    private void shamaschizm$launch(CallbackInfoReturnable<Boolean> result) {
        Player p=(Player)(Object)this;
        if (!p.isFallFlying() && Birthright.canFly(p)) {
            p.startFallFlying();
            result.setReturnValue(true);
        }
    }
}
