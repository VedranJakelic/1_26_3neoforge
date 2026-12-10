package net.beamex.shamaschizm.stylite.arena;
import java.util.*;
import net.beamex.shamaschizm.stylite.Stylite;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
/** Bounded arena spells. Tornadoes reuse nearby rats instead of spawning another swarm. */
public final class ArenaSpell extends Entity {
 private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(ArenaSpell.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Boolean> TORNADO=SynchedEntityData.defineId(ArenaSpell.class,EntityDataSerializers.BOOLEAN);
 private final List<ArenaRat> carried=new ArrayList<>();
 private final Map<UUID,Integer> captured=new HashMap<>(),released=new HashMap<>();
 private Vec3 beckonTarget;private long beckonUntil;
 public boolean belongsTo(UUID id){return id.equals(owner);}
 public void beckon(Vec3 spot){beckonTarget=spot;beckonUntil=level().getGameTime()+5;}
 private UUID owner;private Vec3 origin;private Vec3 drift=Vec3.ZERO;
 public ArenaSpell(EntityType<? extends ArenaSpell> type,Level level){super(type,level);noPhysics=true;}
 public boolean tornado(){return entityData.get(TORNADO);}
 public float age(float partial){return entityData.get(AGE)+partial;}
 public static boolean spawn(ServerLevel level,Stylite boss,Vec3 at,boolean tornado){
  var zone=Arena1Zones.get(level).at(boss.blockPosition());if(zone==null||!zone.box().isInside(net.minecraft.core.BlockPos.containing(at)))return false;
  List<ArenaRat> rats=tornado?level.getEntitiesOfClass(ArenaRat.class,new AABB(at,at).inflate(8,4,8),r->r.isAlive()&&r.belongsTo(boss.getUUID())&&!r.inTornado()):List.of();
  if(tornado&&rats.size()<4)return false;
  ArenaSpell spell=ArenaRegistration.SPELL.create(level,EntitySpawnReason.TRIGGERED);if(spell==null)return false;
  spell.owner=boss.getUUID();spell.origin=at;spell.setPos(at.add(0,.06,0));spell.entityData.set(TORNADO,tornado);
  double angle=level.getRandom().nextDouble()*Math.PI*2;spell.drift=new Vec3(Math.cos(angle)*ArenaSpellMath.TORNADO_SPEED,0,Math.sin(angle)*ArenaSpellMath.TORNADO_SPEED);
  if(!level.addFreshEntity(spell))return false;
  if(tornado){rats.sort(Comparator.comparingDouble(r->r.distanceToSqr(at)));for(int i=0;i<Math.min(32,rats.size());i++){rats.get(i).lift(spell,i);spell.carried.add(rats.get(i));}}
  return true;
 }
 protected void defineSynchedData(SynchedEntityData.Builder b){b.define(AGE,0);b.define(TORNADO,false);}
 public boolean hurtServer(ServerLevel l,net.minecraft.world.damagesource.DamageSource s,float d){return false;}
 public void tick(){super.tick();
  if(level().isClientSide()){
   if(tornado()&&tickCount%2==0){
    // Vanilla Breeze gust sprites follow a rising helix. Client-only: no particle packet flood.
    double t=age(0);
    for(int i=0;i<3;i++){
     double height=((tickCount*.055+i/3.0)%1)*3.6,angle=t*.22+i*2.094,r=.7+height*.36;
     level().addParticle(net.minecraft.core.particles.ParticleTypes.SMALL_GUST,getX()+Math.cos(angle)*r,getY()+height,getZ()+Math.sin(angle)*r,-Math.sin(angle)*.08,.06,Math.cos(angle)*.08);
    }
   }
   return;
  }
  if(!(level() instanceof ServerLevel l))return;
  if(owner==null||!(l.getEntity(owner) instanceof Stylite boss)||!boss.isAlive()||!boss.aggressive()){discard();return;}
  var zone=Arena1Zones.get(l).at(boss.blockPosition());if(zone==null){discard();return;}
  int age=entityData.get(AGE);
  if(!tornado()){
   if(age>=ArenaSpellMath.LIGHTNING_TICKS){
    // Real lightning at the exact marked location, including indoors.
    var bolt=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);
    if(bolt!=null){bolt.setPos(position());bolt.addTag("shamaschizm_stylite_lightning");l.addFreshEntity(bolt);}discard();return;
   }
  }else{
   if(age>=ArenaSpellMath.TORNADO_TICKS){for(ArenaRat rat:carried)if(rat.isAlive())rat.scatter(this);carried.clear();discard();return;}
   boolean guided=beckonTarget!=null&&l.getGameTime()<=beckonUntil;
   if(guided){Vec3 delta=beckonTarget.subtract(position()).multiply(1,0,1);drift=delta.length()>.12?delta.normalize().scale(.07):Vec3.ZERO;}
   Vec3 next=position().add(drift);
   if(!zone.box().isInside(net.minecraft.core.BlockPos.containing(next))||(!guided&&next.distanceToSqr(origin)>ArenaSpellMath.TORNADO_RANGE*ArenaSpellMath.TORNADO_RANGE))drift=drift.scale(-1);
   else {
    var hit=l.clip(new ClipContext(next.add(0,2,0),next.add(0,-3,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
    if(hit.getType()==HitResult.Type.BLOCK&&Math.abs(hit.getLocation().y-getY())<1.2)setPos(next.x,hit.getLocation().y+.06,next.z);
    else drift=drift.scale(-1);
   }
   if(age>=16)for(var player:l.players()){
    if(!player.isAlive()||player.isSpectator()||player.getAbilities().flying||!zone.box().isInside(player.blockPosition()))continue;
    Vec3 d=player.position().subtract(position());double r=d.horizontalDistance();
    UUID id=player.getUUID();
    // A thrown player keeps their launch velocity; do not immediately pull them back or clamp it.
    if(age-released.getOrDefault(id,-1000)<ArenaSpellMath.FLING_COOLDOWN)continue;
    if(r>ArenaSpellMath.PULL_RADIUS||d.y<-.7||d.y>5){captured.remove(id);continue;}
    var sight=l.clip(new ClipContext(position().add(0,1,0),player.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
    if(sight.getType()==HitResult.Type.BLOCK){captured.remove(id);continue;}
    Vec3 radial=r>.01?new Vec3(d.x/r,0,d.z/r):new Vec3(1,0,0);
    int caught=r<=2.6?captured.getOrDefault(id,0)+1:0;captured.put(id,caught);
    if(caught>=ArenaSpellMath.CAPTURE_TICKS||(age>=ArenaSpellMath.TORNADO_TICKS-2&&caught>0)){
     Vec3 direction=radial.add(-radial.z*.65,0,radial.x*.65).normalize();
     player.setDeltaMovement(direction.x*ArenaSpellMath.FLING_SPEED,ArenaSpellMath.FLING_LIFT,direction.z*ArenaSpellMath.FLING_SPEED);
     released.put(id,age);captured.remove(id);
    }else{
     // Negative radial acceleration draws players in; tangential motion supplies the swirl.
     Vec3 force=radial.scale(-ArenaSpellMath.pullStrength(r)).add(-radial.z*.065,0,radial.x*.065);
     Vec3 old=player.getDeltaMovement(),horizontal=old.multiply(.88,0,.88).add(force);
     if(horizontal.length()>ArenaSpellMath.MAX_PUSH_SPEED)horizontal=horizontal.normalize().scale(ArenaSpellMath.MAX_PUSH_SPEED);
     double lift=r<=2.6?Math.min(.40,Math.max(old.y,.20)+.04):old.y;
     player.setDeltaMovement(horizontal.x,lift,horizontal.z);
    }
    player.needsSync=true;player.connection.send(new ClientboundSetEntityMotionPacket(player));
   }
  }
  entityData.set(AGE,age+1);
 }
 protected void addAdditionalSaveData(ValueOutput out){}
 protected void readAdditionalSaveData(ValueInput in){discard();}
}

