package net.beamex.shamaschizm.stylite.arena;
import net.beamex.shamaschizm.stylite.StyliteRegistration;
import net.beamex.shamaschizm.rat.Rat;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class ArenaRegistration {
 public static EntityType<ArenaRat> RAT;public static EntityType<BindingRing> RING;public static EntityType<ArenaSpell> SPELL;
 @SubscribeEvent public static void register(RegisterEvent e){e.register(Registries.ENTITY_TYPE,h->{
  var rat=StyliteRegistration.id("arena_rat");RAT=EntityType.Builder.<ArenaRat>of(ArenaRat::new,MobCategory.MISC).sized(.42F,.38F).clientTrackingRange(6).updateInterval(3).build(ResourceKey.create(Registries.ENTITY_TYPE,rat));h.register(rat,RAT);
  var ring=StyliteRegistration.id("stylite_binding");RING=EntityType.Builder.<BindingRing>of(BindingRing::new,MobCategory.MISC).sized(.1F,.1F).clientTrackingRange(8).updateInterval(1).noSave().build(ResourceKey.create(Registries.ENTITY_TYPE,ring));h.register(ring,RING);
  var spell=StyliteRegistration.id("stylite_arena_spell");SPELL=EntityType.Builder.<ArenaSpell>of(ArenaSpell::new,MobCategory.MISC).sized(.1F,.1F).clientTrackingRange(8).updateInterval(1).noSave().build(ResourceKey.create(Registries.ENTITY_TYPE,spell));h.register(spell,SPELL);
 });}
 @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e){e.put(RAT,Rat.attributes().build());}
}
