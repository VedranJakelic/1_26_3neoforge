package net.beamex.shamaschizm.mimic;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class MimicChests {
 private static ChestBlockEntity single(Level level,BlockPos pos,BlockState state){
  return state.getBlock() instanceof ChestBlock&&state.getValue(ChestBlock.TYPE)==ChestType.SINGLE
    &&level.getBlockEntity(pos) instanceof ChestBlockEntity chest?chest:null;
 }
 private static int decide(ServerLevel level,ChestBlockEntity chest){
  var state=(MimicChest)chest;
  if(state.mimicDecision()==MimicChest.UNKNOWN)state.mimicDecision(level.getRandom().nextFloat()<.15F?MimicChest.MIMIC:MimicChest.ORDINARY);
  return state.mimicDecision();
 }
 private static boolean probe(Player player,Level level,BlockPos pos){
  if(!(level instanceof ServerLevel))return false;
  var chest=single(level,pos,level.getBlockState(pos));
  if(chest==null||((MimicChest)chest).mimicDecision()==MimicChest.OPENED)return false;
  if(level instanceof ServerLevel server&&decide(server,chest)==MimicChest.MIMIC)
   server.sendParticles(ParticleTypes.ANGRY_VILLAGER,pos.getX()+.5,pos.getY()+.9,pos.getZ()+.5,6,.22,.15,.22,0);
  return true;
 }
 @SubscribeEvent public static void left(PlayerInteractEvent.LeftClickBlock e){
  if(e.getEntity().isSpectator()||!e.getEntity().getMainHandItem().is(Items.STICK))return;
  if(probe(e.getEntity(),e.getLevel(),e.getPos()))e.setCanceled(true);
 }
 @SubscribeEvent public static void right(PlayerInteractEvent.RightClickBlock e){
  if(e.getEntity().isSpectator()||!e.getItemStack().is(Items.STICK))return;
  if(probe(e.getEntity(),e.getLevel(),e.getPos())){e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);}
 }
 public static boolean open(Level level,BlockPos pos,BlockState state,Player player){
  if(!(level instanceof ServerLevel server)||player.isSpectator())return false;
  var chest=single(level,pos,state);if(chest==null||!chest.canOpen(player))return false;
  // Respect blocks/cats above the lid, and leave double chests entirely vanilla.
  if(ChestBlock.getContainer((ChestBlock)state.getBlock(),state,level,pos,false)==null)return false;
  if(decide(server,chest)!=MimicChest.MIMIC)return false;
  var mimic=MimicRegistration.TYPE.create(server,EntitySpawnReason.TRIGGERED);if(mimic==null)return true;
  chest.unpackLootTable(player); // Uses this opener's luck and the chest's original loot-table seed.
  List<ItemStack> loot=new ArrayList<>();for(int i=0;i<chest.getContainerSize();i++)loot.add(chest.getItem(i).copy());
  mimic.storeLoot(loot);mimic.snapTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,state.getValue(ChestBlock.FACING).toYRot(),0);mimic.wake(player);
  if(!server.addFreshEntity(mimic))return true;
  chest.clearContent();
  BlockState replacement=state.getValue(ChestBlock.WATERLOGGED)?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState();
  if(!server.setBlock(pos,replacement,Block.UPDATE_ALL)){
   mimic.discard();for(int i=0;i<loot.size();i++)chest.setItem(i,loot.get(i));chest.setChanged();
  }
  return true;
 }
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void eaten(LivingDropsEvent e){
  if(e.getEntity() instanceof Player&&e.getSource().getEntity() instanceof ChestMimic mimic&&mimic.isAlive()){
   var iterator=e.getDrops().iterator();while(iterator.hasNext()){var drop=iterator.next();mimic.storeLoot(List.of(drop.getItem()));iterator.remove();drop.discard();}
  }
 }
}
