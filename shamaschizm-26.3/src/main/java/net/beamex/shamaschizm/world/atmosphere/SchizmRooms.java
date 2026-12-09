package net.beamex.shamaschizm.world.atmosphere;
import java.util.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.*;
/** Metadata only; completed room geometry, generator choices and block palettes stay unchanged. */
public final class SchizmRooms extends SavedData {
 public record Room(BoundingBox box,int order){
  static final Codec<Room> CODEC=RecordCodecBuilder.create(i->i.group(BoundingBox.CODEC.fieldOf("box").forGetter(Room::box),Codec.INT.fieldOf("order").forGetter(Room::order)).apply(i,Room::new));
 }
 private final List<Room> rooms;
 private static final Codec<SchizmRooms> CODEC=Room.CODEC.listOf().xmap(SchizmRooms::new,d->d.rooms);
 private static final SavedDataType<SchizmRooms> TYPE=new SavedDataType<>(Identifier.fromNamespaceAndPath("shamaschizm","room_atmosphere"),()->new SchizmRooms(List.of()),CODEC,null);
 private SchizmRooms(List<Room> saved){rooms=new ArrayList<>(saved);}
 public static SchizmRooms get(ServerLevel level){return level.getDataStorage().computeIfAbsent(TYPE);}
 public static void record(ServerLevel level,BoundingBox box,int order){var d=get(level);if(d.rooms.stream().anyMatch(r->r.box.equals(box)))return;d.rooms.add(new Room(new BoundingBox(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ()),order));d.setDirty();}
 public List<Room> near(ServerLevel level,BlockPos p){
  var result=new ArrayList<Room>();
  // Old spawning records already know complete room volumes and ownership order.
  for(var box:net.beamex.shamaschizm.world.dungeon.DeepRoomZones.get(level).nearbyRoomBounds(p))result.add(new Room(box,-1));
  for(var room:rooms.stream().filter(r->p.getX()>=r.box.minX()-160&&p.getX()<=r.box.maxX()+160&&p.getZ()>=r.box.minZ()-160&&p.getZ()<=r.box.maxZ()+160).sorted(Comparator.comparingInt(Room::order)).toList()){
   if(result.stream().noneMatch(r->r.box.equals(room.box)))result.add(room);
  }
  return List.copyOf(result);
 }
}
