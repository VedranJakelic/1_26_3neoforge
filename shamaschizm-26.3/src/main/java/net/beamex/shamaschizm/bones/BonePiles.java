package net.beamex.shamaschizm.bones;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class BonePiles {
    public static BonePileBlock BLOCK;
    public static Item ITEM;
    public static net.minecraft.world.entity.EntityType<BonePileEntity> TYPE;
    private static final Identifier ID=Identifier.fromNamespaceAndPath("shamaschizm","bone_pile");
    @SubscribeEvent public static void register(RegisterEvent e){
        e.register(Registries.ENTITY_TYPE,h->{
            var id=Identifier.fromNamespaceAndPath("shamaschizm","bone_pile_decoration");
            TYPE=net.minecraft.world.entity.EntityType.Builder.<BonePileEntity>of(BonePileEntity::new,net.minecraft.world.entity.MobCategory.MISC)
                .sized(1F,.06F).clientTrackingRange(10).updateInterval(20).build(ResourceKey.create(Registries.ENTITY_TYPE,id));h.register(id,TYPE);
        });
        e.register(Registries.BLOCK,h->{BLOCK=new BonePileBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK,ID))
            .sound(SoundType.BONE_BLOCK).pushReaction(PushReaction.POPPED));h.register(ID,BLOCK);});
        e.register(Registries.ITEM,h->{ITEM=new BlockItem(BLOCK,new Item.Properties().setId(ResourceKey.create(Registries.ITEM,ID)).useBlockDescriptionPrefix());h.register(ID,ITEM);});
    }
    @SubscribeEvent public static void creative(BuildCreativeModeTabContentsEvent e){if(e.getTabKey()==CreativeModeTabs.NATURAL_BLOCKS)e.accept(ITEM);}
}
