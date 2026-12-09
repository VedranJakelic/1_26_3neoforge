package net.beamex.shamaschizm.world.dungeon;
import java.util.*;
import com.google.gson.*;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
/** Durable planned work; all world writes stay on the server thread. */
@EventBusSubscriber(modid="shamaschizm")
public final class DungeonBuildQueue extends SavedData {
    public interface Work { int step(ServerLevel level); String snapshot(); String definition(); boolean protects(BlockPos pos); default boolean entryReady(){return true;} }
    private final LinkedHashMap<String,String> records=new LinkedHashMap<>();
    private final Map<String,String> definitions=new HashMap<>();
    private final Map<String,Work> live=new HashMap<>();
    private final Set<String> failed=new HashSet<>();
    private static final Codec<DungeonBuildQueue> CODEC=Codec.STRING.xmap(DungeonBuildQueue::read,DungeonBuildQueue::write);
    private static final SavedDataType<DungeonBuildQueue> TYPE=new SavedDataType<>(Identifier.fromNamespaceAndPath("shamaschizm","pending_dungeon_rooms"),DungeonBuildQueue::new,CODEC,null);
    public static DungeonBuildQueue get(ServerLevel l){return l.getDataStorage().computeIfAbsent(TYPE);}
    private static DungeonBuildQueue read(String text){var d=new DungeonBuildQueue();var root=JsonParser.parseString(text).getAsJsonObject();root.getAsJsonObject("jobs").entrySet().forEach(e->d.records.put(e.getKey(),e.getValue().getAsString()));root.getAsJsonObject("definitions").entrySet().forEach(e->d.definitions.put(e.getKey(),e.getValue().getAsString()));return d;}
    private String write(){var o=new JsonObject();var jobs=new JsonObject();var defs=new JsonObject();records.forEach(jobs::addProperty);definitions.forEach(defs::addProperty);o.add("jobs",jobs);o.add("definitions",defs);return o.toString();}
    public void add(String id,Work work){records.put(id,work.snapshot());definitions.put(id,work.definition());live.put(id,work);setDirty();}
    public boolean contains(String id){return records.containsKey(id);}
    public boolean failed(String id){return failed.contains(id);}
    public boolean entryReady(ServerLevel level,String id){return !contains(id)||work(level,id).entryReady();}
    public void cancel(String id){records.remove(id);definitions.remove(id);live.remove(id);failed.remove(id);setDirty();}
    private Work work(ServerLevel l,String id){return live.computeIfAbsent(id,key->SchizmDungeonGenerator.resumeBuild(l,records.get(key),definitions.get(key)));}
    public boolean protects(ServerLevel l,BlockPos p){
        if(DungeonPreloader.protects(l,p))return true;
        for(String id:records.keySet())try{if(work(l,id).protects(p))return true;}catch(RuntimeException ex){report(id,ex);}
        return false;
    }
    private void report(String id,RuntimeException ex){if(failed.add(id))org.slf4j.LoggerFactory.getLogger("shamaschizm").error("Paused unfinished dungeon {}; retained saved plan and barriers",id,ex);}
    @SubscribeEvent public static void tick(LevelTickEvent.Post e){
        if(!(e.getLevel() instanceof ServerLevel l))return;
        var q=get(l);if(q.records.isEmpty())return;
        var ids=new ArrayList<>(q.records.keySet());int start=(int)Math.floorMod(l.getGameTime(),ids.size());
        long deadline=System.nanoTime()+4_000_000L;
        // Bounded slices until the soft budget expires; rotating jobs prevents starvation.
        for(int i=0;i<ids.size();i++){
            String id=ids.get((start+i)%ids.size());if(q.failed.contains(id)||DungeonPreloader.pause(l,id))continue;
            try{
                Work w=q.work(l,id);int result;boolean changed=false;
                do{result=w.step(l);changed|=result==1;}while(result==1&&System.nanoTime()<deadline);
                if(result==2){q.records.remove(id);q.live.remove(id);q.definitions.remove(id);q.setDirty();break;}
                if(changed){q.records.put(id,w.snapshot());q.setDirty();break;}
            }catch(RuntimeException ex){q.report(id,ex);}
            if(System.nanoTime()>=deadline)break;
        }
    }
    @SubscribeEvent public static void breaking(net.neoforged.neoforge.event.level.block.BreakBlockEvent e){if(e.getLevel() instanceof ServerLevel l&&get(l).protects(l,e.getPos()))e.setCanceled(true);}
    @SubscribeEvent public static void placing(BlockEvent.EntityPlaceEvent e){if(e.getLevel() instanceof ServerLevel l&&get(l).protects(l,e.getPos()))e.setCanceled(true);}
    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate e){if(e.getLevel() instanceof ServerLevel l)e.getAffectedBlocks().removeIf(p->get(l).protects(l,p));}
    @SubscribeEvent public static void mobBreaking(net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent e){if(e.getEntity().level() instanceof ServerLevel l&&get(l).protects(l,e.getPos()))e.setCanceled(true);}
    @SubscribeEvent public static void fluid(BlockEvent.FluidPlaceBlockEvent e){if(e.getLevel() instanceof ServerLevel l&&get(l).protects(l,e.getPos()))e.setCanceled(true);}
    @SubscribeEvent public static void piston(net.neoforged.neoforge.event.level.PistonEvent.Pre e){
        if(!(e.getLevel() instanceof ServerLevel l))return;
        var q=get(l);
        if(q.protects(l,e.getPos())||q.protects(l,e.getFaceOffsetPos())){e.setCanceled(true);return;}
        var resolver=e.getStructureHelper();if(resolver==null||!resolver.resolve())return;
        for(BlockPos p:resolver.getToPush())if(q.protects(l,p)||q.protects(l,p.relative(resolver.getPushDirection()))){e.setCanceled(true);return;}
        for(BlockPos p:resolver.getToDestroy())if(q.protects(l,p)){e.setCanceled(true);return;}
    }
}
