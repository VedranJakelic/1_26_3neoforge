package net.beamex.shamaschizm.glistening;
import java.util.*;
import net.beamex.shamaschizm.world.Schizm;
import net.beamex.shamaschizm.world.dungeon.GardenZoneEntity;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class GlisteningSpawning {
    private static boolean safe(ServerLevel l,BlockPos p,GlisteningOne one){
        if(p.getY()>=140||p.getY()<=l.getMinY()||!l.hasChunkAt(p)||!l.getWorldBorder().isWithinBounds(p)||GardenZoneEntity.contains(l,p)||net.beamex.shamaschizm.stylite.arena.Arena1Zones.get(l).at(p)!=null)return false;
        var floor=l.getBlockState(p.below());
        if(!floor.isFaceSturdy(l,p.below(),Direction.UP)||!floor.getFluidState().isEmpty()||floor.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK))return false;
        var box=new AABB(p.getX()+.2,p.getY(),p.getZ()+.2,p.getX()+.8,p.getY()+2.05,p.getZ()+.8);
        return l.noCollision(one,box)&&!l.containsAnyLiquid(box);
    }
    private static boolean unseen(ServerLevel l,Vec3 p,double range){return l.players().stream().noneMatch(player->player.isAlive()&&!player.isSpectator()&&player.distanceToSqr(p)<range*range);}
    @SubscribeEvent public static void tick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel l)||!l.dimension().equals(Schizm.KEY)||l.getGameTime()%1200!=0)return;
        if(net.beamex.shamaschizm.stylite.arena.Arena1Activity.exclusive(l))return;
        var data=GlisteningDungeons.get(l);List<GlisteningOne> traders=new ArrayList<>();
        for(var e:l.getAllEntities())if(e instanceof GlisteningOne one&&one.isAlive())traders.add(one);
        for(var player:l.players()){
            if(!player.isAlive()||player.isSpectator()||player.getY()>=140)continue;
            if(safe(l,player.blockPosition(),null))data.observe(l,player.blockPosition());
            if(traders.size()>=3||!l.getGameRules().get(GameRules.SPAWN_MOBS)||l.getRandom().nextFloat()>=.2F)continue;
            BlockPos home=data.home(l,player.blockPosition());
            if(GlisteningMemory.get(l).occupied(l,home))continue;
            if(traders.stream().anyMatch(t->home.equals(t.dungeon())||t.distanceToSqr(player)<192*192))continue;
            for(int attempt=0;attempt<24;attempt++){
                double angle=l.getRandom().nextDouble()*Math.PI*2,radius=24+l.getRandom().nextInt(25);
                BlockPos column=player.blockPosition().offset((int)(Math.cos(angle)*radius),8,(int)(Math.sin(angle)*radius));
                if(!l.hasChunkAt(column))continue;
                for(int dy=0;dy<17;dy++){
                    BlockPos p=column.below(dy);if(!safe(l,p,null)||!unseen(l,Vec3.atBottomCenterOf(p),20))continue;
                    var one=GlisteningRegistration.TYPE.create(l,EntitySpawnReason.NATURAL);if(one==null)return;
                    one.snapTo(p.getX()+.5,p.getY(),p.getZ()+.5,l.getRandom().nextFloat()*360,0);
                    one.bindDungeon(home);data.observe(l,p);
                    if(l.addFreshEntity(one)){one.updateTicket();traders.add(one);}return;
                }
            }
        }
    }
    static boolean relocate(ServerLevel l,GlisteningOne one){
        if(!l.dimension().equals(Schizm.KEY))return false;
        var data=GlisteningDungeons.get(l);if(one.dungeon()==null)one.bindDungeon(data.home(l,one.blockPosition()));
        var rooms=data.rooms(l,one.dungeon());
        boolean mapped=rooms.stream().anyMatch(r->r.box().getXSpan()>1||r.box().getZSpan()>1);
        net.minecraft.world.level.levelgen.structure.BoundingBox b;
        if(mapped)b=rooms.get(l.getRandom().nextInt(rooms.size())).box();
        else {
            // Existing dungeons predate the room hook. Probe one bounded column
            // near this dungeon, rather than waiting forever for a second observation.
            double angle=l.getRandom().nextDouble()*Math.PI*2,radius=32+l.getRandom().nextInt(129);
            int px=one.dungeon().getX()+(int)(Math.cos(angle)*radius),pz=one.dungeon().getZ()+(int)(Math.sin(angle)*radius);
            int y=(int)one.getY();b=new net.minecraft.world.level.levelgen.structure.BoundingBox(px,Math.max(l.getMinY()+1,y-48),pz,px,Math.min(139,y+48),pz);
        }
        if(b.minY()>=140)return false;
        // One destination chunk per retry; no broad synchronous chunk generation scan.
        int x=b.minX()+l.getRandom().nextInt(b.getXSpan()),z=b.minZ()+l.getRandom().nextInt(b.getZSpan());
        l.getChunk(x>>4,z>>4);
        int top=Math.min(139,b.maxY()),span=Math.min(128,top-b.minY()+1);if(span<=0)return false;
        int offset=l.getRandom().nextInt(span);
        for(int n=0;n<span;n++){
            var p=new BlockPos(x,b.minY()+(offset+n)%span,z);
            if(one.distanceToSqr(Vec3.atBottomCenterOf(p))<32*32||!unseen(l,Vec3.atBottomCenterOf(p),48)||!safe(l,p,one))continue;
            data.observe(l,p);one.teleportTo(p.getX()+.5,p.getY(),p.getZ()+.5);one.setDeltaMovement(Vec3.ZERO);one.fallDistance=0;return true;
        }
        return false;
    }
}
