package net.beamex.shamaschizm.stylite.arena;
import java.util.UUID;
import net.beamex.shamaschizm.rat.*;
import net.beamex.shamaschizm.stylite.Stylite;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;
/** Collision-bearing swarm rat without pathfinding or rat/rat pairwise pushing. */
public final class ArenaRat extends Rat {
 private ArenaSpell tornado;private int tornadoIndex;
 private Vec3 scatteredVelocity=Vec3.ZERO;private int scatterTicks;
 public void scatter(ArenaSpell spell){
  if(tornado!=spell)return;
  Vec3 d=position().subtract(spell.position()).multiply(1,0,1);
  if(d.lengthSqr()<.001){double a=tornadoIndex*2.399963;d=new Vec3(Math.cos(a),0,Math.sin(a));}
  d=d.normalize();double speed=.65+(tornadoIndex%5)*.10;
  scatteredVelocity=d.scale(speed).add(0,.65+(tornadoIndex%4)*.12,0);
  tornado=null;scatterTicks=60;vertical=0;stuck=0;entered=true;
  setDeltaMovement(scatteredVelocity);needsSync=true;
 }
 public boolean belongsTo(UUID id){return id.equals(boss);}
 public boolean inTornado(){return tornado!=null&&tornado.isAlive();}
 public void lift(ArenaSpell spell,int index){tornado=spell;tornadoIndex=index;scatterTicks=0;scatteredVelocity=Vec3.ZERO;}
 private UUID boss;private double cx,cz,lane=19,vertical;private int stuck;private double tunnelX,tunnelZ;private boolean entered;
 public ArenaRat(EntityType<? extends ArenaRat> type,Level level){super(type,level);setNoAi(true);}
 public void configure(Stylite owner,int index,Vec3 innerMouth){tunnelX=innerMouth.x;tunnelZ=innerMouth.z;boss=owner.getUUID();cx=owner.arenaOrigin().x;cz=owner.arenaOrigin().z;lane=17.5+(index%7)*.65;}
 protected void registerGoals(){}
 protected void pushEntities(){} // players' own movement collides with these; no quadratic swarm crowd scan
 public boolean canBeCollidedWith(Entity other){return isAlive()&&other instanceof Player;}
 public boolean canCollideWith(Entity other){return other instanceof Player&&super.canCollideWith(other);}
 public void tick(){
  setDeltaMovement(Vec3.ZERO);super.tick();if(!(level() instanceof ServerLevel l)||!isAlive())return;
  if(boss==null||!(l.getEntity(boss) instanceof Stylite owner)||!owner.isAlive()||!owner.waveActive()){discard();return;}
  if(scatterTicks>0){
   // Explicit ballistic motion: ordinary arena steering would otherwise erase the launch next tick.
   Vec3 v=scatteredVelocity;move(MoverType.SELF,v);setDeltaMovement(v);
   setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));setYBodyRot(getYRot());setYHeadRot(getYRot());
   scatteredVelocity=new Vec3(horizontalCollision?0:v.x*.98,verticalCollision?0:Math.max(-1.2,(v.y-.08)*.98),horizontalCollision?0:v.z*.98);
   scatterTicks--;if(onGround()&&v.y<=0)scatterTicks=0;
   if(scatterTicks==0){vertical=0;stuck=0;}
   return;
  }
  if(inTornado()){
   double t=tornado.age(0),phase=t*.17+tornadoIndex*2.399963,height=.35+(tornadoIndex%8)*.40;
   double ease=Math.min(1,t/20),radius=(.7+height*.36)*ease;
   Vec3 desired=tornado.position().add(Math.cos(phase)*radius,height*ease,Math.sin(phase)*radius);
   Vec3 step=desired.subtract(position());double max=.38;if(step.length()>max)step=step.normalize().scale(max);
   move(MoverType.SELF,step);setDeltaMovement(step);setYRot((float)Math.toDegrees(-phase));setYBodyRot(getYRot());setYHeadRot(getYRot());vertical=0;stuck=0;return;
  }
  tornado=null;
  double dx=getX()-cx,dz=getZ()-cz,dist=Math.max(.01,Math.hypot(dx,dz));
  double radial=Math.clamp((lane-dist)*.09,-.26,.26);
  double tangent=dist>23?.08:.29;
  double vx=dx/dist*radial-dz/dist*tangent,vz=dz/dist*radial+dx/dist*tangent;
  if(!entered){double tx=tunnelX-getX(),tz=tunnelZ-getZ(),distance=Math.hypot(tx,tz);if(distance<.5)entered=true;else{vx=tx/distance*.28;vz=tz/distance*.28;}}
  vertical=onGround()?0:Math.max(-.8,vertical-.08);
  if(horizontalCollision&&onGround())vertical=.28;
  Vec3 before=position();move(MoverType.SELF,new Vec3(vx,vertical,vz));
  setDeltaMovement(vx,vertical,vz);setYRot((float)Math.toDegrees(Math.atan2(-vx,vz)));setYBodyRot(getYRot());setYHeadRot(getYRot());
  if(position().subtract(before).horizontalDistanceSqr()<.0001)stuck++;else stuck=0;
  if(stuck>120||Math.abs(getX()-cx)>32||Math.abs(getZ()-cz)>32)discard();
  if((tickCount+getId())%160==0&&getId()%12==0)playSound(RatRegistration.SQUEAK,.2F,1F);
 }
 protected void addAdditionalSaveData(ValueOutput out){super.addAdditionalSaveData(out);out.putDouble("TunnelX",tunnelX);out.putDouble("TunnelZ",tunnelZ);out.putBoolean("EnteredArena",entered);if(boss!=null)out.putString("ArenaBoss",boss.toString());out.putDouble("ArenaCX",cx);out.putDouble("ArenaCZ",cz);out.putDouble("ArenaLane",lane);}
 protected void readAdditionalSaveData(ValueInput in){super.readAdditionalSaveData(in);tunnelX=in.getDoubleOr("TunnelX",getX());tunnelZ=in.getDoubleOr("TunnelZ",getZ());entered=in.getBooleanOr("EnteredArena",false);try{boss=UUID.fromString(in.getStringOr("ArenaBoss",""));}catch(IllegalArgumentException ex){boss=null;}cx=in.getDoubleOr("ArenaCX",getX());cz=in.getDoubleOr("ArenaCZ",getZ());lane=in.getDoubleOr("ArenaLane",19);setNoAi(true);}
}
