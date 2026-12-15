package net.beamex.shamaschizm.stonewalls;

import net.beamex.shamaschizm.Shamaschizm;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Full 3x3 murals using ordinary block models and the shared whole-mural piston resolver. */
@EventBusSubscriber(modid="shamaschizm")
public final class AlchemicalWalls {
    private static final String[] NAMES={"double_dragon_wall","celestial_wheel_wall"};
    private static final Block[] BLOCKS=new Block[NAMES.length];
    private static final Item[] ITEMS=new Item[NAMES.length];
    private AlchemicalWalls(){}
    // Keep the extra pickaxe entries additive without replacing the project's shared tag file.
    @SubscribeEvent public static void miningTags(AddPackFindersEvent event) {
        event.addPackFinders(Shamaschizm.id("alchemical_wall_tools"), PackType.SERVER_DATA,
                Component.literal("Alchemical wall mining tags"), PackSource.BUILT_IN, true, Pack.Position.BOTTOM);
    }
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
