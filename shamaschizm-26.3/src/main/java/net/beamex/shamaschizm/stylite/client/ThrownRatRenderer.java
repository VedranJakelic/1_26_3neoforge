package net.beamex.shamaschizm.stylite.client;
import net.beamex.shamaschizm.stylite.ThrownRat;
import net.beamex.shamaschizm.rat.client.RatProp;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
public final class ThrownRatRenderer extends EntityRenderer<ThrownRat,ThrownRatRenderer.State>{
 public static final class State extends EntityRenderState{float yaw,pitch,age;}
 public ThrownRatRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=.12F;}
 @Override public State createRenderState(){return new State();}
 @Override public void extractRenderState(ThrownRat e,State s,float partial){super.extractRenderState(e,s,partial);s.yaw=e.getYRot();s.pitch=e.getXRot();s.age=(e.tickCount+partial)/20F;}
 @Override public void submit(State s,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera){
  super.submit(s,pose,collector,camera);pose.pushPose();pose.rotate(Axis.YP.rotationDegrees(180-s.yaw));pose.rotate(Axis.XP.rotationDegrees(s.pitch));
  RatProp.submit(pose,collector,Vec3.ZERO,0,s.lightCoords,s.age);pose.popPose();
 }
}
