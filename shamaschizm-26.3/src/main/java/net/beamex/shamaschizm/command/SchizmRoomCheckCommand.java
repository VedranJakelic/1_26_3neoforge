package net.beamex.shamaschizm.command;
import net.beamex.shamaschizm.world.Schizm;
import net.beamex.shamaschizm.world.atmosphere.*;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
@EventBusSubscriber(modid="shamaschizm")
public final class SchizmRoomCheckCommand {
 @SubscribeEvent public static void register(RegisterCommandsEvent event){
  event.getDispatcher().register(Commands.literal("schizmroom").executes(c->{
   var player=c.getSource().getPlayerOrException();
   if(!player.level().dimension().equals(Schizm.KEY)){c.getSource().sendFailure(Component.literal("Run this inside the Schizm."));return 0;}
   var rooms=SchizmRooms.get(player.level()).near(player.level(),player.blockPosition());
   var found=rooms.stream().filter(r->r.box().isInside(player.blockPosition())).findFirst();
   String result=found.map(r->"Room base Y="+r.box().minY()+", top Y="+r.box().maxY()+", label="+(SchizmFog.bowels(r.box().minY())?"The Bowels":"Schizm")+", bounds="+r.box()).orElse("No saved room boundary at this position. This older/unrecorded area stays Schizm; height alone does not classify it.");
   PacketDistributor.sendToPlayer(player,new SchizmRoomNetwork.Rooms(rooms.stream().limit(4096).map(SchizmRooms.Room::box).toList()));
   c.getSource().sendSuccess(()->Component.literal("[Room fix 1] "+result+" Nearby recorded rooms: "+rooms.size()+". Refreshed client room labels."),false);
   return 1;
  }));
 }
}
