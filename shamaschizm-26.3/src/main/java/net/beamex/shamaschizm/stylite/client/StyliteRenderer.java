package net.beamex.shamaschizm.stylite.client;
import com.mojang.blaze3d.vertex.*;
import net.beamex.shamaschizm.stylite.*;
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
public final class StyliteRenderer extends EntityRenderer<Stylite,StyliteRenderer.State> {
    private static final Identifier SKIN=StyliteRegistration.id("textures/entity/stylite.png");
    private static final Identifier CHAIN=Identifier.fromNamespaceAndPath("minecraft","textures/block/iron_chain.png");
    public static final class State extends EntityRenderState {float[] pose;Vec3[][] chains;float yaw;boolean hidden;Vec3 heldRat;float age;float shield;}
    public StyliteRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=.65F;}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(StyliteRegistration.TYPE,StyliteRenderer::new);e.registerEntityRenderer(StyliteRegistration.THROWN_RAT,ThrownRatRenderer::new);}
    @Override public State createRenderState(){return new State();}
    @Override protected AABB getBoundingBoxForCulling(Stylite e,float partial){return e.getBoundingBox().inflate(2);}
    @Override public void extractRenderState(Stylite e,State s,float partial){super.extractRenderState(e,s,partial);s.pose=StyliteMesh.INSTANCE.pose(e,partial);s.chains=StyliteChains.snapshot(e,partial);s.yaw=e.getYRot();s.hidden=e.isInvisible();s.age=(e.tickCount+partial)/20F;s.shield=e.shieldStrength(partial);
        float t=e.throwTime(partial);s.heldRat=null;
        if(t>=.45F&&t<1.15F)s.heldRat=grip(s.pose,15,6.5,27,-4.5);
        else if(!e.throwing()&&e.animation()==0)s.heldRat=grip(s.pose,15,6.5,27,-4.5).lerp(grip(s.pose,31,-7.85,26,-4.7),.5);
        if(s.heldRat!=null)s.heldRat=StyliteMesh.rotate(s.heldRat,s.yaw);}
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera){
        super.submit(s,pose,collector,camera);if(s.hidden)return;
        if(s.shield>0)StyliteShieldRenderer.submit(s,pose,collector,camera);
        // Custom-geometry submits are supported by the mod's immersive portal collectors.
        collector.submitCustomGeometry(pose,RenderTypes.entityCutout(SKIN),(matrix,v)->{
            var mesh=StyliteMesh.INSTANCE;
            for(int c=0;c<mesh.vertices.length;c++){
                float[] a=mesh.vertices[c],m=s.pose;int o=c*12;
                for(int i=0;i<a.length;i+=8){
                    double x=a[i],y=a[i+1],z=a[i+2];
                    Vec3 p=StyliteMesh.rotate(new Vec3(m[o]*x+m[o+1]*y+m[o+2]*z+m[o+3],m[o+4]*x+m[o+5]*y+m[o+6]*z+m[o+7],m[o+8]*x+m[o+9]*y+m[o+10]*z+m[o+11]),s.yaw);
                    x=a[i+5];y=a[i+6];z=a[i+7];Vec3 n=StyliteMesh.rotate(new Vec3(m[o]*x+m[o+1]*y+m[o+2]*z,m[o+4]*x+m[o+5]*y+m[o+6]*z,m[o+8]*x+m[o+9]*y+m[o+10]*z).normalize(),s.yaw);
                    vertex(v,matrix,p,a[i+3],a[i+4],n,s.lightCoords);
                }
            }
        });
        if(s.heldRat!=null)net.beamex.shamaschizm.rat.client.RatProp.submit(pose,collector,s.heldRat,(float)Math.toRadians(270-s.yaw),s.lightCoords,s.age);
        collector.submitCustomGeometry(pose,RenderTypes.entityCutout(CHAIN),(matrix,v)->{
            for(Vec3[] chain:s.chains)for(int i=0;i<chain.length-1;i++){
                Vec3 a=chain[i],b=chain[i+1],down=b.subtract(a).normalize();if(down.lengthSqr()<1e-8)continue;
                Vec3 right=down.cross(new Vec3(0,0,1));if(right.lengthSqr()<1e-6)right=down.cross(new Vec3(1,0,0));right=right.normalize();Vec3 other=down.cross(right).normalize();
                // Vanilla crossed planes and original UV strips, at 75% width and repeat length.
                for(int plane=0;plane<2;plane++){
                    Vec3 across=(plane==0?right.add(other):right.subtract(other)).normalize().scale(.0703125);
                    Vec3 n=across.cross(down).normalize();float u=plane*3/16F,u2=u+3/16F,vt=(i%8)/8F,vb=(i%8+1)/8F;
                    vertex(v,matrix,a.subtract(across),u,vt,n,s.lightCoords);vertex(v,matrix,b.subtract(across),u,vb,n,s.lightCoords);
                    vertex(v,matrix,b.add(across),u2,vb,n,s.lightCoords);vertex(v,matrix,a.add(across),u2,vt,n,s.lightCoords);
                }
            }
        });
    }
    private static Vec3 grip(float[] m,int cube,double x,double y,double z){int o=cube*12;return new Vec3(m[o]*x+m[o+1]*y+m[o+2]*z+m[o+3],m[o+4]*x+m[o+5]*y+m[o+6]*z+m[o+7],m[o+8]*x+m[o+9]*y+m[o+10]*z+m[o+11]);}
    private static void vertex(VertexConsumer v,PoseStack.Pose matrix,Vec3 p,float u,float w,Vec3 n,int light){v.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setColor(-1).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix,(float)n.x,(float)n.y,(float)n.z);}
}
