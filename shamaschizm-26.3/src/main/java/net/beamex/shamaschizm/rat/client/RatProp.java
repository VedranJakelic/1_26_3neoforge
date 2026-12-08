package net.beamex.shamaschizm.rat.client;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
public final class RatProp {
 public static void submit(PoseStack pose,SubmitNodeCollector collector,Vec3 center,float yaw,int light,float time){
  float[] m=RatMesh.INSTANCE.sample(2,time);
  collector.submitCustomGeometry(pose,RenderTypes.entityCutout(Identifier.fromNamespaceAndPath("shamaschizm","textures/entity/rat.png")),(matrix,v)->{
   var mesh=RatMesh.INSTANCE;
   for(int c=0;c<mesh.vertices.length;c++){float[] a=mesh.vertices[c];int o=c*12;
    for(int i=0;i<a.length;i+=8){double x=a[i],y=a[i+1],z=a[i+2];
     Vec3 pt=new Vec3(m[o]*x+m[o+1]*y+m[o+2]*z+m[o+3],m[o+4]*x+m[o+5]*y+m[o+6]*z+m[o+7]-.14,m[o+8]*x+m[o+9]*y+m[o+10]*z+m[o+11]).yRot(yaw).add(center);
     x=a[i+5];y=a[i+6];z=a[i+7];Vec3 n=new Vec3(m[o]*x+m[o+1]*y+m[o+2]*z,m[o+4]*x+m[o+5]*y+m[o+6]*z,m[o+8]*x+m[o+9]*y+m[o+10]*z).normalize().yRot(yaw);
     v.addVertex(matrix,(float)pt.x,(float)pt.y,(float)pt.z).setColor(-1).setUv(a[i+3],a[i+4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix,(float)n.x,(float)n.y,(float)n.z);
    }
   }
  });
 }
}
