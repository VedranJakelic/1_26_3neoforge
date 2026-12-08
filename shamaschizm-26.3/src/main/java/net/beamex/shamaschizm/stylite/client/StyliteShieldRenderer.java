package net.beamex.shamaschizm.stylite.client;
import com.mojang.blaze3d.vertex.*;
import net.beamex.shamaschizm.stylite.StyliteShield;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
final class StyliteShieldRenderer {
 private static final Identifier WHITE=Identifier.fromNamespaceAndPath("shamaschizm","textures/entity/stylite_shield.png");
 static void submit(StyliteRenderer.State s,PoseStack pose,SubmitNodeCollector out,CameraRenderState camera){
  Vec3 eye=camera.pos.subtract(s.x,s.y,s.z);
  out.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(WHITE),(matrix,v)->{
   int rows=32,columns=64;
   for(int row=0;row<rows;row++)for(int col=0;col<columns;col++){
    vertex(matrix,v,row,col,rows,columns,s,eye);
    vertex(matrix,v,row+1,col,rows,columns,s,eye);
    vertex(matrix,v,row+1,col+1,rows,columns,s,eye);
    vertex(matrix,v,row,col+1,rows,columns,s,eye);
   }
  });
 }
 private static void vertex(PoseStack.Pose matrix,VertexConsumer v,int row,int col,int rows,int columns,StyliteRenderer.State s,Vec3 eye){
  double lat=Math.PI*row/rows,lon=2*Math.PI*col/columns;
  Vec3 n=new Vec3(Math.sin(lat)*Math.cos(lon),Math.cos(lat),Math.sin(lat)*Math.sin(lon));
  // Continuous, world-space waves, not screen-facing circles or hard latitude lines.
  double flow=Math.sin(n.x*5+n.y*4+s.age*.8)*Math.cos(n.z*5-n.y*3-s.age*.55);
  double r=StyliteShield.RADIUS+.025*flow;
  Vec3 p=n.scale(r).add(0,StyliteShield.HEIGHT,0);
  double facing=Math.abs(n.dot(eye.subtract(p).normalize()));
  double rim=Math.pow(1-facing,4);
  int alpha=(int)(255*s.shield*(.004+(.055+.018*flow)*rim));
  v.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setColor(185,221,246,alpha).setUv(.5F,.5F)
   .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(matrix,(float)n.x,(float)n.y,(float)n.z);
 }
}
