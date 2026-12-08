package net.beamex.shamaschizm.stylite.client;

import java.util.*;
import net.beamex.shamaschizm.stylite.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Fixed-tick Verlet chains, pinned to animated markers; rendering never advances physics. */
@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class StyliteChains {
    static final int SEGMENTS=16;
    static final double STEP=.09375; // 75% of a vanilla chain's dimensions, two blocks long.
    private static final Map<Stylite,Rig> RIGS=new WeakHashMap<>();
    static final class Rig {
        final Vec3[][] p,old,previous;
        Rig(Vec3[] roots){p=new Vec3[roots.length][SEGMENTS+1];old=new Vec3[roots.length][SEGMENTS+1];previous=new Vec3[roots.length][SEGMENTS+1];reset(roots);}
        void reset(Vec3[] roots){for(int c=0;c<roots.length;c++)for(int i=0;i<=SEGMENTS;i++)p[c][i]=old[c][i]=previous[c][i]=roots[c].add(0,-STEP*i,0);}
    }
    private static Vec3[] roots(Stylite e,float[] pose){var mesh=StyliteMesh.INSTANCE;Vec3[] r=new Vec3[mesh.anchors];for(int c=0;c<r.length;c++)r[c]=e.position().add(StyliteMesh.rotate(mesh.point(pose,c+1),e.getYRot()));return r;}
    static Vec3[][] snapshot(Stylite e,float partial){
        Rig rig=RIGS.computeIfAbsent(e,k->new Rig(roots(e,StyliteMesh.INSTANCE.pose(e,0))));
        Vec3[][] result=new Vec3[rig.p.length][SEGMENTS+1];
        Vec3 origin=new Vec3(e.xo+(e.getX()-e.xo)*partial,e.yo+(e.getY()-e.yo)*partial,e.zo+(e.getZ()-e.zo)*partial);
        for(int c=0;c<result.length;c++)for(int i=0;i<=SEGMENTS;i++)result[c][i]=rig.previous[c][i].lerp(rig.p[c][i],partial).subtract(origin);
        // Exact rendered marker attachment, including sub-tick animation interpolation.
        float[] pose=StyliteMesh.INSTANCE.pose(e,partial);
        for(int c=0;c<result.length;c++)result[c][0]=StyliteMesh.rotate(StyliteMesh.INSTANCE.point(pose,c+1),e.getYRot());
        return result;
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Stylite e)||!e.level().isClientSide()||!e.isAlive())return;
        float[] pose=StyliteMesh.INSTANCE.pose(e,0);Vec3[] roots=roots(e,pose);
        Rig rig=RIGS.computeIfAbsent(e,k->new Rig(roots));
        if(rig.p.length>0&&rig.p[0][0].distanceToSqr(roots[0])>16)rig.reset(roots);
        for(int c=0;c<roots.length;c++){
            System.arraycopy(rig.p[c],0,rig.previous[c],0,SEGMENTS+1);
            for(int i=1;i<=SEGMENTS;i++){
                Vec3 p=rig.p[c][i],v=p.subtract(rig.old[c][i]).scale(.94);
                if(v.lengthSqr()>.16)v=v.normalize().scale(.4);
                rig.old[c][i]=p;rig.p[c][i]=p.add(v).add(0,-.024,0);
            }
            for(int pass=0;pass<12;pass++){
                rig.p[c][0]=roots[c];
                for(int i=1;i<=SEGMENTS;i++){
                    Vec3 d=rig.p[c][i].subtract(rig.p[c][i-1]);double length=d.length();
                    if(length<1e-8)d=new Vec3(0,-STEP,0);else d=d.scale((length-STEP)/length);
                    if(i==1)rig.p[c][i]=rig.p[c][i].subtract(d);
                    else {rig.p[c][i-1]=rig.p[c][i-1].add(d.scale(.5));rig.p[c][i]=rig.p[c][i].subtract(d.scale(.5));}
                    rig.p[c][i]=collide(e,rig.p[c][i]);
                }
            }
            rig.p[c][0]=roots[c];
            // Final root-to-tip projection prevents accumulated stretch in long chains.
            for(int i=1;i<=SEGMENTS;i++){
                Vec3 d=rig.p[c][i].subtract(rig.p[c][i-1]);double length=d.length();
                if(length>STEP)rig.p[c][i]=rig.p[c][i-1].add(d.scale(STEP/length));
                rig.p[c][i]=collide(e,rig.p[c][i]);
            }
        }
        if(e.animation()==0&&!e.throwing()&&e.tickCount%2==0){
            Vec3 mouth=e.position().add(StyliteMesh.rotate(StyliteMesh.INSTANCE.point(pose,0),e.getYRot()));
            e.level().addParticle(StyliteRegistration.BLOOD,mouth.x,mouth.y,mouth.z,0,-.025,0);
        }
    }
    private static Vec3 collide(Stylite e,Vec3 p){
        BlockPos at=BlockPos.containing(p);if(!e.level().hasChunkAt(at))return p;
        for(AABB box:e.level().getBlockState(at).getCollisionShape(e.level(),at).toAabbs()){
            AABB b=box.move(at).inflate(.018);if(!b.contains(p))continue;
            double[] d={p.x-b.minX,b.maxX-p.x,p.y-b.minY,b.maxY-p.y,p.z-b.minZ,b.maxZ-p.z};int k=0;for(int j=1;j<6;j++)if(d[j]<d[k])k=j;
            p=switch(k){case 0->new Vec3(b.minX,p.y,p.z);case 1->new Vec3(b.maxX,p.y,p.z);case 2->new Vec3(p.x,b.minY,p.z);case 3->new Vec3(p.x,b.maxY,p.z);case 4->new Vec3(p.x,p.y,b.minZ);default->new Vec3(p.x,p.y,b.maxZ);};
        }return p;
    }
}
