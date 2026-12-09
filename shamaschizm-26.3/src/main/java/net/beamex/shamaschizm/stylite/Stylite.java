package net.beamex.shamaschizm.stylite;

import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.*;

/** Pillar phase followed by a mobile retreating spell phase after a fall. */
public final class Stylite extends PathfinderMob {
    private static final EntityDataAccessor<Long> THROW_START=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> POINT_START=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<net.minecraft.core.BlockPos> POINT_TARGET=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.BLOCK_POS);
    public void beckonAt(Vec3 spot){pointAt(spot);entityData.set(BECKON,true);}
    public boolean beckoning(){return pointing()&&entityData.get(BECKON);}
    public void pointAt(Vec3 spot){entityData.set(BECKON,false);entityData.set(POINT_TARGET,net.minecraft.core.BlockPos.containing(spot));entityData.set(POINT_START,level().getGameTime());}
    public Vec3 pointTarget(){return Vec3.atCenterOf(entityData.get(POINT_TARGET));}
    public float pointWeight(float partial){float t=(level().getGameTime()-entityData.get(POINT_START)+partial)/20F;float w=Math.clamp(Math.min(t/.5F,(2F-t)/.5F),0,1);return w*w*(3-2*w);}
    public boolean pointing(){return level().getGameTime()-entityData.get(POINT_START)<40;}
    private static final EntityDataAccessor<Boolean> BECKON=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> PHASE2=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.BOOLEAN);
    private double fallY=Double.NaN,downward;private Vec3 arenaOrigin;
    private float walkCycle,oldWalkCycle,walkWeight,oldWalkWeight;
    public boolean secondPhase(){return entityData.get(PHASE2);}
    public Vec3 arenaOrigin(){if(arenaOrigin==null)arenaOrigin=position();return arenaOrigin;}
    public float walkCycle(float partial){return oldWalkCycle+(walkCycle-oldWalkCycle)*partial;}
    public float walkWeight(float partial){return oldWalkWeight+(walkWeight-oldWalkWeight)*partial;}
    private void updateWalk(double x,double z){oldWalkCycle=walkCycle;oldWalkWeight=walkWeight;double moved=Math.hypot(getX()-x,getZ()-z);float target=secondPhase()&&onGround()&&animation()==1?(float)Math.clamp(moved/.13,0,1):0;walkWeight+=(target-walkWeight)*.25F;walkCycle+=Math.min(moved,.25)*7;}
    private int throwCooldown=60;
    private boolean aggressive;
    private boolean introPlayed;
    private int introRemaining,phase2VoiceDelay=-1,voiceCooldown=20,lastVoiceMode=-1;
    private void music(boolean active){if(level() instanceof ServerLevel server)net.beamex.shamaschizm.saints.audio.ArenaAudio.send(server,getUUID(),arenaOrigin(),active,false);}
    private void activate(){
        if(aggressive)return;
        aggressive=true;setAnimation(1);throwCooldown=140;music(true);
        if(!introPlayed&&level() instanceof ServerLevel server){introPlayed=true;introRemaining=163;StyliteAudio.at(server,position(),StyliteAudio.AGGRO,4F);}
    }
    private void audioTick(ServerLevel server){
        if(aggressive&&tickCount%20==0)music(true); // Refresh the existing Saints music lease; supports late arrivals/reloads.
        if(introRemaining>0)introRemaining--;
        if(phase2VoiceDelay>0)phase2VoiceDelay--;
        if(phase2VoiceDelay==0){StyliteAudio.at(server,position(),StyliteAudio.PHASE2,3F);phase2VoiceDelay=-1;voiceCooldown=220;}
        int mode=animation();
        if(mode!=lastVoiceMode){lastVoiceMode=mode;voiceCooldown=0;}
        if(voiceCooldown>0){voiceCooldown--;return;}
        if(mode==0&&!aggressive){StyliteAudio.at(server,position(),StyliteAudio.FEEDING,1.25F);voiceCooldown=280+random.nextInt(61);}
        else if(mode==2&&animationTime(0)>=LENGTH[2]-.1F){StyliteAudio.at(server,position(),StyliteAudio.PRAY,2.5F);voiceCooldown=280+random.nextInt(61);}
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound(){return animation()==1?net.minecraft.sounds.SoundEvents.ZOMBIE_AMBIENT:null;}
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source){return net.minecraft.sounds.SoundEvents.ZOMBIE_HURT;}
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound(){return net.minecraft.sounds.SoundEvents.ZOMBIE_DEATH;}
    @Override protected void playStepSound(net.minecraft.core.BlockPos pos,net.minecraft.world.level.block.state.BlockState state){playSound(net.minecraft.sounds.SoundEvents.ZOMBIE_STEP,.15F,1F);}

    private final net.beamex.shamaschizm.stylite.arena.StyliteEncounter encounter=new net.beamex.shamaschizm.stylite.arena.StyliteEncounter(this);
    public boolean aggressive(){return aggressive;}
    public boolean waveActive(){return encounter.wave();}
    public void provoke(Player player){if(level().isClientSide()||!isAlive()||player.isSpectator())return;activate();}
    public void calm(){if(aggressive)music(false);aggressive=false;setAnimation(secondPhase()?1:0);}
    public void setAnimation(int mode){if(animation()==mode)return;entityData.set(PREVIOUS,animation());entityData.set(PREVIOUS_TIME,animationTime(0));entityData.set(START,level().getGameTime());entityData.set(MODE,mode);}
    @Override public boolean hurtServer(ServerLevel level,net.minecraft.world.damagesource.DamageSource source,float amount){if(source.getEntity() instanceof Player p)provoke(p);return super.hurtServer(level,source,secondPhase()?amount:amount*.5F);}
    @Override public void die(net.minecraft.world.damagesource.DamageSource source){music(false);encounter.clear();super.die(source);}

    private Player throwTarget;
    public float throwTime(float partial){return (level().getGameTime()-entityData.get(THROW_START)+partial)/20F*(23F/14F);}
    public boolean throwing(){return throwTime(0)>=0&&throwTime(0)<1.6F;}
    private static final EntityDataAccessor<Integer> MODE=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> PREVIOUS=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> PREVIOUS_TIME=SynchedEntityData.defineId(Stylite.class,EntityDataSerializers.FLOAT);
    public static final float[] LENGTH={5,6.5F,3.5F};
    public Stylite(EntityType<? extends Stylite> type,Level level){super(type,level);xpReward=300;setPersistenceRequired();setNoAi(false);setNoGravity(false);}
    public static AttributeSupplier.Builder attributes(){return createMobAttributes().add(Attributes.MAX_HEALTH,600).add(Attributes.MOVEMENT_SPEED,.20).add(Attributes.KNOCKBACK_RESISTANCE,1);}
    // Empty goals keep him stationary without NoAI, which also disables vanilla travel/gravity.
    @Override protected void registerGoals(){}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(BECKON,false);b.define(PHASE2,false);b.define(POINT_START,-10000L);b.define(POINT_TARGET,net.minecraft.core.BlockPos.ZERO);b.define(THROW_START,-10000L);b.define(MODE,0);b.define(START,0L);b.define(PREVIOUS,0);b.define(PREVIOUS_TIME,0F);}
    public boolean shielded(){return isAlive()&&animation()==2&&animationTime(0)>=LENGTH[2]-.6F;}
    public float shieldStrength(float partial){return animation()==2?Math.clamp((animationTime(partial)-(LENGTH[2]-.6F))/.6F,0,1):0;}
    public int animation(){return entityData.get(MODE);}
    public int previousAnimation(){return entityData.get(PREVIOUS);}
    public float previousTime(){return entityData.get(PREVIOUS_TIME);}
    public float elapsed(float partial){return Math.max(0,(level().getGameTime()-entityData.get(START)+partial)/20F);}
    public float animationTime(float partial){float t=elapsed(partial);return animation()==0?t%LENGTH[0]:Math.min(LENGTH[animation()],Math.max(0,t-.4F));}
    public float blend(float partial){float t=Math.clamp(elapsed(partial)/.4F,0,1);return t*t*(3-2*t);}
    @Override public InteractionResult mobInteract(Player player,InteractionHand hand){
        if(throwing())return InteractionResult.CONSUME;
        if(hand!=InteractionHand.MAIN_HAND||!player.isCreative()||!player.isShiftKeyDown())return InteractionResult.PASS;
        if(level() instanceof ServerLevel){
            // Avoid restarting a half-complete transition on held/rapid clicks.
            if(animation()!=0&&elapsed(0)<LENGTH[animation()]+.4F)return InteractionResult.CONSUME;
            entityData.set(PREVIOUS,animation());entityData.set(PREVIOUS_TIME,animationTime(0));
            entityData.set(START,level().getGameTime());entityData.set(MODE,animation()==1?2:1);
        }
        return InteractionResult.SUCCESS;
    }
    @Override public void tick(){
        double beforeX=getX(),beforeZ=getZ();
        if(!level().isClientSide()){arenaOrigin();setDeltaMovement(0,getDeltaMovement().y,0);}
        super.tick();setYBodyRot(getYRot());setYHeadRot(getYRot());
        if(!(level() instanceof ServerLevel server)||!isAlive()){updateWalk(xo,zo);return;}
        if(!Double.isNaN(fallY)){
            downward=StylitePhaseMath.descent(downward,fallY,getY());
            if(!secondPhase()&&StylitePhaseMath.fallen(downward)){entityData.set(PHASE2,true);activate();setAnimation(1);throwCooldown=40;phase2VoiceDelay=Math.max(1,introRemaining);StylitePillarCollapse.burst(server,this);}
        }
        fallY=getY();if(onGround())downward=0;
        encounter.tick(server);audioTick(server);updateWalk(beforeX,beforeZ);
        if(!aggressive)return;
        if(throwCooldown>0)throwCooldown--;
        if(throwing()){
            if(server.getGameTime()-entityData.get(THROW_START)==14 && throwTarget!=null && throwTarget.isAlive() && !throwTarget.isSpectator() && distanceToSqr(throwTarget)<=100 && hasLineOfSight(throwTarget)){
                Vec3 local=net.beamex.shamaschizm.stylite.client.StyliteMesh.INSTANCE.releasePosition(this);
                ThrownRat rat=new ThrownRat(StyliteRegistration.THROWN_RAT,server);
                rat.launch(this,position().add(local),throwTarget.getBoundingBox().getCenter());server.addFreshEntity(rat);rat.playSound(net.beamex.shamaschizm.rat.RatRegistration.THROW_SQUEAK,1F,1F);
            }
            return;
        }
        if(animation()==1&&!pointing()&&throwCooldown==0 && (animation()==0||elapsed(0)>=LENGTH[animation()]+.4F)){
            Player target=server.players().stream().filter(p->p.isAlive()&&!p.isSpectator()&&distanceToSqr(p)<=100&&hasLineOfSight(p)).min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if(target!=null){throwTarget=target;Vec3 delta=target.position().subtract(position());setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));entityData.set(THROW_START,server.getGameTime());throwCooldown=secondPhase()?60:120;}
        }
    }
    @Override public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer player){super.stopSeenByPlayer(player);encounter.stopTracking(player);net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,new net.beamex.shamaschizm.saints.audio.ArenaAudio.Music(getUUID(),false,false,arenaOrigin()));}
    @Override public boolean isAlwaysExperienceDropper(){return true;}
    @Override public boolean shouldDropExperience(){return true;}
    @Override protected void dropCustomDeathLoot(ServerLevel level,net.minecraft.world.damagesource.DamageSource source,boolean playerKill){
        super.dropCustomDeathLoot(level,source,playerKill);
        var coffin=net.beamex.shamaschizm.entity.CoffinRegistration.COFFIN.create(level,EntitySpawnReason.TRIGGERED);
        if(coffin!=null)for(int roll=0;roll<2;roll++)coffin.releasePositiveLootAt(level,position());
    }
    @Override public boolean removeWhenFarAway(double distance){return false;}
    @Override protected void addAdditionalSaveData(ValueOutput out){super.addAdditionalSaveData(out);out.putBoolean("StyliteIntroPlayed",introPlayed);out.putInt("StyliteIntroRemaining",introRemaining);out.putInt("StylitePhase2VoiceDelay",phase2VoiceDelay);out.putInt("StyliteVoiceCooldown",voiceCooldown);out.putBoolean("StyliteHealth600",true);out.putBoolean("StyliteHealth200",true);out.putBoolean("StylitePhase2",secondPhase());out.putDouble("StyliteFallY",getY());out.putDouble("StyliteDownward",downward);Vec3 home=arenaOrigin();out.putDouble("StyliteHomeX",home.x);out.putDouble("StyliteHomeY",home.y);out.putDouble("StyliteHomeZ",home.z);out.putBoolean("StyliteAggressive",aggressive);encounter.save(out);out.putInt("StyliteAnimation",animation());out.putLong("StyliteStarted",entityData.get(START));out.putInt("StylitePrevious",previousAnimation());out.putFloat("StylitePreviousTime",previousTime());}
    @Override protected void readAdditionalSaveData(ValueInput in){super.readAdditionalSaveData(in);float savedHealth=in.getFloatOr("Health",getHealth());getAttribute(Attributes.MAX_HEALTH).setBaseValue(600);setHealth(in.getBooleanOr("StyliteHealth600",false)?Math.clamp(savedHealth,0,600):StylitePhaseMath.health(savedHealth,in.getBooleanOr("StyliteHealth200",false))*3);entityData.set(PHASE2,in.getBooleanOr("StylitePhase2",false));fallY=in.getDoubleOr("StyliteFallY",Double.NaN);downward=in.getDoubleOr("StyliteDownward",0);arenaOrigin=Double.isFinite(in.getDoubleOr("StyliteHomeX",Double.NaN))?new Vec3(in.getDoubleOr("StyliteHomeX",getX()),in.getDoubleOr("StyliteHomeY",getY()),in.getDoubleOr("StyliteHomeZ",getZ())):null;aggressive=in.getBooleanOr("StyliteAggressive",false);introPlayed=in.getBooleanOr("StyliteIntroPlayed",aggressive);introRemaining=Math.clamp(in.getIntOr("StyliteIntroRemaining",0),0,163);phase2VoiceDelay=Math.clamp(in.getIntOr("StylitePhase2VoiceDelay",-1),-1,163);voiceCooldown=Math.clamp(in.getIntOr("StyliteVoiceCooldown",20),0,340);encounter.load(in);entityData.set(MODE,Math.clamp(in.getIntOr("StyliteAnimation",0),0,2));entityData.set(START,in.getLongOr("StyliteStarted",0));entityData.set(PREVIOUS,Math.clamp(in.getIntOr("StylitePrevious",0),0,2));entityData.set(PREVIOUS_TIME,in.getFloatOr("StylitePreviousTime",0));lastVoiceMode=animation();setNoAi(false);setNoGravity(false);setPersistenceRequired();}
}
