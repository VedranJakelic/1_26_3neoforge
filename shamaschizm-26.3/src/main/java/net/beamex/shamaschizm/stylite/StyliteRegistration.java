package net.beamex.shamaschizm.stylite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class StyliteRegistration {
    public static EntityType<Stylite> TYPE;
    public static Item EGG;
    public static EntityType<ThrownRat> THROWN_RAT;
    public static SimpleParticleType BLOOD;
    public static Identifier id(String path){return Identifier.fromNamespaceAndPath("shamaschizm",path);}
    @SubscribeEvent public static void register(RegisterEvent e){
        e.register(Registries.ENTITY_TYPE,h->{var id=id("stylite");TYPE=EntityType.Builder.<Stylite>of(Stylite::new,MobCategory.MISC).sized(1.3F,3.9F).clientTrackingRange(12).updateInterval(1).build(ResourceKey.create(Registries.ENTITY_TYPE,id));h.register(id,TYPE);});
        e.register(Registries.ENTITY_TYPE,h->{var id=id("thrown_rat");THROWN_RAT=EntityType.Builder.<ThrownRat>of(ThrownRat::new,MobCategory.MISC).sized(.3F,.3F).clientTrackingRange(12).updateInterval(1).build(ResourceKey.create(Registries.ENTITY_TYPE,id));h.register(id,THROWN_RAT);});
        e.register(Registries.ITEM,h->{var id=id("stylite_spawn_egg");EGG=new SpawnEggItem(new Item.Properties().spawnEgg(TYPE).setId(ResourceKey.create(Registries.ITEM,id)));h.register(id,EGG);});
        e.register(Registries.PARTICLE_TYPE,h->{BLOOD=new SimpleParticleType(false);h.register(id("stylite_blood"),BLOOD);});
    }
    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e){e.put(TYPE,Stylite.attributes().build());}
    @SubscribeEvent public static void tab(BuildCreativeModeTabContentsEvent e){if(e.getTabKey().identifier().equals(Identifier.fromNamespaceAndPath("minecraft","spawn_eggs")))e.accept(EGG);}
}
