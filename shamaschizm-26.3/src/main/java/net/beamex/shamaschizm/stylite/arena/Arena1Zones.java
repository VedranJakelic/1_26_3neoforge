package net.beamex.shamaschizm.stylite.arena;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.*;
import net.minecraft.world.phys.*;
/** Persisted before the generator removes connection wool; rotations already applied. */
public final class Arena1Zones extends SavedData {
 public record Zone(BoundingBox box,BlockPos exit){
  static final Codec<Zone> CODEC=RecordCodecBuilder.create(i->i.group(BoundingBox.CODEC.fieldOf("box").forGetter(Zone::box),BlockPos.CODEC.fieldOf("exit").forGetter(Zone::exit)).apply(i,Zone::new));
  public AABB bounds(){return new AABB(box.minX(),box.minY(),box.minZ(),box.maxX()+1,box.maxY()+1,box.maxZ()+1);}
 }
 private final List<Zone> zones;
 private static final Codec<Arena1Zones> CODEC=Zone.CODEC.listOf().xmap(Arena1Zones::new,d->d.zones);
 private static final SavedDataType<Arena1Zones> TYPE=new SavedDataType<>(Identifier.fromNamespaceAndPath("shamaschizm","stylite_arenas"),()->new Arena1Zones(List.of()),CODEC,null);
 private Arena1Zones(List<Zone> saved){zones=new ArrayList<>(saved);}
 public static Arena1Zones get(ServerLevel level){return level.getDataStorage().computeIfAbsent(TYPE);}
 public Zone at(BlockPos p){for(Zone z:zones)if(z.box.isInside(p))return z;return null;}
 public void add(ServerLevel level,BoundingBox box,BlockPos exit){
  zones.removeIf(z->z.box.equals(box));zones.add(new Zone(box,exit.immutable()));setDirty();
  net.beamex.shamaschizm.saints.audio.ArenaZones.get(level).add(box,exit,exit,true);
 }
}
