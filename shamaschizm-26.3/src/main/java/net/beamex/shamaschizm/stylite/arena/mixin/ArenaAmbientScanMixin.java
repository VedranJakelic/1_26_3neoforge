package net.beamex.shamaschizm.stylite.arena.mixin;
import net.beamex.shamaschizm.stylite.arena.Arena1Activity;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets={"net.beamex.shamaschizm.earthworm.SchizmBugSpawning","net.beamex.shamaschizm.wisdom.WisdomSpawning","net.beamex.shamaschizm.livingsmoke.LivingSmokeSpawning","net.beamex.shamaschizm.jewelfish.JewelfishSpawning"},remap=false)
public abstract class ArenaAmbientScanMixin {
 @Inject(method="tick",at=@At("HEAD"),cancellable=true,remap=false)
 private static void arenaOnly(LevelTickEvent.Post event,CallbackInfo ci){if(Arena1Activity.exclusive(event.getLevel()))ci.cancel();}
}
