package net.beamex.shamaschizm.glistening;
import java.util.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.*;
/** Records only completed room volumes; does not change dungeon layout or room selection. */
public final class GlisteningDungeons extends SavedData {
    public record Room(BlockPos dungeon,BoundingBox box){
        static final Codec<Room> CODEC=RecordCodecBuilder.create(i->i.group(BlockPos.CODEC.fieldOf("dungeon").forGetter(Room::dungeon),BoundingBox.CODEC.fieldOf("box").forGetter(Room::box)).apply(i,Room::new));
    }
    private final List<Room> rooms=new ArrayList<>();
    private static final Codec<GlisteningDungeons> CODEC=Room.CODEC.listOf().xmap(GlisteningDungeons::new,d->d.rooms);
    private static final SavedDataType<GlisteningDungeons> TYPE=new SavedDataType<>(GlisteningRegistration.id("glistening_completed_rooms"),()->new GlisteningDungeons(List.of()),CODEC,null);
    private GlisteningDungeons(List<Room> list){rooms.addAll(list);}
    static GlisteningDungeons get(ServerLevel l){return l.getDataStorage().computeIfAbsent(TYPE);}
    public static void record(ServerLevel l,BlockPos dungeon,BoundingBox box){
        var data=get(l);if(data.rooms.stream().anyMatch(r->r.dungeon.equals(dungeon)&&r.box.equals(box)))return;
        data.rooms.add(new Room(dungeon.immutable(),new BoundingBox(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ())));data.setDirty();
    }
    private static BlockPos canonical(ServerLevel level,BlockPos p){
        var link=net.beamex.shamaschizm.world.PortalLinks.get(level).dungeonAt(p,net.beamex.shamaschizm.world.dungeon.SchizmDungeonGenerator.RESERVATION_RADIUS);
        return link==null?p:link.doorway();
    }
    BlockPos home(ServerLevel level,BlockPos p){
        var link=net.beamex.shamaschizm.world.PortalLinks.get(level).dungeonAt(p,net.beamex.shamaschizm.world.dungeon.SchizmDungeonGenerator.RESERVATION_RADIUS);
        if(link!=null)return link.doorway();
        return rooms.stream().filter(r->r.box.isInside(p)).map(Room::dungeon).findFirst().orElseGet(()->rooms.stream().filter(r->r.dungeon.distSqr(p)<512*512).min(Comparator.comparingDouble(r->r.dungeon.distSqr(p))).map(Room::dungeon).orElse(p.immutable()));
    }
    List<Room> rooms(ServerLevel level,BlockPos dungeon){return rooms.stream().filter(r->canonical(level,r.dungeon).equals(dungeon)).toList();}
    void observe(ServerLevel l,BlockPos p){
        if(rooms.stream().anyMatch(r->r.box.isInside(p)))return;
        // Old dungeons have no completion records: remember visited floor locations.
        BlockPos home=home(l,p);long count=rooms.stream().filter(r->r.dungeon.equals(home)).count();if(count>=256)return;
        record(l,home,new BoundingBox(p.getX(),p.getY(),p.getZ(),p.getX(),p.getY()+3,p.getZ()));
    }
}
