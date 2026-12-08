package net.beamex.shamaschizm.rat;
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
public final class RatRegistration {
    public static EntityType<Rat> TYPE;
    public static Item EGG;
    public static net.minecraft.sounds.SoundEvent SQUEAK,HURT,DEATH,THROW_SQUEAK,SPLAT;
    public static Identifier id(String path){return Identifier.fromNamespaceAndPath("shamaschizm",path);}
    @SubscribeEvent public static void register(RegisterEvent e){
        e.register(Registries.ENTITY_TYPE,h->{var id=id("rat");TYPE=EntityType.Builder.<Rat>of(Rat::new,MobCategory.MISC).sized(.38F,.38F).clientTrackingRange(12).updateInterval(1).build(ResourceKey.create(Registries.ENTITY_TYPE,id));h.register(id,TYPE);});
        e.register(Registries.ITEM,h->{var id=id("rat_spawn_egg");EGG=new SpawnEggItem(new Item.Properties().spawnEgg(TYPE).setId(ResourceKey.create(Registries.ITEM,id)));h.register(id,EGG);});
        e.register(Registries.SOUND_EVENT,h->{var splat=Identifier.fromNamespaceAndPath("shamaschizm_rat","splat");SPLAT=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(splat);h.register(splat,SPLAT);var thrown=Identifier.fromNamespaceAndPath("shamaschizm_rat","throw");THROW_SQUEAK=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(thrown);h.register(thrown,THROW_SQUEAK);SQUEAK=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("shamaschizm_rat","squeak"));HURT=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("shamaschizm_rat","hurt"));DEATH=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("shamaschizm_rat","death"));h.register(Identifier.fromNamespaceAndPath("shamaschizm_rat","squeak"),SQUEAK);h.register(Identifier.fromNamespaceAndPath("shamaschizm_rat","hurt"),HURT);h.register(Identifier.fromNamespaceAndPath("shamaschizm_rat","death"),DEATH);});
    }
    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e){e.put(TYPE,Rat.attributes().build());}
    @SubscribeEvent public static void tab(BuildCreativeModeTabContentsEvent e){if(e.getTabKey().identifier().equals(Identifier.fromNamespaceAndPath("minecraft","spawn_eggs")))e.accept(EGG);}
}
