package net.beamex.shamaschizm.bones.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.beamex.shamaschizm.bones.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class BonePileRenderer extends EntityRenderer<BonePileEntity,BonePileRenderer.State>{
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("shamaschizm","textures/block/bone_pile.png");
    private static final int[][] UV={{0,0},{16,0},{0,32},{16,32},{32,32},{48,0}};
    public static final class State extends EntityRenderState {int mask;float yaw;}
    public BonePileRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(BonePiles.TYPE,BonePileRenderer::new);}
    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(BonePileEntity e,State s,float partial){super.extractRenderState(e,s,partial);s.mask=e.mask();s.yaw=e.getYRot();}
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera){
        super.submit(s,pose,collector,camera);pose.pushPose();pose.mulPose(new org.joml.Matrix4f().rotationY((float)Math.toRadians(-s.yaw)));
        int mask=s.mask,light=s.lightCoords;
        collector.submitCustomGeometry(pose,RenderTypes.entityCutout(TEXTURE),(matrix,v)->{
            for(int layer=0;layer<6;layer++)if((mask&(1<<layer))!=0){
                float y=(layer+1)*.00625F,u=UV[layer][0]/64F,w=u+.25F,t=UV[layer][1]/64F,b=t+.25F;
                float[][] points={{-.5F,y,-.5F,u,t},{-.5F,y,.5F,u,b},{.5F,y,.5F,w,b},{.5F,y,-.5F,w,t}};
                for(int side=0;side<2;side++)for(int i=0;i<4;i++){
                    var p=points[side==0?i:3-i];
                    v.addVertex(matrix,p[0],p[1],p[2]).setColor(-1).setUv(p[3],p[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix,0,side==0?1:-1,0);
                }
            }
        });pose.popPose();
    }
}
