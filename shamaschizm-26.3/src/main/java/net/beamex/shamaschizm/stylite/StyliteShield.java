package net.beamex.shamaschizm.stylite;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
/** Server-authoritative swept spherical barrier; no collision boxes or portal mixins. */
@EventBusSubscriber(modid="shamaschizm")
public final class StyliteShield {
 public static final double RADIUS=2.1, HEIGHT=1.6;
 @SubscribeEvent public static void intercept(EntityTickEvent.Pre event){
  if(!(event.getEntity() instanceof Projectile shot)||!(shot.level() instanceof ServerLevel level)||!shot.isAlive())return;
  Vec3 from=shot.position(),velocity=shot.getDeltaMovement();double speed2=velocity.lengthSqr();
  if(speed2<1e-8)return;
  Stylite closest=null;Vec3 hit=null;double best=2;
  for(Stylite mob:level.getEntitiesOfClass(Stylite.class,new AABB(from,from.add(velocity)).inflate(RADIUS+HEIGHT),Stylite::shielded)){
   if(shot.getOwner()==mob)continue;
   Vec3 center=mob.position().add(0,HEIGHT,0),offset=from.subtract(center);
   double b=offset.dot(velocity),c=offset.lengthSqr()-RADIUS*RADIUS;
   if(b>=0)continue; // outgoing shots, including ones just reflected, leave freely
   double disc=b*b-speed2*c;if(disc<0)continue;
   double t=c<=0?0:(-b-Math.sqrt(disc))/speed2;
   if(t<0||t>1||t>=best)continue;
   Vec3 point=from.add(velocity.scale(t));
   if(level.clip(new ClipContext(from,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,shot)).getType()!=HitResult.Type.MISS)continue;
   closest=mob;hit=point;best=t;
  }
  if(closest==null)return;
  Vec3 center=closest.position().add(0,HEIGHT,0),normal=hit.subtract(center).normalize();
  if(normal.lengthSqr()<1e-8)normal=velocity.normalize().scale(-1);
  Vec3 reflected=velocity.subtract(normal.scale(2*velocity.dot(normal)));
  var owner=shot.getOwner();if(owner instanceof net.minecraft.world.entity.player.Player player)closest.provoke(player);shot.deflect(ProjectileDeflection.REVERSE,closest,null,false,1F);
  shot.setOwner(owner);shot.setDeltaMovement(reflected);
  shot.setPos(center.add(normal.scale(RADIUS+.08)));shot.needsSync=true;
 }
 private StyliteShield(){}
}
