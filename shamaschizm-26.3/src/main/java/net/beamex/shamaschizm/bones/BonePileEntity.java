package net.beamex.shamaschizm.bones;
import net.minecraft.core.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
/** Floor attachment: occupies no block, so skulls and other blocks can share its position. */
public final class BonePileEntity extends Entity {
    private static final EntityDataAccessor<Integer> MASK=SynchedEntityData.defineId(BonePileEntity.class,EntityDataSerializers.INT);
    public BonePileEntity(EntityType<?> type,Level level){super(type,level);noPhysics=true;setNoGravity(true);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(MASK,7);}
    public int mask(){return entityData.get(MASK);}
    public void configure(BlockPos pos,int mask,float yaw){entityData.set(MASK,Math.clamp(mask,1,63));snapTo(pos.getX()+.5,pos.getY()+.001,pos.getZ()+.5,yaw,0);}
    @Override public boolean isPickable(){return !isRemoved();}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canBeCollidedWith(Entity e){return false;}
    @Override public boolean canCollideWith(Entity e){return false;}
    @Override public boolean isIgnoringBlockTriggers(){return true;}
    @Override public InteractionResult interact(Player p,InteractionHand hand,Vec3 location){
        if(p.getItemInHand(hand).getItem() instanceof BlockItem){
            BlockPos floor=blockPosition().below();
            return p.getItemInHand(hand).useOn(new UseOnContext(p,hand,
                    new BlockHitResult(new Vec3(getX(),floor.getY()+1,getZ()),Direction.UP,floor,false)));
        }
        return InteractionResult.PASS;
    }
    @Override public boolean hurtServer(ServerLevel level,DamageSource source,float damage){
        if(isRemoved())return false;
        if(!(source.getEntity() instanceof Player p&&p.isCreative()))spawnAtLocation(level,new ItemStack(Items.BONE,2));
        discard();return true;
    }
    @Override public void tick(){
        super.tick();
        if(level() instanceof ServerLevel level&&tickCount%20==0){
            BlockPos floor=blockPosition().below();
            if(!level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP)){
                spawnAtLocation(level,new ItemStack(Items.BONE,2));discard();
            }
        }
    }
    @Override protected void addAdditionalSaveData(ValueOutput out){out.putInt("Layers",mask());}
    @Override protected void readAdditionalSaveData(ValueInput in){entityData.set(MASK,Math.clamp(in.getIntOr("Layers",7),1,63));noPhysics=true;setNoGravity(true);}
}
