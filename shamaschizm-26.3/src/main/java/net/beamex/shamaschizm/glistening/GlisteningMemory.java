package net.beamex.shamaschizm.glistening;
import java.util.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.*;
/** World-wide gifts; per-dimension dungeon occupancy survives entity unloading. */
public final class GlisteningMemory extends SavedData {
    private ItemStack skull=ItemStack.EMPTY,tongue=ItemStack.EMPTY;
    private final Map<String,String> owners=new HashMap<>();
    private static final Codec<GlisteningMemory> CODEC=RecordCodecBuilder.create(i->i.group(
        ItemStack.OPTIONAL_CODEC.optionalFieldOf("skull",ItemStack.EMPTY).forGetter(d->d.skull),
        ItemStack.OPTIONAL_CODEC.optionalFieldOf("tongue",ItemStack.EMPTY).forGetter(d->d.tongue),
        Codec.unboundedMap(Codec.STRING,Codec.STRING).optionalFieldOf("owners",Map.of()).forGetter(d->d.owners)
    ).apply(i,GlisteningMemory::new));
    private static final SavedDataType<GlisteningMemory> TYPE=new SavedDataType<>(GlisteningRegistration.id("glistening_shared_memory"),()->new GlisteningMemory(ItemStack.EMPTY,ItemStack.EMPTY,Map.of()),CODEC,null);
    private GlisteningMemory(ItemStack skull,ItemStack tongue,Map<String,String> owners){this.skull=skull;this.tongue=tongue;this.owners.putAll(owners);}
    static GlisteningMemory get(ServerLevel l){return l.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);}
    private static String key(ServerLevel l,BlockPos dungeon){return l.dimension().identifier()+"/"+dungeon.asLong();}
    boolean occupied(ServerLevel l,BlockPos dungeon){return owners.containsKey(key(l,dungeon));}
    boolean claim(ServerLevel l,BlockPos dungeon,UUID id){
        String k=key(l,dungeon),owner=owners.get(k),value=id.toString();
        if(owner!=null&&!owner.equals(value))return false;
        if(owner==null){owners.put(k,value);setDirty();}return true;
    }
    void release(UUID id){if(owners.values().removeIf(id.toString()::equals))setDirty();}
    boolean give(ItemStack gift,boolean head){
        if(!(head?skull:tongue).isEmpty())return false;
        if(head)skull=gift.copyWithCount(1);else tongue=gift.copyWithCount(1);setDirty();return true;
    }
    void sync(GlisteningOne one){
        // Import pre-update gifts once before replacing an individual representation.
        if(skull.isEmpty()&&!one.getItemBySlot(EquipmentSlot.HEAD).isEmpty())give(one.getItemBySlot(EquipmentSlot.HEAD),true);
        if(tongue.isEmpty()&&!one.tongue().isEmpty())give(one.tongue(),false);
        one.applySharedGifts(skull,tongue);
    }
    void syncAll(ServerLevel level){
        for(var world:level.getServer().getAllLevels())for(var entity:world.getAllEntities())
            if(entity instanceof GlisteningOne one&&one.isAlive())sync(one);
    }
}
