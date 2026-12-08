package net.beamex.shamaschizm.glistening;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.common.world.chunk.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
@EventBusSubscriber(modid="shamaschizm")
public final class GlisteningRegistration {
    public static EntityType<GlisteningOne> TYPE;
    public static Item EGG;
    public static GlisteningLightBlock LIGHT;
    static Identifier id(String path){return Identifier.fromNamespaceAndPath("shamaschizm",path);}
    private record Pending(ServerLevel level,UUID owner,Set<Long> chunks,long deadline){}
    private static final List<Pending> PENDING=new ArrayList<>();
    public static final TicketController TICKETS=new TicketController(id("glistening_wanderer"),(level,helper)->{
        helper.getBlockTickets().keySet().forEach(helper::removeAllTickets);
        helper.getEntityTickets().forEach((owner,set)->{
            Set<Long> chunks=new HashSet<>();set.normal().forEach((long n)->chunks.add(n));set.naturalSpawning().forEach((long n)->chunks.add(n));
            if(chunks.size()>2)helper.removeAllTickets(owner);
            else PENDING.add(new Pending(level,owner,chunks,level.getGameTime()+200));
        });
    });
    @SubscribeEvent public static void register(RegisterEvent e){
        e.register(Registries.ENTITY_TYPE,h->{var id=id("glistening_one");TYPE=EntityType.Builder.<GlisteningOne>of(GlisteningOne::new,MobCategory.CREATURE).sized(.6F,2.05F).eyeHeight(1.8125F).clientTrackingRange(12).updateInterval(2).build(ResourceKey.create(Registries.ENTITY_TYPE,id));h.register(id,TYPE);});
        e.register(Registries.ITEM,h->{var id=id("glistening_one_spawn_egg");EGG=new SpawnEggItem(new Item.Properties().spawnEgg(TYPE).setId(ResourceKey.create(Registries.ITEM,id)));h.register(id,EGG);});
        e.register(Registries.BLOCK,h->{var id=id("glistening_eye_light");LIGHT=new GlisteningLightBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK,id)).replaceable().noCollision().noOcclusion().noLootTable().strength(0).lightLevel(s->0).pushReaction(PushReaction.POPPED).isValidSpawn((s,l,p,t)->false));h.register(id,LIGHT);});
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void joining(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel level)||!(e.getEntity() instanceof GlisteningOne one))return;
        var memory=GlisteningMemory.get(level);memory.sync(one);
        if(!one.isAlive()||!level.dimension().equals(net.beamex.shamaschizm.world.Schizm.KEY))return;
        var home=GlisteningDungeons.get(level).home(level,one.blockPosition());one.bindDungeon(home);
        if(!memory.claim(level,home,one.getUUID()))e.setCanceled(true);
    }
    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e){e.put(TYPE,GlisteningOne.attributes().build());}
    @SubscribeEvent public static void tab(BuildCreativeModeTabContentsEvent e){if(e.getTabKey()==CreativeModeTabs.SPAWN_EGGS)e.accept(EGG);}
    @SubscribeEvent public static void targets(LivingChangeTargetEvent e){if(e.getNewAboutToBeSetTarget() instanceof GlisteningOne)e.setNewAboutToBeSetTarget(null);}
    @SubscribeEvent public static void tickets(RegisterTicketControllersEvent e){e.register(TICKETS);}
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        var iterator=PENDING.iterator();while(iterator.hasNext()){
            var p=iterator.next();var entity=p.level.getEntity(p.owner);
            if(entity==null&&p.level.getGameTime()<p.deadline)continue;
            for(long key:p.chunks){var c=ChunkPos.unpack(key);TICKETS.forceChunk(p.level,p.owner,c.x(),c.z(),false,true);TICKETS.forceChunk(p.level,p.owner,c.x(),c.z(),false,false);}
            if(entity instanceof GlisteningOne one&&one.isAlive())one.refreshTicket();else GlisteningMemory.get(p.level).release(p.owner);iterator.remove();
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){PENDING.clear();}
}
