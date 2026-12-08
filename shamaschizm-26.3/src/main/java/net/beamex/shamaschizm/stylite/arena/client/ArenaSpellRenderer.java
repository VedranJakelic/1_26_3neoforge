package net.beamex.shamaschizm.stylite.arena.client;
import com.mojang.blaze3d.vertex.*;
import net.beamex.shamaschizm.stylite.arena.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
public final class ArenaSpellRenderer extends EntityRenderer<ArenaSpell,ArenaSpellRenderer.State> {
 private static final Identifier SPELL=Identifier.fromNamespaceAndPath("shamaschizm","textures/entity/spell1.png");
 public static class State extends EntityRenderState {float age;boolean tornado;}
 public ArenaSpellRenderer(EntityRendererProvider.Context c){super(c);}
 public State createRenderState(){return new State();}
 protected AABB getBoundingBoxForCulling(ArenaSpell e,float p){return e.getBoundingBox().inflate(4);}
 public void extractRenderState(ArenaSpell e,State s,float partial){super.extractRenderState(e,s,partial);s.age=e.age(partial);s.tornado=e.tornado();}
 public void submit(State s,PoseStack pose,SubmitNodeCollector out,CameraRenderState camera){
  super.submit(s,pose,out,camera);if(s.tornado)return;
  float radius=ArenaSpellMath.radius(s.age);if(radius<.01)return;
  out.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(SPELL),(matrix,v)->{
   double a=s.age*.035,c=Math.cos(a),q=Math.sin(a);
   float[][] points={{-1,-1,0,0},{-1,1,0,1},{1,1,1,1},{1,-1,1,0}};
   // Both faces, so the floor sigil remains visible from the pillar and the arena floor.
   for(int side=0;side<2;side++)for(int k=0;k<4;k++){
    float[] p=points[side==0?k:3-k];float x=p[0]*radius,z=p[1]*radius;
    v.addVertex(matrix,(float)(x*c-z*q),0,(float)(x*q+z*c)).setColor(255,255,255,220).setUv((48+p[2]*48)/256F,p[3]*48/256F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(matrix,0,side==0?1:-1,0);
   }
  });
 }
}
