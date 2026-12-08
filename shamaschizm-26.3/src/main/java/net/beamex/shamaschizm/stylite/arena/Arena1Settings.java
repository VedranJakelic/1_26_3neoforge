package net.beamex.shamaschizm.stylite.arena;
import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.*;
public final class Arena1Settings extends SavedData {
 private boolean enabled;
 private static final Codec<Arena1Settings> CODEC=Codec.BOOL.xmap(Arena1Settings::new,s->s.enabled);
 private static final SavedDataType<Arena1Settings> TYPE=new SavedDataType<>(Identifier.fromNamespaceAndPath("shamaschizm","experimental_arena1"),()->new Arena1Settings(false),CODEC,null);
 private Arena1Settings(boolean value){enabled=value;}
 public static Arena1Settings get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);}
 public boolean enabled(){return enabled;}
 public void set(boolean value){enabled=value;setDirty();}
}
