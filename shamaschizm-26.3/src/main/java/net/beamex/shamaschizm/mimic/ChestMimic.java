package net.beamex.shamaschizm.mimic;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
/** Clam-like impulse locomotion: the closing lid drives the lunge and the bite. */
public final class ChestMimic extends PathfinderMob implements net.minecraft.world.entity.monster.Enemy {
 private static final EntityDataAccessor<Long> START=SynchedEntityData.defineId(ChestMimic.class,EntityDataSerializers.LONG);
 private static final EntityDataAccessor<Integer> CYCLE=SynchedEntityData.defineId(ChestMimic.class,EntityDataSerializers.INT);
 private final List<ItemStack> contents=new ArrayList<>();
 private UUID quarry;private boolean launched,bitten,dropped;private int repath;
 public ChestMimic(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();xpReward=12;moveControl=new net.minecraft.world.entity.ai.control.MoveControl(this){@Override public void tick(){}};}
 public static AttributeSupplier.Builder attributes(){return createMobAttributes().add(Attributes.MAX_HEALTH,24).add(Attributes.MOVEMENT_SPEED,.27).add(Attributes.ATTACK_DAMAGE,8).add(Attributes.FOLLOW_RANGE,28).add(Attributes.KNOCKBACK_RESISTANCE,.4).add(Attributes.STEP_HEIGHT,1);}
 @Override protected void registerGoals(){}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(START,0L);b.define(CYCLE,13);}
 @Override public void travel(Vec3 movement){} // Custom gravity/movement below; navigation supplies a route only.
 @Override public void checkDespawn(){}
 @Override public boolean removeWhenFarAway(double distance){return false;}
 @Override public boolean causeFallDamage(double distance,float multiplier,DamageSource source){return false;}
 public void storeLoot(List<ItemStack> stacks){for(var stack:stacks)if(!stack.isEmpty())contents.add(stack.copy());}
 public void wake(Player player){quarry=player.getUUID();cycle();}
 private void cycle(){entityData.set(START,level().getGameTime());entityData.set(CYCLE,11+random.nextInt(5));launched=bitten=false;}
 public float phase(float partial){return (float)Math.max(0,level().getGameTime()-entityData.get(START)+partial)/entityData.get(CYCLE);}
 private static float smooth(float f){f=Math.clamp(f,0,1);return f*f*(3-2*f);}
 public float aperture(float partial){float t=phase(partial)%1;return t<.24F?1:t<.39F?1-smooth((t-.24F)/.15F):t<.52F?0:smooth((t-.52F)/.48F);}
 private static boolean eligible(Player player){return player.isAlive()&&!player.isSpectator()&&!player.isCreative();}
 @Override public void tick(){
  super.tick();if(!(level() instanceof ServerLevel server)||!isAlive())return;
  if(isNoAi())return;
  Player target=quarry==null?null:server.getPlayerByUUID(quarry);
  if(target==null||!eligible(target)||distanceToSqr(target)>28*28){target=null;double nearest=28*28;for(Player p:server.players())if(eligible(p)&&distanceToSqr(p)<nearest){target=p;nearest=distanceToSqr(p);}quarry=target==null?null:target.getUUID();}
  float t=phase(0);
  if(target!=null&&server.getDifficulty()!=Difficulty.PEACEFUL){
   if(--repath<=0){getNavigation().moveTo(target,1);repath=8;}
   var path=getNavigation().getPath();Vec3 aim=path!=null&&!path.isDone()?path.getNextEntityPos(this):target.position();
   Vec3 delta=aim.subtract(position());float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(),yaw,onGround()?30:8));yBodyRot=yHeadRot=getYRot();
   double angle=Math.toRadians(getYRot());Vec3 forward=new Vec3(-Math.sin(angle),0,Math.cos(angle));
   if(!launched&&t>=.24F&&onGround()){
    boolean step=(delta.y>.4||!server.noCollision(this,getBoundingBox().move(forward.scale(.65))))&&server.noCollision(this,getBoundingBox().move(forward.x*.65,1.1,forward.z*.65));
    setDeltaMovement(forward.scale(step?.24:.42).add(0,step?.58:.24+random.nextDouble()*.04,0));launched=true;syncVelocity=true;
   }
   if(!bitten&&t>=.34F){
    bitten=true;server.playSound(null,getX(),getY(),getZ(),SoundEvents.EVOKER_FANGS_ATTACK,SoundSource.HOSTILE,.65F,1.2F+random.nextFloat()*.25F);
    Vec3 mouth=position().add(forward.scale(.45)).add(0,.5,0);
    for(Player p:server.getEntitiesOfClass(Player.class,getBoundingBox().inflate(.6,.35,.6),ChestMimic::eligible)){
     Vec3 direction=p.getBoundingBox().getCenter().subtract(position());
     if(direction.x*forward.x+direction.z*forward.z<-.2||!hasLineOfSight(p))continue;
     if(p.hurtServer(server,damageSources().mobAttack(this),(float)getAttributeValue(Attributes.ATTACK_DAMAGE))){p.knockback(.35,-forward.x,-forward.z,damageSources().mobAttack(this),8F);server.sendParticles(ParticleTypes.DAMAGE_INDICATOR,mouth.x,mouth.y,mouth.z,5,.18,.12,.18,.03);}
    }
   }
  }else getNavigation().stop();
  if(t>=1)cycle();
  Vec3 velocity=getDeltaMovement();if(!isNoGravity())velocity=velocity.add(0,-.08,0);move(MoverType.SELF,velocity);
  double drag=onGround()?.6:.97;setDeltaMovement(horizontalCollision?0:velocity.x*drag,verticalCollision?0:velocity.y*.98,horizontalCollision?0:velocity.z*drag);
 }
 @Override public boolean hurtServer(ServerLevel server,DamageSource source,float damage){if(source.getEntity() instanceof Player p)quarry=p.getUUID();return super.hurtServer(server,source,damage);}
 @Override protected SoundEvent getHurtSound(DamageSource source){return SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR;}
 @Override protected SoundEvent getDeathSound(){return SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR;}
 private void releaseLoot(ServerLevel level){if(dropped)return;dropped=true;for(ItemStack stack:contents)spawnAtLocation(level,stack.copy());contents.clear();}
 @Override protected void dropCustomDeathLoot(ServerLevel level,DamageSource source,boolean playerKill){super.dropCustomDeathLoot(level,source,playerKill);releaseLoot(level);}
 @Override public void die(DamageSource source){super.die(source);if(level() instanceof ServerLevel server)releaseLoot(server);}
 @Override protected void addAdditionalSaveData(ValueOutput out){super.addAdditionalSaveData(out);out.store("MimicContents",ItemStack.CODEC.listOf(),contents);out.putBoolean("MimicDropped",dropped);out.putLong("MimicAge",Math.max(0,level().getGameTime()-entityData.get(START)));out.putInt("MimicCycle",entityData.get(CYCLE));out.putBoolean("MimicLaunched",launched);out.putBoolean("MimicBitten",bitten);if(quarry!=null)out.putString("MimicQuarry",quarry.toString());}
 @Override protected void readAdditionalSaveData(ValueInput in){super.readAdditionalSaveData(in);setPersistenceRequired();contents.clear();contents.addAll(in.read("MimicContents",ItemStack.CODEC.listOf()).orElse(List.of()));dropped=in.getBooleanOr("MimicDropped",false);entityData.set(CYCLE,Math.clamp(in.getIntOr("MimicCycle",13),11,15));entityData.set(START,level().getGameTime()-Math.clamp(in.getLongOr("MimicAge",0),0,15));launched=in.getBooleanOr("MimicLaunched",false);bitten=in.getBooleanOr("MimicBitten",false);try{quarry=UUID.fromString(in.getStringOr("MimicQuarry",""));}catch(IllegalArgumentException ex){quarry=null;}}
}
