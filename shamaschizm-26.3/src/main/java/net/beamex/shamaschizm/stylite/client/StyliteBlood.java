package net.beamex.shamaschizm.stylite.client;
import net.beamex.shamaschizm.stylite.StyliteRegistration;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class StyliteBlood {
    @SubscribeEvent public static void providers(RegisterParticleProvidersEvent e){e.registerSpriteSet(StyliteRegistration.BLOOD,sprites->(options,level,x,y,z,dx,dy,dz,random)->new Drop(level,x,y,z,sprites));}
    private static final class Drop extends SimpleAnimatedParticle {
        Drop(ClientLevel level,double x,double y,double z,SpriteSet sprites){
            super(level,x,y,z,sprites,.65F);setColor(0xD9232E);quadSize=.045F;lifetime=40+random.nextInt(10);
            xd=(random.nextDouble()-.5)*.006;yd=-.025;zd=(random.nextDouble()-.5)*.006;hasPhysics=true;setSpriteFromAge(sprites);
        }
        @Override public void tick(){super.tick();if(onGround)remove();}
    }
}
