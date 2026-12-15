package net.beamex.shamaschizm.mixin;

import net.beamex.shamaschizm.providence.ProvidenceClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ClientLevel.class)
public abstract class BloodSplashMixin {
    @ModifyArg(method="tickWeatherEffects()V",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"),index=0)
    private ParticleOptions shamaschizm$bloodSplash(ParticleOptions original) {
        return original==ParticleTypes.RAIN && ProvidenceClient.bloodStorm((ClientLevel)(Object)this)
            ? new DustParticleOptions(0xB30610,.42F) : original;
    }
}
