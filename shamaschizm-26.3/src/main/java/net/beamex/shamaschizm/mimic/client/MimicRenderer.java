package net.beamex.shamaschizm.mimic.client;
import net.beamex.shamaschizm.Shamaschizm;
import net.beamex.shamaschizm.mimic.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.*;
@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class MimicRenderer extends EntityRenderer<ChestMimic,MimicRenderer.State> {
 public static final class State extends EntityRenderState {Matrix4f[] matrices;int overlay;}
 public MimicRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=.45F;}
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(MimicRegistration.TYPE,MimicRenderer::new);}
 @Override public State createRenderState(){return new State();}
 @Override protected AABB getBoundingBoxForCulling(ChestMimic entity,float partial){return entity.getBoundingBox().inflate(1.2);}
 @Override public void extractRenderState(ChestMimic entity,State state,float partial){super.extractRenderState(entity,state,partial);state.matrices=MimicModel.pose(entity.aperture(partial),net.minecraft.util.Mth.rotLerp(partial,entity.yRotO,entity.getYRot()),entity.phase(partial));state.overlay=OverlayTexture.pack(0,entity.hurtTime>0||entity.deathTime>0);}
 @Override public void submit(State s,PoseStack stack,SubmitNodeCollector collector,CameraRenderState camera){
  super.submit(s,stack,collector,camera);
  collector.submitCustomGeometry(stack,RenderTypes.entityCutout(Shamaschizm.id("textures/entity/mimic.png")),(pose,vertices)->{
   Matrix3f[] normals=new Matrix3f[s.matrices.length];for(int i=0;i<normals.length;i++)normals[i]=s.matrices[i].normal(new Matrix3f());
   for(var quad:MimicModel.QUADS){var normal=normals[quad.part()].transform(new Vector3f(quad.normal())).normalize();for(var v:quad.vertices()){var p=s.matrices[quad.part()].transformPosition(new Vector3f(v[0],v[1],v[2]));vertices.addVertex(pose,p.x,p.y,p.z).setColor(-1).setUv(v[3],v[4]).setOverlay(s.overlay).setLight(s.lightCoords).setNormal(pose,normal.x,normal.y,normal.z);}}
  });
 }
}
