package net.beamex.shamaschizm.stylite.arena.mixin;
import net.beamex.shamaschizm.stylite.arena.Arena1Activity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Stop before Forge tick listeners, AI, movement and entity age advance. */
@Mixin(ServerLevel.class)
public abstract class ArenaEntityTickMixin {
 @Inject(method="tickNonPassenger",at=@At("HEAD"),cancellable=true)
 private void arenaEntity(Entity entity,CallbackInfo ci){if(Arena1Activity.frozen(entity))ci.cancel();}
 @Inject(method="tickPassenger",at=@At("HEAD"),cancellable=true)
 private void arenaPassenger(Entity vehicle,Entity passenger,CallbackInfo ci){if(Arena1Activity.frozen(passenger))ci.cancel();}
}
