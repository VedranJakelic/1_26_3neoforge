package net.beamex.shamaschizm.stylite.arena.client;
import com.mojang.blaze3d.vertex.*;
import net.beamex.shamaschizm.stylite.arena.*;
import net.beamex.shamaschizm.rat.client.RatRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class BindingRenderer extends EntityRenderer<BindingRing,BindingRenderer.State> {
 private static final Identifier CHAIN=Identifier.fromNamespaceAndPath("minecraft","textures/block/iron_chain.png");
 public static class State extends EntityRenderState {float age;}
 public BindingRenderer(EntityRendererProvider.Context c){super(c);}
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(ArenaRegistration.SPELL,ArenaSpellRenderer::new);e.registerEntityRenderer(ArenaRegistration.RING,BindingRenderer::new);e.registerEntityRenderer(ArenaRegistration.RAT,RatRenderer::new);}
 public State createRenderState(){return new State();}
 protected AABB getBoundingBoxForCulling(BindingRing ring,float partial){return ring.getBoundingBox().inflate(4);}
 public void extractRenderState(BindingRing ring,State s,float partial){super.extractRenderState(ring,s,partial);s.age=ring.age(partial);}
 public void submit(State s,PoseStack pose,SubmitNodeCollector out,CameraRenderState camera){
  super.submit(s,pose,out,camera);double radius=ArenaMath.radius(s.age);if(radius<.06)return;
  out.submitCustomGeometry(pose,RenderTypes.entityCutout(CHAIN),(matrix,v)->{
   int segments=64;double rotation=.005*s.age+.0012*s.age*s.age;
   for(int i=0;i<segments;i++){
    double a=2*Math.PI*i/segments+rotation,b=2*Math.PI*(i+1)/segments+rotation;
    Vec3 p=new Vec3(Math.cos(a)*radius,0,Math.sin(a)*radius),q=new Vec3(Math.cos(b)*radius,0,Math.sin(b)*radius);
    Vec3 radial=new Vec3(Math.cos((a+b)*.5),0,Math.sin((a+b)*.5)),up=new Vec3(0,1,0);
    for(int plane=0;plane<2;plane++){
     Vec3 cross=radial.add(up.scale(plane==0?1:-1)).normalize().scale(.09),n=cross.cross(q.subtract(p)).normalize();
     float u=plane*3/16F,u2=u+3/16F,vt=(i%8)/8F,vb=(i%8+1)/8F;
     vertex(v,matrix,p.subtract(cross),u,vt,n,s.lightCoords);vertex(v,matrix,q.subtract(cross),u,vb,n,s.lightCoords);
     vertex(v,matrix,q.add(cross),u2,vb,n,s.lightCoords);vertex(v,matrix,p.add(cross),u2,vt,n,s.lightCoords);
    }
   }
  });
 }
 private static void vertex(VertexConsumer v,PoseStack.Pose matrix,Vec3 p,float u,float w,Vec3 n,int light){v.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setColor(-1).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix,(float)n.x,(float)n.y,(float)n.z);}
}
