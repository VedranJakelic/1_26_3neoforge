package net.beamex.shamaschizm.glistening;

import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A persistent merchant; gifts are separate from the trade inventory. */
public final class GlisteningOne extends PathfinderMob implements Merchant, MenuProvider {
    private static final EntityDataAccessor<ItemStack> TONGUE=SynchedEntityData.defineId(GlisteningOne.class,EntityDataSerializers.ITEM_STACK);
    public static final Identifier TONGUE_ID=Identifier.fromNamespaceAndPath("shamaschizm","uncorrupted_tongue");
    private final MerchantOffers offers=new MerchantOffers();
    private @Nullable Player customer;
    private int aloneTicks;
    private @Nullable ChunkPos ticket;
    private @Nullable BlockPos dungeon;
    public GlisteningOne(EntityType<? extends GlisteningOne> type,Level level){super(type,level);setPersistenceRequired();setCanPickUpLoot(false);}
    public static AttributeSupplier.Builder attributes(){return createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.MOVEMENT_SPEED,.22).add(Attributes.FOLLOW_RANGE,24);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(TONGUE,ItemStack.EMPTY);}
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new Goal(){
            {setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK));}
            @Override public boolean canUse(){return customer!=null;}
            @Override public void tick(){getNavigation().stop();if(customer!=null)getLookControl().setLookAt(customer,25,25);}
        });
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.75));
        goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,10));
        goalSelector.addGoal(7,new RandomLookAroundGoal(this));
    }
    public ItemStack tongue(){return entityData.get(TONGUE);}
    void applySharedGifts(ItemStack skull,ItemStack giftTongue){
        if(!ItemStack.matches(getItemBySlot(EquipmentSlot.HEAD),skull))setItemSlot(EquipmentSlot.HEAD,skull.copy());
        if(!ItemStack.matches(tongue(),giftTongue))entityData.set(TONGUE,giftTongue.copy());
        setDropChance(EquipmentSlot.HEAD,0);
    }
    public @Nullable BlockPos dungeon(){return dungeon;}
    public void bindDungeon(BlockPos p){dungeon=p.immutable();}
    public Vec3 eyePoint(int side){
        double yaw=Math.toRadians(getYHeadRot()),pitch=Math.toRadians(getXRot());
        // The skull's eyes sit slightly further forward than the empty model's eyes.
        double forward=getItemBySlot(EquipmentSlot.HEAD).isEmpty()?.125:.27;
        double lateral=side*.125,height=1.8125;
        return position().add(-Math.sin(yaw)*forward+Math.cos(yaw)*lateral,
                height-Math.sin(pitch)*forward,Math.cos(yaw)*forward+Math.sin(yaw)*lateral);
    }
    @Override public InteractionResult mobInteract(Player player,InteractionHand hand){
        ItemStack held=player.getItemInHand(hand);
        boolean skull=held.getItem() instanceof BlockItem b&&b.getBlock() instanceof AbstractSkullBlock;
        boolean tongue=BuiltInRegistries.ITEM.getKey(held.getItem()).equals(TONGUE_ID);
        if(skull||tongue){
            if(customer!=null)return InteractionResult.PASS;
            if(level() instanceof ServerLevel server){
                var memory=GlisteningMemory.get(server);
                memory.sync(this);
                if(!memory.give(held,skull))return InteractionResult.PASS;
                held.consume(1,player);memory.syncAll(server);playSound(SoundEvents.VILLAGER_YES,.6F,1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if(!(player instanceof ServerPlayer sp))return InteractionResult.SUCCESS;
        if(!isAlive()||customer!=null)return InteractionResult.PASS;
        setTradingPlayer(sp);getNavigation().stop();
        if(sp.openMenu(this).isPresent())sp.connection.send(new ClientboundMerchantOffersPacket(sp.containerMenu.containerId,getOffers(),1,0,false,false));
        else setTradingPlayer(null);
        return InteractionResult.CONSUME;
    }
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new MerchantMenu(id,inventory,this);}
    @Override public MerchantOffers getOffers(){
        if(offers.isEmpty())offers.add(new MerchantOffer(new ItemCost(Items.DIAMOND,1),java.util.Optional.empty(),new ItemStack(Items.PALE_OAK_PLANKS,15),0,Integer.MAX_VALUE,0,0F));
        return offers;
    }
    @Override public void overrideOffers(MerchantOffers value){offers.clear();offers.addAll(value);}
    @Override public void notifyTrade(MerchantOffer offer){}
    @Override public void notifyTradeUpdated(ItemStack stack){}
    @Override public int getVillagerXp(){return 0;}
    @Override public void overrideXp(int xp){}
    @Override public boolean showProgressBar(){return false;}
    @Override public SoundEvent getNotifyTradeSound(){return SoundEvents.VILLAGER_YES;}
    @Override public @Nullable Player getTradingPlayer(){return customer;}
    @Override public void setTradingPlayer(@Nullable Player p){customer=p;}
    @Override public boolean isClientSide(){return level().isClientSide();}
    @Override public boolean stillValid(Player p){return isAlive()&&customer==p&&distanceToSqr(p)<=64;}
    @Override public boolean removeWhenFarAway(double distance){return false;}
    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel server)||!isAlive())return;
        if(tickCount%20==0){
            var memory=GlisteningMemory.get(server);memory.sync(this);
            if(server.dimension().equals(net.beamex.shamaschizm.world.Schizm.KEY)){
                BlockPos home=GlisteningDungeons.get(server).home(server,blockPosition());
                if(dungeon==null||!dungeon.equals(home)){memory.release(getUUID());bindDungeon(home);}
                if(!memory.claim(server,dungeon,getUUID())){discard();return;}
            }
            updateTicket();
        }
        if(customer!=null&&(!customer.isAlive()||distanceToSqr(customer)>64)){if(customer instanceof ServerPlayer p)p.closeContainer();customer=null;}

        boolean near=server.players().stream().anyMatch(p->p.isAlive()&&!p.isSpectator()&&distanceToSqr(p)<=48*48);
        aloneTicks=near||customer!=null?0:Math.min(6000,aloneTicks+1);
        if(aloneTicks>=6000&&tickCount%20==0&&GlisteningSpawning.relocate(server,this)){aloneTicks=0;getNavigation().stop();updateTicket();}
    }
    void updateTicket(){
        if(!(level() instanceof ServerLevel server)||!isAlive())return;
        ChunkPos next=chunkPosition();if(next.equals(ticket))return;
        GlisteningRegistration.TICKETS.forceChunk(server,getUUID(),next.x(),next.z(),true,true);
        releaseTicket();ticket=next;
    }
    void refreshTicket(){releaseTicket();updateTicket();}
    private void releaseTicket(){if(ticket!=null&&level() instanceof ServerLevel s)GlisteningRegistration.TICKETS.forceChunk(s,getUUID(),ticket.x(),ticket.z(),false,true);ticket=null;}
    @Override public void remove(RemovalReason reason){
        if(reason.shouldDestroy()||reason==RemovalReason.CHANGED_DIMENSION){releaseTicket();if(level() instanceof ServerLevel s)GlisteningMemory.get(s).release(getUUID());}
        super.remove(reason);
    }
    @Override public void die(net.minecraft.world.damagesource.DamageSource source){
        // Gifts belong to the shared identity; replicas must not create duplicate relic drops.
        if(level() instanceof ServerLevel server){GlisteningMemory.get(server).sync(this);GlisteningMemory.get(server).release(getUUID());}
        setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);entityData.set(TONGUE,ItemStack.EMPTY);
        if(customer instanceof ServerPlayer p)p.closeContainer();customer=null;releaseTicket();super.die(source);
    }
    @Override protected void addAdditionalSaveData(ValueOutput out){super.addAdditionalSaveData(out);out.putInt("AloneTicks",aloneTicks);out.store("GiftTongue",ItemStack.OPTIONAL_CODEC,tongue());out.storeNullable("HomeDungeon",BlockPos.CODEC,dungeon);out.store("MerchantOffers",MerchantOffers.CODEC,getOffers());}
    @Override protected void readAdditionalSaveData(ValueInput in){super.readAdditionalSaveData(in);aloneTicks=Math.clamp(in.getIntOr("AloneTicks",0),0,6000);entityData.set(TONGUE,in.read("GiftTongue",ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));dungeon=in.read("HomeDungeon",BlockPos.CODEC).orElse(null);in.read("MerchantOffers",MerchantOffers.CODEC).ifPresent(this::overrideOffers);setPersistenceRequired();setCanPickUpLoot(false);}
}
