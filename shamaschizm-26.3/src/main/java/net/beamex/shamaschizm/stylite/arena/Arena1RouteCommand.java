package net.beamex.shamaschizm.stylite.arena;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import com.mojang.brigadier.arguments.BoolArgumentType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class Arena1RouteCommand {
 @SubscribeEvent public static void register(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("shamaschizm").then(Commands.literal("experimental").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
   .then(Commands.literal("arena1").executes(c->{c.getSource().sendSuccess(()->Component.literal("Experimental arena1="+Arena1Settings.get(c.getSource().getLevel()).enabled()+" (new dungeons only)."),false);return 1;})
    .then(Commands.argument("enabled",BoolArgumentType.bool()).executes(c->{
     var level=c.getSource().getLevel();boolean enabled=BoolArgumentType.getBool(c,"enabled");
     if(enabled){String error=validateRoute(level);if(error!=null){c.getSource().sendFailure(Component.literal("Cannot enable arena1 route: "+error));return 0;}}
     Arena1Settings.get(level).set(enabled);
     if(enabled)net.beamex.shamaschizm.experimental.ExperimentalSettings.get(level).setArenaGarden(false);
     c.getSource().sendSuccess(()->Component.literal("Experimental arena1 -> garden1 route "+(enabled?"enabled; arena2 route disabled":"disabled")+" for new dungeons."),true);return 1;
    })))));
 }
 private static String validateRoute(net.minecraft.server.level.ServerLevel level){
  try{
   for(String name:java.util.List.of("arena1","garden1")){
    var template=level.getStructureTemplateManager().get(net.minecraft.resources.Identifier.fromNamespaceAndPath("shamaschizm",name))
     .orElseThrow(()->new IllegalArgumentException("Missing structure: shamaschizm:"+name));
    var size=template.getSize();
    if(size.getX()<3||size.getX()>64||size.getY()<3||size.getY()>128||size.getZ()<3||size.getZ()>64)
     return name+": expected dimensions 3..64 x 3..128 x 3..64";
    var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
    var green=template.filterBlocks(net.minecraft.core.BlockPos.ZERO,settings,net.minecraft.world.level.block.Blocks.WOOL.green());
    if(green.size()!=1)return name+": requires one green entrance marker";
    var entrance=green.getFirst().pos();
    if(entrance.getZ()!=0||entrance.getX()<=0||entrance.getX()>=size.getX()-1)return name+": green entrance must be on the north face, away from corners";
    var red=template.filterBlocks(net.minecraft.core.BlockPos.ZERO,settings,net.minecraft.world.level.block.Blocks.WOOL.red());
    if(name.equals("arena1")&&red.size()!=1)return "arena1 must have exactly one red-wool exit";
    for(var marker:red){
     var q=marker.pos();int faces=(q.getX()==0?1:0)+(q.getX()==size.getX()-1?1:0)+(q.getZ()==0?1:0)+(q.getZ()==size.getZ()-1?1:0);
     if(faces!=1)return name+": red exit must be on one outer face, away from corners";
    }
   }
   return null;
  }catch(Exception exception){return exception.getMessage()==null?exception.toString():exception.getMessage();}
 }

}
