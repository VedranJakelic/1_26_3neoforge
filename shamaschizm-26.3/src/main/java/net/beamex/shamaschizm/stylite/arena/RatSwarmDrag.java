package net.beamex.shamaschizm.stylite.arena;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
/** One bounded nudge per touching player, never one impulse for every rat. */
@EventBusSubscriber(modid="shamaschizm")
public final class RatSwarmDrag {
 @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
  if(!(event.getEntity() instanceof ServerPlayer player)||!player.isAlive()||player.isSpectator()||player.getAbilities().flying)return;
  if(Arena1Zones.get(player.level()).at(player.blockPosition())==null)return;
  var contact=player.getBoundingBox().inflate(.10,0,.10);
  Vec3 total=Vec3.ZERO;int count=0;
  for(ArenaRat rat:player.level().getEntitiesOfClass(ArenaRat.class,contact,r->r.isAlive()&&!r.inTornado())){
   Vec3 v=rat.getDeltaMovement().multiply(1,0,1);
   if(v.horizontalDistanceSqr()<.0001)continue;
   total=total.add(v.normalize());count++;
  }
  if(count==0||total.horizontalDistanceSqr()<.0001)return;
  Vec3 direction=total.normalize(),motion=player.getDeltaMovement();
  double along=motion.x*direction.x+motion.z*direction.z;
  double impulse=Math.min(.018,Math.max(0,.10-along));
  if(impulse<=0)return;
  player.setDeltaMovement(motion.add(direction.scale(impulse)));player.needsSync=true;
  player.connection.send(new ClientboundSetEntityMotionPacket(player));
 }
 private RatSwarmDrag(){}
}
