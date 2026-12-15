package net.beamex.shamaschizm.providence;

import com.mojang.serialization.Codec;
import net.beamex.shamaschizm.eclipse.EclipseOrbit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.*;
import net.neoforged.neoforge.network.PacketDistributor;

// Separate from the altar because the thunderstorm outlasts the offering.
final class BloodStorm extends SavedData {
    private static final SavedDataType<BloodStorm> TYPE=new SavedDataType<>(Birthright.id("blood_storm"),
        ()->new BloodStorm(0),Codec.LONG.fieldOf("end").codec().xmap(BloodStorm::new,s->s.end),null);
    private long end;
    private BloodStorm(long end){this.end=end;}
    static BloodStorm get(ServerLevel l){return l.getDataStorage().computeIfAbsent(TYPE);}
    void sync(net.minecraft.server.level.ServerPlayer p){
        if(end!=0) PacketDistributor.sendToPlayer(p,new Omen(end,-2));
    }
    void begin(ServerLevel l,long until){
        if(end==until)return;
        end=until;
        setDirty();
        update(l,true);
    }
    void update(ServerLevel l,boolean immediate){
        if(end==0)return;
        long remaining=end-l.getOverworldClockTime();
        var w=l.getWeatherData();
        if(remaining<=0 || remaining>2*EclipseOrbit.HALF_WINDOW){
            end=0;
            setDirty();
            w.setRainTime(0);
            w.setThunderTime(0);
            w.setRaining(false);
            w.setThundering(false);
            return;
        }
        if(!immediate && l.getGameTime()%10!=0)return;
        w.setClearWeatherTime(0);
        w.setRainTime((int)remaining);
        w.setThunderTime((int)remaining);
        w.setRaining(true);
        w.setThundering(true);
        for(var player:l.players()) PacketDistributor.sendToPlayer(player,new Omen(end,-2));
    }
}
