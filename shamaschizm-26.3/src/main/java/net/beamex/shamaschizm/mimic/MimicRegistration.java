package net.beamex.shamaschizm.mimic;
import net.beamex.shamaschizm.Shamaschizm;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class MimicRegistration {
 public static EntityType<ChestMimic> TYPE;public static Item EGG;
 @SubscribeEvent public static void register(RegisterEvent e){
  e.register(Registries.ENTITY_TYPE,h->{var id=Shamaschizm.id("chest_mimic");TYPE=EntityType.Builder.<ChestMimic>of(ChestMimic::new,MobCategory.MONSTER).sized(.875F,.875F).clientTrackingRange(10).updateInterval(1).noLootTable().build(ResourceKey.create(Registries.ENTITY_TYPE,id));h.register(id,TYPE);});
  e.register(Registries.ITEM,h->{var id=Shamaschizm.id("chest_mimic_spawn_egg");EGG=new SpawnEggItem(new Item.Properties().spawnEgg(TYPE).setId(ResourceKey.create(Registries.ITEM,id)));h.register(id,EGG);});
 }
 @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e){e.put(TYPE,ChestMimic.attributes().build());}
 @SubscribeEvent public static void tab(BuildCreativeModeTabContentsEvent e){if(e.getTabKey()==CreativeModeTabs.SPAWN_EGGS)e.accept(EGG);}
}
