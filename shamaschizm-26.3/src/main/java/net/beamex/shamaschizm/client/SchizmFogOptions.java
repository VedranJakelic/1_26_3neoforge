package net.beamex.shamaschizm.client;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
/** Every client chooses independently, without operator privileges or server messages. */
@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class SchizmFogOptions {
 private static final SchizmFogPreference OPTION=new SchizmFogPreference(FMLPaths.CONFIGDIR.get().resolve("shamaschizm-fog-client.properties"));
 public static boolean enabled(){return OPTION.enabled();}
 private static int status(CommandSourceStack source){source.sendSuccess(()->Component.literal("Your Schizm fog is "+(enabled()?"ON":"OFF")+". Use /schizmfog on or /schizmfog off."),false);return 1;}
 private static int set(CommandSourceStack source,boolean value){
  try{OPTION.setEnabled(value);return status(source);}
  catch(java.io.IOException ex){source.sendFailure(Component.literal("Could not save your fog preference; it has not changed."));return 0;}
 }
 @SubscribeEvent public static void register(RegisterClientCommandsEvent event){
  event.getDispatcher().register(Commands.literal("schizmfog").executes(c->status(c.getSource()))
   .then(Commands.literal("on").executes(c->set(c.getSource(),true)))
   .then(Commands.literal("off").executes(c->set(c.getSource(),false)))
   .then(Commands.literal("toggle").executes(c->set(c.getSource(),!enabled()))));
 }
}
