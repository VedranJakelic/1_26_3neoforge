package net.beamex.shamaschizm.world.dungeon;

import java.util.*;
import java.util.concurrent.*;
import com.google.gson.*;
import com.mojang.serialization.Codec;
import net.beamex.shamaschizm.Shamaschizm;
import net.beamex.shamaschizm.world.*;
import net.beamex.shamaschizm.world.teleport.SchizmTeleporter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** A single-use spare per Schizm. Allocation, validation, saved state and claiming run on the server thread. */
@EventBusSubscriber(modid="shamaschizm")
public final class DungeonPreloader extends SavedData {
    private static final int SEPARATION=SchizmDungeonGenerator.RESERVATION_RADIUS*2+16;
    private static final Set<DungeonPreloader> LIVE=Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<BlockPos> reserved=new ArrayList<>();
    private final LinkedHashMap<BlockPos,CompletableFuture<BlockPos>> waiting=new LinkedHashMap<>();
    private BlockPos doorway,origin,arrival;
    private String jobId,signature="";
    private long sequence;
    private int failures;
    private transient Object resourceIdentity;
    private transient String currentSignature;
    private transient boolean settingsDeep,settingsRelics;
    private transient DungeonPlanningJob planning;
    private transient SchizmDungeonGenerator.Plan plan;
    private transient SchizmDungeonGenerator.Prepared prepared;
    private transient int validation;
    private transient long startedNanos;
    private static final Codec<DungeonPreloader> CODEC=Codec.STRING.xmap(DungeonPreloader::read,DungeonPreloader::write);
    private static final SavedDataType<DungeonPreloader> TYPE=new SavedDataType<>(Shamaschizm.id("dungeon_spare"),DungeonPreloader::new,CODEC,null);
    private static DungeonPreloader get(ServerLevel level){var d=level.getDataStorage().computeIfAbsent(TYPE);LIVE.add(d);return d;}
    private static DungeonPreloader read(String text){
        var d=new DungeonPreloader();var o=JsonParser.parseString(text).getAsJsonObject();
        d.sequence=o.get("sequence").getAsLong();d.signature=o.get("signature").getAsString();
        for(var p:o.getAsJsonArray("reserved"))d.reserved.add(BlockPos.of(p.getAsLong()));
        if(o.has("doorway")){d.doorway=BlockPos.of(o.get("doorway").getAsLong());d.origin=BlockPos.of(o.get("origin").getAsLong());}
        if(o.has("arrival"))d.arrival=BlockPos.of(o.get("arrival").getAsLong());
        if(o.has("job"))d.jobId=o.get("job").getAsString();
        return d;
    }
    private String write(){
        var o=new JsonObject();o.addProperty("sequence",sequence);o.addProperty("signature",signature);
        var r=new JsonArray();reserved.forEach(p->r.add(p.asLong()));o.add("reserved",r);
        if(doorway!=null){o.addProperty("doorway",doorway.asLong());o.addProperty("origin",origin.asLong());}
        if(arrival!=null)o.addProperty("arrival",arrival.asLong());if(jobId!=null)o.addProperty("job",jobId);
        return o.toString();
    }
    public static CompletableFuture<BlockPos> acquire(ServerLevel level,BlockPos source){
        var existing=PortalLinks.get(level).source(source);
        if(existing!=null)return CompletableFuture.completedFuture(existing.doorway());
        var d=get(level);
        return d.waiting.computeIfAbsent(source.immutable(),p->new CompletableFuture<>());
    }
    static boolean pause(ServerLevel level,String id){
        if(!level.dimension().equals(Schizm.KEY))return false;
        var d=get(level);
        return id.equals(d.jobId)&&d.waiting.isEmpty()&&level.getServer().getAverageTickTimeNanos()>40_000_000L;
    }
    static boolean protects(ServerLevel level,BlockPos p){
        if(!level.dimension().equals(Schizm.KEY))return false;
        var d=get(level);
        return d.doorway!=null&&Math.abs((long)p.getX()-d.doorway.getX())<=SchizmDungeonGenerator.RESERVATION_RADIUS
                &&Math.abs((long)p.getZ()-d.doorway.getZ())<=SchizmDungeonGenerator.RESERVATION_RADIUS;
    }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level)||!level.dimension().equals(Schizm.KEY))return;
        var d=get(level);
        try{d.advance(level);}catch(RuntimeException ex){d.failed(level,ex);}
    }
    private void advance(ServerLevel level){
        if(startedNanos==0)startedNanos=System.nanoTime();
        if(level.getServer().getPlayerList().getPlayers().isEmpty())return;
        // PortalLinks and this ledger are separate SavedData files. Recover a claim
        // whose link reached disk before the spare ledger, without cancelling its build.
        if(doorway!=null&&PortalLinks.get(level).dungeonAt(doorway,SchizmDungeonGenerator.MAX_ROOM_WIDTH*2)!=null){
            if(planning!=null){planning.close();planning=null;}plan=null;
            doorway=null;origin=null;arrival=null;jobId=null;prepared=null;setDirty();
        }
        var settings=net.beamex.shamaschizm.experimental.ExperimentalSettings.get(level);
        Object resources=level.getServer().getResourceManager();
        if(resourceIdentity!=resources||settingsDeep!=settings.deepRooms()||settingsRelics!=settings.allRelics()){
            resourceIdentity=resources;settingsDeep=settings.deepRooms();settingsRelics=settings.allRelics();
            currentSignature=SchizmDungeonGenerator.fingerprint(level)+":"+settingsDeep+":"+settingsRelics+":room-labels-v1:portal-storage-v2";
            if(doorway!=null&&!currentSignature.equals(signature))retire(level);
        }
        if(failures>=3){failWaiting(new IllegalStateException("Three bounded dungeon plans failed; reload the world after checking the room templates."));return;}
        boolean foreground=!waiting.isEmpty();
        if(!foreground&&level.getServer().getAverageTickTimeNanos()>40_000_000L)return;
        long deadline=System.nanoTime()+2_000_000L;
        if(doorway==null){start(level);return;}
        if(planning!=null){
            planning.pump(level,deadline);
            if(!planning.result.isDone())return;
            plan=planning.result.join();planning.close();planning=null;
            if(plan==null)throw new IllegalStateException("No valid two-stage dungeon fits the bounded search");
            validation=0;
            Shamaschizm.LOGGER.info("Schizm background plan ready at {} after {} ms",origin,(System.nanoTime()-startedNanos)/1_000_000);
        }
        if(plan!=null){
            var boxes=SchizmDungeonGenerator.boxes(plan);
            do{
                if(!SchizmDungeonGenerator.untouchedWorld(level,boxes.get(validation++)))throw new IllegalStateException("Reserved terrain changed during planning");
            }while(validation<boxes.size()&&System.nanoTime()<deadline);
            if(validation<boxes.size())return;
            jobId="spare_"+Long.toUnsignedString(origin.asLong());
            DungeonBuildQueue.get(level).add(jobId,SchizmDungeonGenerator.deferred(level,plan));
            plan=null;setDirty();return;
        }
        if(jobId==null){ // Restart interrupted planning before any placement: restart the same seed/origin.
            prepared=SchizmDungeonGenerator.prepare(level,doorway.getY()-1,level.getSeed()^doorway.asLong());
            if(prepared==null)throw new IllegalStateException("Invalid dungeon templates");
            planning=new DungeonPlanningJob(level,origin,prepared);return;
        }
        var queue=DungeonBuildQueue.get(level);
        if(queue.failed(jobId))throw new IllegalStateException("Spare placement failed; inspect the retained dungeon job");
        if(!queue.entryReady(level,jobId))return;
        if(arrival==null){
            if(prepared==null)prepared=SchizmDungeonGenerator.prepare(level,doorway.getY()-1,level.getSeed()^doorway.asLong());
            if(prepared==null)throw new IllegalStateException("Invalid entrance template");
            arrival=SchizmTeleporter.findArrival(level,origin,prepared);
            if(arrival==null)throw new IllegalStateException("Completed entrance has no safe arrival beside its return portal");
            setDirty();
            Shamaschizm.LOGGER.info("Schizm spare entrance ready at {} after {} ms",origin,(System.nanoTime()-startedNanos)/1_000_000);
        }
        if(waiting.isEmpty())return;
        var iterator=waiting.entrySet().iterator();var request=iterator.next();iterator.remove();
        // Claim and persist the real return destination before completing the waiting player's future.
        PortalLinks.get(level).add(new PortalLinks.Link(request.getKey(),arrival));
        BlockPos ready=arrival;doorway=null;origin=null;arrival=null;jobId=null;prepared=null;failures=0;setDirty();
        Shamaschizm.LOGGER.info("Schizm spare assigned once to portal {} at {}",request.getKey(),ready);
        request.getValue().complete(ready);
    }
    private void start(ServerLevel level){
        startedNanos=System.nanoTime();
        int y=level.getMaxY()-SchizmDungeonGenerator.MAX_ROOM_HEIGHT;
        int max=(int)Math.min(29_999_000,level.getWorldBorder().getSize()/2-SEPARATION);
        for(int tries=0;tries<1024;tries++){
            long serial=sequence++;
            // Expanding square spiral: bounded integer cells, never reused even after failed builds.
            long ring=(long)Math.ceil((Math.sqrt(serial+1)-1)/2);long edge=Math.max(1,ring*2),offset=serial-(2*ring-1)*(2*ring-1);
            long cx,cz;
            if(ring==0){cx=0;cz=0;}
            else if(offset<edge){cx=ring;cz=-ring+offset;}
            else if(offset<2*edge){cx=ring-(offset-edge);cz=ring;}
            else if(offset<3*edge){cx=-ring;cz=ring-(offset-2*edge);}
            else{cx=-ring+(offset-3*edge);cz=-ring;}
            long x=cx*SEPARATION,z=cz*SEPARATION;
            if(Math.abs(x)>max||Math.abs(z)>max)continue;
            BlockPos candidate=new BlockPos((int)x,y,(int)z);
            if(PortalLinks.get(level).reserved(candidate,SEPARATION)||reserved.stream().anyMatch(p->Math.abs((long)p.getX()-x)<SEPARATION&&Math.abs((long)p.getZ()-z)<SEPARATION))continue;
            prepared=SchizmDungeonGenerator.prepare(level,y-1,level.getSeed()^candidate.asLong());
            if(prepared==null)throw new IllegalStateException("Invalid dungeon templates");
            doorway=candidate;origin=candidate.subtract(prepared.startExit());reserved.add(candidate);signature=currentSignature;setDirty();
            planning=new DungeonPlanningJob(level,origin,prepared);return;
        }
        throw new IllegalStateException("No free dungeon reservation within the world border");
    }
    private void retire(ServerLevel level){
        if(planning!=null){planning.close();planning=null;}plan=null;
        if(jobId!=null)DungeonBuildQueue.get(level).cancel(jobId);
        doorway=null;origin=null;arrival=null;jobId=null;prepared=null;setDirty();
        // Retired locations remain reserved; never overwrite a half-built dungeon.
    }
    private void failed(ServerLevel level,RuntimeException error){
        Shamaschizm.LOGGER.error("Dungeon preloading failed (bounded attempt {})",failures+1,error);
        retire(level);failures++;failWaiting(error);
    }
    private void failWaiting(RuntimeException error){waiting.values().forEach(f->f.completeExceptionally(error));waiting.clear();}
    @SubscribeEvent public static void stop(net.neoforged.neoforge.event.server.ServerStoppingEvent event){
        for(var d:LIVE){if(d.planning!=null)d.planning.close();d.failWaiting(new IllegalStateException("Server stopping"));}
        LIVE.clear();SchizmDungeonGenerator.invalidateCaches();
    }
}
