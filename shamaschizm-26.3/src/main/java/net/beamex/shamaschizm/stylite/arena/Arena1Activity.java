package net.beamex.shamaschizm.stylite.arena;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.beamex.shamaschizm.stylite.Stylite;
/** One player-only decision per level tick. No outside entity/room scans. */
@EventBusSubscriber(modid="shamaschizm")
public final class Arena1Activity {
 private record Focus(long tick,List<AABB> boxes){}
 private static final Map<ServerLevel,Focus> CACHE=new WeakHashMap<>();
 private static Focus focus(ServerLevel level){
  Focus old=CACHE.get(level);if(old!=null&&old.tick==level.getGameTime())return old;
  List<AABB> boxes=new ArrayList<>();boolean any=false;
  if(level.dimension().identifier().equals(net.minecraft.resources.Identifier.fromNamespaceAndPath("shamaschizm","schizm"))){
   for(var p:level.players()){
    if(p.isSpectator()||!p.isAlive())continue;any=true;
    var zone=Arena1Zones.get(level).at(p.blockPosition());
    if(zone==null){boxes.clear();any=false;break;}
    if(!boxes.contains(zone.bounds()))boxes.add(zone.bounds());
   }
  }
  Focus f=new Focus(level.getGameTime(),any?List.copyOf(boxes):List.of());CACHE.put(level,f);return f;
 }
 public static boolean exclusive(Level level){return level instanceof ServerLevel s&&!focus(s).boxes.isEmpty();}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void tick(LevelTickEvent.Pre e){if(e.getLevel() instanceof ServerLevel l){CACHE.remove(l);focus(l);}}
 public static boolean frozen(Entity entity){
  if(entity instanceof Player||!(entity.level() instanceof ServerLevel l))return false;
  var boxes=focus(l).boxes;if(boxes.isEmpty())return false;
  for(AABB box:boxes)if(box.intersects(entity.getBoundingBox()))return false;
  return true;
 }
 @SubscribeEvent public static void attack(AttackEntityEvent e){if(e.getTarget() instanceof Stylite s&&!s.level().isClientSide())s.provoke(e.getEntity());}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void spawn(MobSpawnEvent.SpawnPlacementCheck e){
  if((e.getSpawnType()==EntitySpawnReason.NATURAL||e.getSpawnType()==EntitySpawnReason.CHUNK_GENERATION)
   &&(exclusive(e.getLevel().getLevel())||Arena1Zones.get(e.getLevel().getLevel()).at(e.getPos())!=null))e.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
 }
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void potential(LevelEvent.PotentialSpawns e){
  if(e.getLevel() instanceof ServerLevel l&&(exclusive(l)||Arena1Zones.get(l).at(e.getPos())!=null))e.setCanceled(true);
 }
 @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)CACHE.remove(l);}
}
