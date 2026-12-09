package net.beamex.shamaschizm.stylite.client;
import java.io.*;
import java.util.zip.GZIPInputStream;
import net.beamex.shamaschizm.stylite.Stylite;
import net.minecraft.world.phys.Vec3;
/** Authored poses plus a movement-driven backward gait and casting gestures. */
public final class StyliteMesh {
    public static final StyliteMesh INSTANCE=new StyliteMesh();
    final float[][] vertices;
    final float[][][] clips=new float[4][][];
    final int anchors,stride;
    private StyliteMesh(){
        try(var raw=StyliteMesh.class.getResourceAsStream("/assets/shamaschizm/stylite/model.bin.gz")){
            if(raw==null)throw new IOException("Missing stylite model.bin.gz");
            var in=new DataInputStream(new GZIPInputStream(raw));
            if(in.readInt()!=0x53545931)throw new IOException("Invalid stylite mesh version");
            int count=in.readInt();anchors=in.readInt();stride=count*12+3+anchors*3;vertices=new float[count][];
            for(int i=0;i<count;i++)vertices[i]=read(in,in.readInt()*8);
            for(int a=0;a<4;a++){int frames=in.readInt();in.readFloat();clips[a]=new float[frames][];for(int f=0;f<frames;f++)clips[a][f]=read(in,stride);}
        }catch(IOException e){throw new IllegalStateException("Cannot load Stylite test model",e);}
    }
    private static float[] read(DataInputStream in,int n)throws IOException{float[] a=new float[n];for(int i=0;i<n;i++)a[i]=in.readFloat();return a;}
    private float[] sample(int clip,float time){
        var frames=clips[clip];float t=Math.clamp(time*60,0,frames.length-1);int i=(int)t,j=Math.min(i+1,frames.length-1);float u=t-i;float[] out=new float[stride];
        for(int k=0;k<stride;k++)out[k]=frames[i][k]+(frames[j][k]-frames[i][k])*u;return out;
    }
    float[] pose(Stylite e,float partial){
        float[] p=sample(e.animation(),e.animationTime(partial));float b=e.blend(partial);
        if(e.animation()!=0&&b<1){float[] old=sample(e.previousAnimation(),e.previousTime());for(int k=0;k<stride;k++)p[k]=old[k]+(p[k]-old[k])*b;}
        float walk=e.walkWeight(partial),cycle=e.walkCycle(partial);
        if(walk>.001F&&e.animation()==1){
            // Opposing hip swings and delayed knee flexion form a short, cautious backward step.
            leg(p,1,0,-4,cycle,walk);leg(p,32,33,4,cycle+(float)Math.PI,walk);
            float bob=(float)(.018*(1-Math.cos(cycle*2))*walk);
            for(int c=0;c<vertices.length;c++)p[c*12+7]+=bob;
            for(int a=0;a<=anchors;a++)p[vertices.length*12+a*3+1]+=bob;
        }
        float t=e.throwTime(partial);
        if(t>=0&&t<1.6F){float w=Math.min(Math.min(t/.18F,(1.6F-t)/.18F),1);w=w*w*(3-2*w);float[] attack=sample(3,t);
            // Move the throw from its authored shoulder frame into the current shoulder frame.
            // Only the throwing arm changes; torso, legs, head and shield retain their pose.
            var transform=matrix(p,11).mul(matrix(attack,11).invert());
            for(int cube:new int[]{13,14,15,19,20,21,22,23}){
                var m=new org.joml.Matrix4f(transform).mul(matrix(attack,cube));
                int off=cube*12;
                for(int row=0;row<3;row++)for(int col=0;col<4;col++){
                    int k=off+row*4+col;p[k]+=(m.get(col,row)-p[k])*w;
                }
            }}
        float aim=e.pointWeight(partial);
        if(aim>0){
            // Rotate the whole arm about its shoulder, preserving the elbow bend and finger pose.
            var shoulder=matrix(p,11).transformPosition(new org.joml.Vector3f(7,51,0));
            var hand=matrix(p,15).transformPosition(new org.joml.Vector3f(6.5F,27,-4.5F));
            Vec3 local=e.pointTarget().subtract(e.position()).yRot((float)Math.toRadians(e.getYRot()-180));
            var direction=new org.joml.Vector3f((float)local.x,(float)local.y,(float)local.z).sub(shoulder);
            if(direction.lengthSquared()>1e-6F){
                var q=new org.joml.Quaternionf().rotationTo(hand.sub(shoulder).normalize(),direction.normalize());
                q=new org.joml.Quaternionf().slerp(q,aim);
                var transform=new org.joml.Matrix4f().translation(shoulder).rotate(q).translate(-shoulder.x,-shoulder.y,-shoulder.z);
                for(int cube:new int[]{13,14,15,19,20,21,22,23}){
                    var m=new org.joml.Matrix4f(transform).mul(matrix(p,cube));
                    for(int row=0;row<3;row++)for(int col=0;col<4;col++)p[cube*12+row*4+col]=m.get(col,row);
                }
            }
        }
        if(e.beckoning()&&aim>0){
            // Two slow curls of the forearm draw the wind toward him without rotating the torso.
            float curl=(float)(.32+.25*Math.sin(e.tickCount*.24))*aim;
            var elbow=matrix(p,14).transformPosition(new org.joml.Vector3f(9,41,3));
            var m=new org.joml.Matrix4f().translation(elbow).rotateX(-curl).translate(-elbow.x,-elbow.y,-elbow.z);
            transform(p,m,new int[]{14,15,19,20,21,22,23});
        }
        return p;
    }
    private static void transform(float[] p,org.joml.Matrix4f transform,int[] cubes){
        for(int cube:cubes){var m=new org.joml.Matrix4f(transform).mul(matrix(p,cube));for(int row=0;row<3;row++)for(int col=0;col<4;col++)p[cube*12+row*4+col]=m.get(col,row);}
    }
    private static void leg(float[] p,int thigh,int shin,float x,float phase,float weight){
        var hip=matrix(p,thigh).transformPosition(new org.joml.Vector3f(x,32,-1));
        float swing=(float)Math.sin(phase)*.22F*weight;
        var rotation=new org.joml.Matrix4f().translation(hip).rotateX(swing).translate(-hip.x,-hip.y,-hip.z);
        transform(p,rotation,new int[]{thigh,shin});
        var knee=matrix(p,thigh).transformPosition(new org.joml.Vector3f(x,19,-1));
        float bend=(float)Math.max(0,Math.cos(phase))*.30F*weight;
        rotation.identity().translation(knee).rotateX(-bend).translate(-knee.x,-knee.y,-knee.z);
        transform(p,rotation,new int[]{shin});
    }
    private static org.joml.Matrix4f matrix(float[] p,int cube){
        var m=new org.joml.Matrix4f();int off=cube*12;
        for(int row=0;row<3;row++)for(int col=0;col<4;col++)m.set(col,row,p[off+row*4+col]);
        return m;
    }
    public Vec3 releasePosition(Stylite e){
        float[] p=pose(e,0);int off=15*12;double[] q={6.5,27,-4.5,1};double[] result=new double[3];
        for(int r=0;r<3;r++)for(int c=0;c<4;c++)result[r]+=p[off+r*4+c]*q[c];
        return rotate(new Vec3(result[0],result[1],result[2]),e.getYRot());
    }
    Vec3 point(float[] p,int index){int off=vertices.length*12+index*3;return new Vec3(p[off],p[off+1],p[off+2]);}
    static Vec3 rotate(Vec3 p,float yaw){return p.yRot((float)Math.toRadians(180-yaw));}
}
