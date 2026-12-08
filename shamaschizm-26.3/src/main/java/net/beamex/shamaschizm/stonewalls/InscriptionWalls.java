package net.beamex.shamaschizm.stonewalls;

import net.beamex.shamaschizm.Shamaschizm;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Full 3x3 murals using ordinary block models and the shared whole-mural piston resolver. */
@EventBusSubscriber(modid="shamaschizm")
public final class InscriptionWalls {
    private static final String[] NAMES={"rhur_urv_wall","urv_chariot_wall","nibiru_warning_wall"};
    private static final Block[] BLOCKS=new Block[NAMES.length];
    private static final Item[] ITEMS=new Item[NAMES.length];
    private InscriptionWalls(){}
    @SubscribeEvent public static void register(RegisterEvent event){
        event.register(Registries.BLOCK,helper->{
            for(int i=0;i<NAMES.length;i++){
                var id=Shamaschizm.id(NAMES[i]);
                BLOCKS[i]=new StoneMuralBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)
                        .setId(ResourceKey.create(Registries.BLOCK,id)));
                helper.register(id,BLOCKS[i]);
            }
        });
        event.register(Registries.ITEM,helper->{
            for(int i=0;i<NAMES.length;i++){
                var id=Shamaschizm.id(NAMES[i]);
                ITEMS[i]=new BlockItem(BLOCKS[i],new Item.Properties()
                        .setId(ResourceKey.create(Registries.ITEM,id)).useBlockDescriptionPrefix());
                helper.register(id,ITEMS[i]);
            }
        });
    }
    @SubscribeEvent public static void creative(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey()==CreativeModeTabs.BUILDING_BLOCKS)
            for(Item item:ITEMS)event.accept(item);
    }
}
