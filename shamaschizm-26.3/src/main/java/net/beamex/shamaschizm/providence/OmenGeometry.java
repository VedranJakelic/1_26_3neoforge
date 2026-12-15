package net.beamex.shamaschizm.providence;

import java.util.*;
import com.mojang.blaze3d.vertex.*;
import net.beamex.shamaschizm.saints.vindication.client.VindicationSphereMesh;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class OmenGeometry {
    private static final Identifier WHITE=Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    private record Drop(float x,float y,float z,float radius,float height) {}
    private record Frame(List<Drop> ink,List<Vec3> rain) {}
    private static final Map<LevelRenderState,Frame> frames=Collections.synchronizedMap(new WeakHashMap<>());

    @SubscribeEvent public static void extract(ExtractLevelRenderStateEvent event) {
        var state=event.getRenderState();
        frames.remove(state);
        boolean rain=ProvidenceClient.bloodStorm(event.getLevel());
        if(rain) {
            state.weatherRenderState.rainColumns.clear();
            state.weatherRenderState.snowColumns.clear();
        }
        if(!rain && ProvidenceClient.scenes.isEmpty())return;
        var camera=state.cameraRenderState.pos;
        double now=event.getLevel().getGameTime()+(double)state.worldPartialTicks;
        var ink=new ArrayList<Drop>();

        for(var scene:ProvidenceClient.scenes.values()) {
            float age=scene.ageAt(now);
            Vec3 b=scene.bottom().subtract(camera);

            if(b.lengthSqr()>64*64)continue;
            float x=(float)b.x,y=(float)b.y,z=(float)b.z;
            float t=Math.clamp((age-18)/82F,0,1);
            float size=.53F*(float)Math.sqrt(t);
            if(size>0)ink.add(new Drop(x,y+1.85F,z,size,size));
            if(age<125)for(int i=0;i<14;i++) {
                double elapsed=age-i*1.75;
                if(elapsed<0 || elapsed-(elapsed%26)+i*1.75>=100)continue;
                double u=(elapsed%26)/26;
                double a=i*2.39996+u*.48;
                double r=(.79+.1*Math.sin(i))*(1-Math.pow(u,4));
                float radius=(float)(.055+.06*(.5+.5*Math.cos(i*13)));
                ink.add(new Drop(x+(float)(r*Math.cos(a)),y+(float)(-.16+2.01*u),
                    z+(float)(r*Math.sin(a)),radius,radius*(float)(1+.9*Math.sin(u*Math.PI))));
            }
        }
        var streaks=new ArrayList<Vec3>();
        if(rain) {
            // World-anchored columns. Test the sky at the streak, so roofs shelter interiors.
            float density=event.getLevel().getRainLevel(state.worldPartialTicks)*134;
            int ix=(int)Math.floor(camera.x), iz=(int)Math.floor(camera.z);
            for(int x=ix-15;x<=ix+15;x++)for(int z=iz-15;z<=iz+15;z++){
                long seed=(x*341873128712L)^(z*132897987541L);
                seed^=seed>>>19;
                if((seed&255)>=density)continue;
                double speed=.55+((seed>>>5)&31)*.009;
                double y=(seed>>>11&255)*.08-now*speed;
                y-=18*Math.floor((y-camera.y+5)/18);
                double px=x+((seed>>>20)&255)/256., pz=z+((seed>>>30)&255)/256.;
                var at=BlockPos.containing(px,y,pz);
                if(event.getLevel().hasChunkAt(at) && at.getY()>=event.getLevel().getHeight(
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,at.getX(),at.getZ()))
                    streaks.add(new Vec3(px-camera.x,y-camera.y,pz-camera.z));
            }
        }
        if(!ink.isEmpty() || !streaks.isEmpty())frames.put(state,new Frame(ink,streaks));
    }
    @SubscribeEvent public static void submit(SubmitCustomGeometryEvent event) {
        var frame=frames.get(event.getLevelRenderState());
        if(frame==null)return;
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(),
                RenderTypes.entityTranslucentEmissive(WHITE),(pose,out)->{
            for(var drop:frame.ink)for(var v:VindicationSphereMesh.VERTICES){
                float x=drop.x+drop.radius*v.nx(), y=drop.y+drop.height*v.ny(), z=drop.z+drop.radius*v.nz();
                int rim=(int)(10*Math.pow(Math.max(0,v.ny()),5));
                vertex(pose,out,x,y,z,0xFF020104+(rim<<16)+rim);
            }
            for(Vec3 p:frame.rain){
                double length=Math.max(.01,Math.hypot(p.x,p.z));
                float dx=(float)(.021*p.z/length), dz=(float)(-.021*p.x/length);
                float x=(float)p.x,y=(float)p.y,z=(float)p.z;
                vertex(pose,out,x-dx,y,z-dz,0xE2B10008);
                vertex(pose,out,x+dx,y,z+dz,0xE2B10008);
                vertex(pose,out,x+dx+.03F,y+.5F,z+dz,0x55890006);
                vertex(pose,out,x-dx+.03F,y+.5F,z-dz,0x55890006);
            }
        });
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer out,float x,float y,float z,int color){
        out.addVertex(pose,x,y,z).setColor(color).setUv(.5F,.5F).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0x00F000F0).setNormal(pose,0,1,0);
    }
}
