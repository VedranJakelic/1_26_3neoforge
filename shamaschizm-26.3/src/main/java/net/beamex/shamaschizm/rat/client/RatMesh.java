package net.beamex.shamaschizm.rat.client;
import java.io.*;
import java.util.zip.GZIPInputStream;
import net.beamex.shamaschizm.rat.Rat;
import net.minecraft.world.phys.Vec3;
public final class RatMesh {
 public static final RatMesh INSTANCE=new RatMesh();
 public final float[][] vertices;
 final float[][][] clips=new float[3][][];
 final float[] lengths=new float[3];
 final int stride;
 private RatMesh(){
  try(var raw=RatMesh.class.getResourceAsStream("/assets/shamaschizm/rat/model.bin.gz")){
   if(raw==null)throw new IOException("Missing rat mesh");
   var in=new DataInputStream(new GZIPInputStream(raw));
   if(in.readInt()!=0x52415431)throw new IOException("Invalid rat mesh");
   int count=in.readInt();stride=count*12;vertices=new float[count][];
   for(int i=0;i<count;i++)vertices[i]=read(in,in.readInt()*8);
   for(int a=0;a<3;a++){int frames=in.readInt();lengths[a]=in.readFloat();clips[a]=new float[frames][];for(int f=0;f<frames;f++)clips[a][f]=read(in,stride);}
  }catch(IOException e){throw new IllegalStateException("Cannot load rat model",e);}
 }
 private static float[] read(DataInputStream in,int n)throws IOException{float[] a=new float[n];for(int i=0;i<n;i++)a[i]=in.readFloat();return a;}
 public float[] sample(int clip,float time){
  var frames=clips[clip];
  if(!Float.isFinite(time))time=0;
  float phase=time%lengths[clip];if(phase<0)phase+=lengths[clip];
  float t=Math.clamp(phase/lengths[clip]*(frames.length-1),0,frames.length-1);
  int i=(int)t,j=Math.min(i+1,frames.length-1);float u=t-i;float[] out=new float[stride];
  for(int k=0;k<stride;k++)out[k]=frames[i][k]+(frames[j][k]-frames[i][k])*u;return out;
 }
 float[] pose(Rat e,float partial){
  // Walk distance advances the running cycle and naturally stops it when stationary.
  float moving=Math.clamp(e.walkAnimation.speed(partial)*3,0,1);
  float[] idle=clips[0][0];
  float[] active=sample(2,e.walkAnimation.position(partial)*.16F);
  if(!e.onGround()&&!e.isInWater()){active=sample(1,Math.min(.899F,e.airborneTime(partial)*1.6F));moving=1;}
  float[] out=new float[stride];for(int k=0;k<stride;k++)out[k]=idle[k]+(active[k]-idle[k])*moving;return out;
 }
 static Vec3 rotate(Vec3 p,float yaw){return p.yRot((float)Math.toRadians(180-yaw));}
}
