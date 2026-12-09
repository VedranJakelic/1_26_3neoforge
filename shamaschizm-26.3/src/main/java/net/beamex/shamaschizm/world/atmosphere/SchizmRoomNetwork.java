package net.beamex.shamaschizm.world.atmosphere;
import java.util.*;
import net.beamex.shamaschizm.world.Schizm;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class SchizmRoomNetwork {
 private static volatile List<BoundingBox> clientRooms=List.of();
 private static volatile long received;
 public static void clear(){clientRooms=List.of();received=0;}
 public static String name(BlockPos p){
  if(System.nanoTime()-received<5_000_000_000L)for(var box:clientRooms)if(box.isInside(p))return SchizmFog.bowels(box.minY())?"The Bowels":"Schizm";
  // Only a recorded room can be The Bowels; height alone never assigns it.
  return "Schizm";
 }
 public record Rooms(List<BoundingBox> boxes) implements CustomPacketPayload {
  public static final Type<Rooms> TYPE=new Type<>(Identifier.fromNamespaceAndPath("shamaschizm","room_labels"));
  public static final StreamCodec<RegistryFriendlyByteBuf,Rooms> CODEC=new StreamCodec<>(){
   public Rooms decode(RegistryFriendlyByteBuf b){int count=b.readVarInt();if(count<0||count>4096)throw new IllegalArgumentException("Too many room labels");var boxes=new ArrayList<BoundingBox>(count);for(int i=0;i<count;i++)boxes.add(new BoundingBox(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt()));return new Rooms(List.copyOf(boxes));}
   public void encode(RegistryFriendlyByteBuf b,Rooms m){b.writeVarInt(m.boxes.size());for(var box:m.boxes){b.writeInt(box.minX());b.writeInt(box.minY());b.writeInt(box.minZ());b.writeInt(box.maxX());b.writeInt(box.maxY());b.writeInt(box.maxZ());}}
  };
  public Type<Rooms> type(){return TYPE;}
 }
 @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){e.registrar("1").playToClient(Rooms.TYPE,Rooms.CODEC,(m,c)->{clientRooms=m.boxes;received=System.nanoTime();});}
 @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%40!=0||!p.level().dimension().equals(Schizm.KEY))return;
  var boxes=SchizmRooms.get(p.level()).near(p.level(),p.blockPosition()).stream().limit(4096).map(SchizmRooms.Room::box).toList();
  PacketDistributor.sendToPlayer(p,new Rooms(boxes));
 }
}
