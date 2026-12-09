package net.beamex.shamaschizm.mimic.client;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.joml.Vector3f;
/** Baked from the supplied Blockbench model, including its rotated groups and tongue animation. */
final class MimicModel {
 record Quad(int part,float[][] vertices,Vector3f normal){}
 static final Quad[] QUADS;
 static final Matrix4f[][] FRAMES;
 static {
  try(var stream=MimicModel.class.getResourceAsStream("/assets/shamaschizm/mimic_model.json")){
   if(stream==null)throw new IOException("Missing mimic geometry");
   var data=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();var quads=new ArrayList<Quad>();
   for(var element:data.getAsJsonArray("quads")){
    var q=element.getAsJsonObject();float[][] vertices=new float[4][5];for(int i=0;i<4;i++)for(int j=0;j<5;j++)vertices[i][j]=q.getAsJsonArray("v").get(i).getAsJsonArray().get(j).getAsFloat();var n=q.getAsJsonArray("n");
    quads.add(new Quad(q.get("part").getAsInt(),vertices,new Vector3f(n.get(0).getAsFloat(),n.get(1).getAsFloat(),n.get(2).getAsFloat())));
   }
   QUADS=quads.toArray(Quad[]::new);var frames=data.getAsJsonArray("frames");FRAMES=new Matrix4f[frames.size()][];
   for(int f=0;f<FRAMES.length;f++){var row=frames.get(f).getAsJsonArray();FRAMES[f]=new Matrix4f[row.size()];for(int p=0;p<row.size();p++){float[] values=new float[16];for(int i=0;i<16;i++)values[i]=row.get(p).getAsJsonArray().get(i).getAsFloat();FRAMES[f][p]=new Matrix4f().set(values);}}
  }catch(Exception e){throw new ExceptionInInitializerError(e);}
 }
 static Matrix4f[] pose(float aperture,float yaw,float phase){
  float time=Math.clamp(aperture,0,1)*(FRAMES.length-1);int a=(int)time,b=Math.min(a+1,FRAMES.length-1);
  Matrix4f root=new Matrix4f().rotateY((float)Math.toRadians(180-yaw)).rotateX((float)Math.sin(phase*Math.PI*2)*.08F);
  var matrices=new Matrix4f[FRAMES[a].length];for(int i=0;i<matrices.length;i++)matrices[i]=new Matrix4f(root).mul(new Matrix4f(FRAMES[a][i]).lerp(FRAMES[b][i],time-a));return matrices;
 }
}
