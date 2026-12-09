package net.beamex.shamaschizm.stylite;
import net.beamex.shamaschizm.Shamaschizm;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
/** Registered events, with randomized recordings selected by sounds.json. */
@EventBusSubscriber(modid="shamaschizm")
public final class StyliteAudio {
 public static SoundEvent AGGRO,PHASE2,PRAY,FEEDING,BIND,CHAIN;
 @SubscribeEvent public static void register(RegisterEvent event){event.register(Registries.SOUND_EVENT,h->{
  AGGRO=SoundEvent.createVariableRangeEvent(Shamaschizm.id("stylite_aggro"));h.register(AGGRO.location(),AGGRO);
  PHASE2=SoundEvent.createVariableRangeEvent(Shamaschizm.id("stylite_phase2"));h.register(PHASE2.location(),PHASE2);
  PRAY=SoundEvent.createVariableRangeEvent(Shamaschizm.id("stylite_pray"));h.register(PRAY.location(),PRAY);
  FEEDING=SoundEvent.createVariableRangeEvent(Shamaschizm.id("stylite_feeding"));h.register(FEEDING.location(),FEEDING);
  BIND=SoundEvent.createVariableRangeEvent(Shamaschizm.id("stylite_bind"));h.register(BIND.location(),BIND);
  CHAIN=SoundEvent.createVariableRangeEvent(Shamaschizm.id("stylite_chain"));h.register(CHAIN.location(),CHAIN);
 });}
 public static void at(ServerLevel level,Vec3 position,SoundEvent sound,float volume){level.playSound(null,position.x,position.y,position.z,sound,SoundSource.HOSTILE,volume,1F);}
 public static void binding(ServerLevel level,Vec3 position){at(level,position,BIND,1.8F);at(level,position,CHAIN,1.5F);}
}
