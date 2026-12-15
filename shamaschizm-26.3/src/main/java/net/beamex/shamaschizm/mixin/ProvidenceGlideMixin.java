package net.beamex.shamaschizm.mixin;

import net.beamex.shamaschizm.providence.Birthright;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(LivingEntity.class)
public abstract class ProvidenceGlideMixin {
    @Inject(method="canGlide()Z", at=@At("HEAD"), cancellable=true)
    private void shamaschizm$wings(CallbackInfoReturnable<Boolean> result) {
        if ((Object)this instanceof Player p && Birthright.canFly(p)) result.setReturnValue(true);
    }

    // Vanilla randomly damages an equipped glider every second. Natural wings have no slot.
    @Inject(method="updateFallFlying()V", at=@At("HEAD"), cancellable=true)
    private void shamaschizm$naturalFlight(CallbackInfo ci) {
        if (!((Object)this instanceof Player p) || !Birthright.winged(p)) return;
        ci.cancel();
        p.checkFallDistanceAccumulation();
        if (p.level().isClientSide()) return;
        if (!Birthright.canFly(p)) p.stopFallFlying();
        else if ((p.getFallFlyingTicks()+1)%10 == 0) p.gameEvent(GameEvent.ELYTRA_GLIDE);
    }
}
