package net.beamex.shamaschizm.stylite.arena;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class ArenaSetupCommand {
 @SubscribeEvent public static void register(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("stylitearena").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
   .then(Commands.literal("set").then(Commands.argument("corner1",BlockPosArgument.blockPos()).then(Commands.argument("corner2",BlockPosArgument.blockPos()).then(Commands.argument("exit",BlockPosArgument.blockPos()).executes(c->{
    var p=BlockPosArgument.getBlockPos(c,"corner1");var q=BlockPosArgument.getBlockPos(c,"corner2");var exit=BlockPosArgument.getBlockPos(c,"exit");
    var box=BoundingBox.fromCorners(p,q);
    if(!box.isInside(exit)){c.getSource().sendFailure(Component.literal("The exit must lie inside the arena bounds, including its tunnel."));return 0;}
    Arena1Zones.get(c.getSource().getLevel()).add(c.getSource().getLevel(),box,exit);
    c.getSource().sendSuccess(()->Component.literal("arena1 registered. Place the Stylite on the central pillar; exit coordinates are the tunnel's far end at floor height."),false);return 1;
   }))))));
 }
}
