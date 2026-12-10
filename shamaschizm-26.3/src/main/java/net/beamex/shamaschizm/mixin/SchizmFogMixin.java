package net.beamex.shamaschizm.mixin;
import net.beamex.shamaschizm.world.Schizm;
import net.beamex.shamaschizm.world.atmosphere.SchizmFog;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Atmospheric fog only: water, lava, blindness and darkness keep their own rules. */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class SchizmFogMixin {
 @Inject(method="setupFog",at=@At("TAIL"))
 private void shamaschizm$depthFog(FogData data,Camera camera,ClientLevel level,float distance,DeltaTracker delta,CallbackInfo ci){
  if(!net.beamex.shamaschizm.client.SchizmFogOptions.enabled() || !level.dimension().equals(Schizm.KEY))return;
  data.environmentalStart=8;
  data.environmentalEnd=SchizmFog.end(camera.position().y);
 }
}
