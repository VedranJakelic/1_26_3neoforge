package net.beamex.shamaschizm.rat.client;
import com.mojang.blaze3d.vertex.*;
import net.beamex.shamaschizm.rat.*;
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
public final class RatRenderer extends EntityRenderer<Rat,RatRenderer.State> {
    private static final Identifier SKIN=RatRegistration.id("textures/entity/rat.png");
    public static final class State extends EntityRenderState {float[] pose;float yaw;boolean hidden;}
    public RatRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=.22F;}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(RatRegistration.TYPE,RatRenderer::new);}
    @Override public State createRenderState(){return new State();}
    @Override protected AABB getBoundingBoxForCulling(Rat e,float partial){return e.getBoundingBox().inflate(2);}
    @Override public void extractRenderState(Rat e,State s,float partial){super.extractRenderState(e,s,partial);s.pose=RatMesh.INSTANCE.pose(e,partial);s.yaw=net.minecraft.util.Mth.rotLerp(partial,e.yBodyRotO,e.yBodyRot);s.hidden=e.isInvisible();}
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera){
        super.submit(s,pose,collector,camera);if(s.hidden)return;
        // Custom-geometry submits are supported by the mod's immersive portal collectors.
        collector.submitCustomGeometry(pose,RenderTypes.entityCutout(SKIN),(matrix,v)->{
            var mesh=RatMesh.INSTANCE;
            for(int c=0;c<mesh.vertices.length;c++){
                float[] a=mesh.vertices[c],m=s.pose;int o=c*12;
                for(int i=0;i<a.length;i+=8){
                    double x=a[i],y=a[i+1],z=a[i+2];
                    Vec3 p=RatMesh.rotate(new Vec3(m[o]*x+m[o+1]*y+m[o+2]*z+m[o+3],m[o+4]*x+m[o+5]*y+m[o+6]*z+m[o+7],m[o+8]*x+m[o+9]*y+m[o+10]*z+m[o+11]),s.yaw);
                    x=a[i+5];y=a[i+6];z=a[i+7];Vec3 n=RatMesh.rotate(new Vec3(m[o]*x+m[o+1]*y+m[o+2]*z,m[o+4]*x+m[o+5]*y+m[o+6]*z,m[o+8]*x+m[o+9]*y+m[o+10]*z).normalize(),s.yaw);
                    vertex(v,matrix,p,a[i+3],a[i+4],n,s.lightCoords);
                }
            }
        });
    }
    private static void vertex(VertexConsumer v,PoseStack.Pose matrix,Vec3 p,float u,float w,Vec3 n,int light){v.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setColor(-1).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix,(float)n.x,(float)n.y,(float)n.z);}
}
