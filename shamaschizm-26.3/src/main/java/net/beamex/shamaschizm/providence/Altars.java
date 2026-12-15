package net.beamex.shamaschizm.providence;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.*;

final class Altars extends SavedData {
    record Entry(BlockPos base, UUID owner, long started, long end) {
        static final Codec<Entry> CODEC=RecordCodecBuilder.create(i->i.group(
            BlockPos.CODEC.fieldOf("base").forGetter(Entry::base),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(Entry::owner),
            Codec.LONG.fieldOf("started").forGetter(Entry::started),
            Codec.LONG.fieldOf("end").forGetter(Entry::end)).apply(i,Entry::new));
    }
    private static final SavedDataType<Altars> TYPE=new SavedDataType<>(Birthright.id("eclipse_altars"),
        ()->new Altars(List.of()),Entry.CODEC.listOf().xmap(Altars::new,a->a.entries),null);
    final List<Entry> entries;
    private Altars(List<Entry> saved){entries=new ArrayList<>(saved);}
    static Altars get(ServerLevel level){return level.getDataStorage().computeIfAbsent(TYPE);}
    void add(Entry entry){entries.add(entry);setDirty();}
    void remove(BlockPos pos){if(entries.removeIf(e->e.base().equals(pos)))setDirty();}
}
