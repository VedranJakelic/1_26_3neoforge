package net.beamex.shamaschizm.rat;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
public class Rat extends PathfinderMob {
    private int hopCooldown = 35;
    private int chatterCooldown=30;
    private int airborneTicks;
    public float airborneTime(float partial){return Math.max(0,airborneTicks-1+partial)/20F;}
    @Override public void tick(){
        super.tick();
        airborneTicks=onGround()?0:airborneTicks+1;
        if(!(level() instanceof net.minecraft.server.level.ServerLevel) || !isAlive() || isNoAi())return;
        if(chatterCooldown>0)chatterCooldown--;
        if(chatterCooldown==0&&onGround()&&getDeltaMovement().horizontalDistanceSqr()>.0025){playSound(RatRegistration.SQUEAK,.55F,1F);chatterCooldown=45+random.nextInt(56);}
        if(hopCooldown>0)hopCooldown--;
        // Small physical hops during active navigation, never while swimming or being hit.
        if(hopCooldown==0 && onGround() && !isInWater() && !isInLava()
                && hurtTime==0 && !getNavigation().isDone()
                && getDeltaMovement().horizontalDistanceSqr()>.0025){
            hopCooldown=35+random.nextInt(66);
            setDeltaMovement(getDeltaMovement().x,.16,getDeltaMovement().z);
        }
    }
    public Rat(EntityType<? extends Rat> type, Level level) {super(type,level);this.xpReward=0;}
    public static AttributeSupplier.Builder attributes(){return createMobAttributes().add(Attributes.MAX_HEALTH,4).add(Attributes.MOVEMENT_SPEED,.25).add(Attributes.FOLLOW_RANGE,12);}
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new PanicGoal(this,1.5));
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,1));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
    }
    @Override protected MovementEmission getMovementEmission(){return MovementEmission.EVENTS;}
    @Override protected void playStepSound(net.minecraft.core.BlockPos pos,net.minecraft.world.level.block.state.BlockState state){}
    @Override protected SoundEvent getAmbientSound(){return null;}
    @Override protected SoundEvent getHurtSound(DamageSource source){return RatRegistration.HURT;}
    @Override protected SoundEvent getDeathSound(){return RatRegistration.DEATH;}
    @Override public int getAmbientSoundInterval(){return 100;}
    @Override protected float getSoundVolume(){return .9F;}
    @Override protected boolean shouldDropLoot(net.minecraft.server.level.ServerLevel level){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public boolean isPersistenceRequired(){return true;}
}
