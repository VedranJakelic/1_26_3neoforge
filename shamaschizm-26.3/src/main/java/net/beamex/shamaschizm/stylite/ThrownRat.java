package net.beamex.shamaschizm.stylite;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.core.particles.DustParticleOptions;
public final class ThrownRat extends net.minecraft.world.entity.projectile.Projectile {

 public ThrownRat(EntityType<? extends ThrownRat> type,Level level){super(type,level);setNoGravity(true);}
 public void launch(Entity owner,Vec3 start,Vec3 target){setOwner(owner);setPos(start);setDeltaMovement(target.subtract(start).normalize().scale(.95));updateRotation();}
 @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder){}
 @Override public void tick(){
  super.tick();
  Vec3 velocity=getDeltaMovement();
  if(!Double.isFinite(velocity.lengthSqr())){discard();return;}
  Vec3 start=position(),end=start.add(velocity);
  if(level() instanceof ServerLevel server){
   if(tickCount>60){discard();return;}
   var block=level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
   if(block.getType()!=HitResult.Type.MISS)end=block.getLocation();
   var hit=ProjectileUtil.getEntityHitResult(level(),this,start,end,getBoundingBox().expandTowards(velocity).inflate(.3),e->e instanceof LivingEntity&&e!=getOwner()&&e.isAlive()&&!(e instanceof Player p&&p.isSpectator()),.25F);
   if(hit!=null){pop(server,hit.getLocation(),hit.getEntity());return;}
   if(block.getType()!=HitResult.Type.MISS){pop(server,end,null);return;}
  }
  // A true projectile: neither mob travel/friction nor a client-only zero velocity.
  setPos(end);updateRotation();
 }
 private void pop(ServerLevel level,Vec3 p,Entity victim){
  level.sendParticles(new DustParticleOptions(0xC51625,1.2F),p.x,p.y,p.z,55,.28,.28,.28,.08);
  level.playSound(null,p.x,p.y,p.z,net.beamex.shamaschizm.rat.RatRegistration.SPLAT,net.minecraft.sounds.SoundSource.HOSTILE,1,1);
  if(victim instanceof Player player){player.addEffect(new MobEffectInstance(MobEffects.NAUSEA,80,0));player.addEffect(new MobEffectInstance(MobEffects.WITHER,80,0));}
  discard();
 }
}
