package net.beamex.shamaschizm.world.dungeon;

import java.util.concurrent.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** One worker, ordered validation requests. Never joins a worker from the server thread. */
final class DungeonPlanningJob implements AutoCloseable {
    private record Bounds(int x0,int y0,int z0,int x1,int y1,int z1) {}
    private final java.util.Map<Bounds,Boolean> answers=new java.util.HashMap<>();
    private record Check(BoundingBox box,CompletableFuture<Boolean> result) {}
    private final ConcurrentLinkedQueue<Check> checks=new ConcurrentLinkedQueue<>();
    private final ExecutorService executor=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"Schizm layout planner");t.setDaemon(true);return t;});
    final CompletableFuture<SchizmDungeonGenerator.Plan> result;
    private volatile boolean closed;
    DungeonPlanningJob(ServerLevel level,BlockPos origin,SchizmDungeonGenerator.Prepared prepared){
        Supplier<SchizmDungeonGenerator.Plan> planner=SchizmDungeonGenerator.planner(level,origin,prepared,this::check);
        result=CompletableFuture.supplyAsync(planner,executor);
    }
    private boolean check(BoundingBox box){
        var key=new Bounds(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ());
        Boolean cached=answers.get(key);if(cached!=null)return cached;
        boolean result=request(box);answers.put(key,result);return result;
    }
    private boolean request(BoundingBox box){
        if(closed)throw new CancellationException();
        var request=new Check(box,new CompletableFuture<>());checks.add(request);
        try{return request.result.get();}
        catch(InterruptedException ex){Thread.currentThread().interrupt();throw new CancellationException();}
        catch(ExecutionException ex){throw new CompletionException(ex.getCause());}
    }
    void pump(ServerLevel level,long deadline){
        // World access is exclusively here, on the server thread. Each answer is immutable.
        while(System.nanoTime()<deadline&&!result.isDone()){
            Check request=checks.poll();
            if(request==null){Thread.onSpinWait();continue;}
            try{request.result.complete(SchizmDungeonGenerator.untouchedWorld(level,request.box));}
            catch(RuntimeException ex){request.result.completeExceptionally(ex);}
            if(System.nanoTime()>=deadline)break;
        }
    }
    @Override public void close(){closed=true;result.cancel(true);executor.shutdownNow();for(Check check:checks)check.result.cancel(false);checks.clear();}
}
