package net.beamex.shamaschizm.stylite.arena;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
/** Stationary world-space spell: jumping clears the chain; it never follows the player's feet. */
public final class BindingRing extends Entity {
 private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(BindingRing.class,EntityDataSerializers.INT);
 private UUID owner;
 private final Map<UUID,Vec3> previous=new HashMap<>();
 private final Set<UUID> affected=new HashSet<>();
 public BindingRing(EntityType<? extends BindingRing> type,Level level){super(type,level);noPhysics=true;}
 public boolean hurtServer(ServerLevel level,net.minecraft.world.damagesource.DamageSource source,float damage){return false;}
 public void configure(UUID boss,Vec3 feet){owner=boss;setPos(feet.add(0,.12,0));}
 public float age(float partial){return entityData.get(AGE)+partial;}
 protected void defineSynchedData(SynchedEntityData.Builder b){b.define(AGE,0);}
 public void tick(){super.tick();if(!(level() instanceof ServerLevel l))return;
  if(owner==null||!(l.getEntity(owner) instanceof net.beamex.shamaschizm.stylite.Stylite boss)||!boss.isAlive()||!boss.aggressive()){discard();return;}
  int age=entityData.get(AGE);if(age==0)net.beamex.shamaschizm.stylite.StyliteAudio.binding(l,position());if(age>=ArenaMath.BIND_TICKS){discard();return;}
  double r=ArenaMath.radius(age),next=ArenaMath.radius(age+1);
  for(var p:l.players()){
   if(!p.isAlive()||p.isSpectator()||p.distanceToSqr(position())>100)continue;
   Vec3 now=p.position(),old=previous.getOrDefault(p.getUUID(),now);previous.put(p.getUUID(),now);
   double before=Math.hypot(old.x-getX(),old.z-getZ()),after=Math.hypot(now.x-getX(),now.z-getZ());
   if(!affected.contains(p.getUUID())&&ArenaMath.touches(before,after,r,next,old.y,now.y,p.getBbHeight(),getY(),p.getBbWidth()*.5+.09)){
    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,120,5,false,true,true));affected.add(p.getUUID());
   }
  }
  entityData.set(AGE,age+1);
 }
 protected void addAdditionalSaveData(ValueOutput out){}
 protected void readAdditionalSaveData(ValueInput in){discard();}
}
