package net.beamex.shamaschizm.stylite.arena;
import java.util.*;
import net.beamex.shamaschizm.stylite.Stylite;
import net.minecraft.server.level.*;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
public final class StyliteEncounter {
 private final Stylite boss;
 private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("The Stylite"),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
 private Arena1Zones.Zone zone;private boolean wave;private int remaining,emitted,empty,phaseTicks,spellCooldown,bindingCredit,lightningCooldown,tornadoCooldown,beckonCooldown;private int swarmRefresh;
 public StyliteEncounter(Stylite boss){this.boss=boss;}
 public boolean wave(){return wave;}
 public void stopTracking(ServerPlayer player){bar.removePlayer(player);}
 public void clear(){bar.removeAllPlayers();wave=false;remaining=0;phaseTicks=0;bindingCredit=0;spellCooldown=40;lightningCooldown=0;tornadoCooldown=0;beckonCooldown=0;}
 public void tick(ServerLevel level){
  if(zone==null||boss.tickCount%40==0)zone=Arena1Zones.get(level).at(net.minecraft.core.BlockPos.containing(boss.arenaOrigin()));
  if(zone==null)return;
  var players=level.players().stream().filter(p->p.isAlive()&&!p.isSpectator()&&zone.box().isInside(p.blockPosition())).toList();
  for(var p:new ArrayList<>(bar.getPlayers()))if(!players.contains(p)||!boss.aggressive())bar.removePlayer(p);
  if(boss.aggressive()){bar.setProgress(boss.getHealth()/boss.getMaxHealth());for(var p:players)bar.addPlayer(p);}
  if(players.isEmpty()){
   if(++empty>=400){clear();boss.calm();phaseTicks=0;}
   return;
  }
  empty=0;
  if(boss.secondPhase()&&!wave){wave=true;swarmRefresh=0;}
  Vec3 exit=Vec3.atBottomCenterOf(zone.exit());
  double dx=exit.x-boss.arenaOrigin().x,dz=exit.z-boss.arenaOrigin().z;
  Vec3 outward=Math.abs(dx)>=Math.abs(dz)?new Vec3(Math.signum(dx),0,0):new Vec3(0,0,Math.signum(dz));
  double length=Math.abs(dx)>=Math.abs(dz)?Math.abs(dx):Math.abs(dz);
  double mouthDistance=Math.min(24,Math.max(1,length-2));
  Vec3 mouth=outward.x!=0?new Vec3(boss.arenaOrigin().x+outward.x*mouthDistance,exit.y,exit.z):new Vec3(exit.x,exit.y,boss.arenaOrigin().z+outward.z*mouthDistance);
  for(var player:players){
   Vec3 delta=player.position().subtract(mouth);double along=delta.dot(outward),side=Math.abs(delta.x*outward.z-delta.z*outward.x);
   if(along>=-6&&along<=length-mouthDistance+3&&side<=5&&Math.abs(delta.y)<=4){
    if(!wave){wave=true;remaining=0;emitted=0;swarmRefresh=0;}
    // The approach summons rats; crossing the last two blocks provokes the boss.
    if(along>=-2&&side<=2.5)boss.provoke(player);
   }
  }
  // Count this boss's living rats once per second; maintain a population, not a lifetime spawn budget.
  if(wave&&--swarmRefresh<=0){
   int alive=level.getEntitiesOfClass(ArenaRat.class,zone.bounds().inflate(4),r->r.isAlive()&&r.belongsTo(boss.getUUID())).size();
   remaining=ArenaSpellMath.swarmDeficit(alive);swarmRefresh=20;
  }
  if(wave&&remaining>0&&boss.tickCount%2==0){
   for(int i=0;i<3&&remaining>0;i++){
    Vec3 side=new Vec3(-outward.z,0,outward.x);
    Vec3 probe=mouth.add(outward.scale(1.5+(emitted%3)*.65)).add(side.scale((emitted%3-1)*.65)).add(0,2,0);
    if(!level.hasChunkAt(net.minecraft.core.BlockPos.containing(probe)))break;
    var floor=level.clip(new ClipContext(probe,probe.add(0,-6,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,boss));
    if(floor.getType()!=HitResult.Type.BLOCK)break;
    var rat=ArenaRegistration.RAT.create(level,EntitySpawnReason.TRIGGERED);if(rat==null)break;
    Vec3 at=floor.getLocation().add(0,.02,0);rat.setPos(at);rat.configure(boss,emitted,mouth.subtract(outward.scale(3)));
    if(!level.noCollision(rat,rat.getBoundingBox())||!level.addFreshEntity(rat))break;
    emitted=(emitted+1)%210;remaining--;
   }
  }
  if(!boss.aggressive())return;
  if(boss.secondPhase()){
   if(boss.animation()!=1)boss.setAnimation(1);
   if(boss.elapsed(0)>=Stylite.LENGTH[1]+.4F)mobilePhase(level,players,exit);
   return;
  }
  if(boss.elapsed(0)<Stylite.LENGTH[boss.animation()]+.4F)return;
  phaseTicks++;
  if(spellCooldown>0)spellCooldown--;
  if(boss.animation()==2){
   // Aggregate rate is online player count / two seconds; targets must be in this arena.
   bindingCredit+=level.getServer().getPlayerList().getPlayerCount();
   while(bindingCredit>=40){cast(level,choose(level,players,exit));bindingCredit-=40;}
   if(spellCooldown==0){
    var target=choose(level,players,exit);Vec3 probe=target.position().add(level.getRandom().nextDouble()*4-2,2,level.getRandom().nextDouble()*4-2);
    var floor=level.clip(new ClipContext(probe,probe.add(0,-6,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,boss));
    if(floor.getType()==HitResult.Type.BLOCK&&zone.box().isInside(net.minecraft.core.BlockPos.containing(floor.getLocation())))ArenaSpell.spawn(level,boss,floor.getLocation(),false);
    spellCooldown=100;
   }
  }else if(boss.animation()==1&&spellCooldown==0&&!boss.throwing()&&!boss.pointing()){
   var target=choose(level,players,exit);
   // Aim at a rat-populated patch nearest the chosen player, even if they stand in the empty center.
   var rats=level.getEntitiesOfClass(ArenaRat.class,zone.bounds(),r->r.isAlive()&&r.belongsTo(boss.getUUID())&&!r.inTornado());
   var nearest=rats.stream().min(java.util.Comparator.comparingDouble(r->r.distanceToSqr(target))).orElse(null);
   if(nearest!=null){Vec3 spot=nearest.position();if(ArenaSpell.spawn(level,boss,spot,true))boss.pointAt(spot);}
   spellCooldown=180;
  }
  if(phaseTicks>=(boss.animation()==2?200:240)&&!boss.throwing()&&!boss.pointing()){
   boss.setAnimation(boss.animation()==2?1:2);phaseTicks=0;bindingCredit=0;spellCooldown=40;
  }
 }
 private void mobilePhase(ServerLevel level,java.util.List<ServerPlayer> players,Vec3 exit){
  var nearest=players.stream().min(java.util.Comparator.comparingDouble(boss::distanceToSqr)).orElseThrow();
  Vec3 toward=nearest.position().subtract(boss.position()).multiply(1,0,1);
  if(!boss.throwing()&&toward.lengthSqr()>.01){
   float desired=(float)Math.toDegrees(Math.atan2(-toward.x,toward.z));
   boss.setYRot(net.minecraft.util.Mth.rotLerp(.15F,boss.getYRot(),desired));boss.setYBodyRot(boss.getYRot());boss.setYHeadRot(boss.getYRot());
  }
  if(boss.onGround()&&toward.lengthSqr()<14*14&&toward.lengthSqr()>.01){
   Vec3 away=toward.normalize().scale(-1);
   // Try backward, then diagonal retreats; collision and floor probes avoid walls and ledges.
   for(double angle:new double[]{0,.6,-.6,1.1,-1.1}){
    Vec3 step=away.yRot((float)angle).scale(.13),next=boss.position().add(step);
    if(!zone.box().isInside(net.minecraft.core.BlockPos.containing(next)))continue;
    if(!level.noCollision(boss,boss.getBoundingBox().move(step)))continue;
    var floor=level.clip(new ClipContext(next.add(0,.15,0),next.add(0,-.55,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,boss));
    if(floor.getType()!=HitResult.Type.BLOCK)continue;
    boss.move(MoverType.SELF,step);boss.setDeltaMovement(step.x,boss.getDeltaMovement().y,step.z);break;
   }
  }
  bindingCredit+=2*level.getServer().getPlayerList().getPlayerCount();
  while(bindingCredit>=40){cast(level,choose(level,players,exit));bindingCredit-=40;}
  if(--lightningCooldown<=0){
   var target=choose(level,players,exit);Vec3 probe=target.position().add(0,2,0);
   var floor=level.clip(new ClipContext(probe,probe.add(0,-6,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,boss));
   if(floor.getType()==HitResult.Type.BLOCK)ArenaSpell.spawn(level,boss,floor.getLocation(),false);
   lightningCooldown=50;
  }
  if(--tornadoCooldown<=0&&!boss.throwing()){
   var rats=level.getEntitiesOfClass(ArenaRat.class,zone.bounds(),r->r.isAlive()&&r.belongsTo(boss.getUUID())&&!r.inTornado());
   var rat=rats.stream().min(java.util.Comparator.comparingDouble(r->r.distanceToSqr(nearest))).orElse(null);
   if(rat!=null&&ArenaSpell.spawn(level,boss,rat.position(),true))boss.pointAt(rat.position());
   tornadoCooldown=90;
  }
  if(--beckonCooldown<=0&&!boss.throwing()&&!boss.pointing()){
   Vec3 between=boss.position().add(toward.scale(.5));
   var spells=level.getEntitiesOfClass(ArenaSpell.class,zone.bounds().inflate(4),e->e.tornado()&&e.belongsTo(boss.getUUID()));
   if(!spells.isEmpty())boss.beckonAt(between);
   beckonCooldown=50;
  }
  Vec3 between=boss.position().add(toward.scale(.5));
  for(var spell:level.getEntitiesOfClass(ArenaSpell.class,zone.bounds().inflate(4),e->e.tornado()&&e.belongsTo(boss.getUUID())))spell.beckon(between);
 }
 private ServerPlayer choose(ServerLevel level,java.util.List<ServerPlayer> players,Vec3 exit){
  double total=0;for(var p:players)total+=ArenaSpellMath.targetWeight(p.position().distanceTo(exit));
  double roll=level.getRandom().nextDouble()*total;
  for(var p:players){roll-=ArenaSpellMath.targetWeight(p.position().distanceTo(exit));if(roll<=0)return p;}
  return players.getLast();
 }
 private void cast(ServerLevel level,ServerPlayer player){
  // Find the ground under a jumping player; the spell must not chase their feet upwards.
  Vec3 from=player.position().add(0,.1,0);
  var floor=level.clip(new ClipContext(from,from.add(0,-5,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
  if(floor.getType()!=HitResult.Type.BLOCK)return;
  BindingRing ring=ArenaRegistration.RING.create(level,EntitySpawnReason.TRIGGERED);
  if(ring!=null){ring.configure(boss.getUUID(),floor.getLocation());level.addFreshEntity(ring);}
 }
 public void save(ValueOutput out){out.putBoolean("StyliteRatWave",wave);out.putInt("StyliteRatsRemaining",remaining);out.putInt("StyliteRatsEmitted",emitted);}
 public void load(ValueInput in){wave=in.getBooleanOr("StyliteRatWave",false);remaining=0;swarmRefresh=0;emitted=Math.floorMod(in.getIntOr("StyliteRatsEmitted",0),210);}
}
