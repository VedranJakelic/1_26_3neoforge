package net.beamex.shamaschizm.providence;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid="shamaschizm")
public record Omen(long base,int age) implements CustomPacketPayload {
    static final Type<Omen> TYPE=new Type<>(Birthright.id("eclipse_omen"));
    public Type<Omen> type(){return TYPE;}
    static final StreamCodec<RegistryFriendlyByteBuf,Omen> CODEC=new StreamCodec<>() {
        public Omen decode(RegistryFriendlyByteBuf b){return new Omen(b.readLong(),b.readInt());}
        public void encode(RegistryFriendlyByteBuf b,Omen m){b.writeLong(m.base);b.writeInt(m.age);}
    };
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(TYPE,CODEC);
    }
}
