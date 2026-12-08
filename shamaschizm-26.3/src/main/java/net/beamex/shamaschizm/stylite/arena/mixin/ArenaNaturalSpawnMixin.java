package net.beamex.shamaschizm.stylite.arena.mixin;
import net.beamex.shamaschizm.stylite.arena.Arena1Activity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(NaturalSpawner.class)
public abstract class ArenaNaturalSpawnMixin {
 @Redirect(method="createState",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getAllEntities()Ljava/lang/Iterable;"))
 private static Iterable<net.minecraft.world.entity.Entity> skipOutsideCensus(ServerLevel level){return Arena1Activity.exclusive(level)?java.util.List.of():level.getAllEntities();}
 @Inject(method="spawnForChunk",at=@At("HEAD"),cancellable=true)
 private static void arenaOnly(ServerLevel level,LevelChunk chunk,NaturalSpawner.SpawnState state,java.util.List<?> categories,CallbackInfo ci){if(Arena1Activity.exclusive(level))ci.cancel();}
}
