package net.beamex.shamaschizm.providence;

import java.util.*;
import net.beamex.shamaschizm.centipede.BiteVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class ProvidenceClient {
    record Scene(Vec3 bottom,int age,long received) {
        float ageAt(double now) {return age+(float)Math.max(0,now-received);}
    }
    static final Map<Long,Scene> scenes=new HashMap<>();
    private static Level world;
    private static int dread;
    private static long stormEnd;
    public static boolean bloodStorm(Level level) {
        if(level==null || world!=level || level.dimension()!=Level.OVERWORLD || stormEnd==0)return false;
        long remaining=stormEnd-level.getOverworldClockTime();
        return remaining>0 && remaining<=6000 || remaining<=0 && remaining>=-110 && level.getRainLevel(1)>0;
    }
    @SubscribeEvent public static void fog(ViewportEvent.ComputeFogColor e) {
        var level=Minecraft.getInstance().level;
        if(!bloodStorm(level) || e.getCamera().entity()==null || e.getCamera().entity().level()!=level)return;
        var fluid=e.getCamera().getFluidInCamera();
        if(fluid!=net.minecraft.world.level.material.FogType.NONE && fluid!=net.minecraft.world.level.material.FogType.ATMOSPHERIC)return;
        float t=.84F*level.getRainLevel(e.getPartialTick());
        e.setRed(e.getRed()*(1-t)+.42F*t);
        e.setGreen(e.getGreen()*(1-t)+.016F*t);
        e.setBlue(e.getBlue()*(1-t)+.029F*t);
    }
    private static volatile float gain=1;
    public static float gain(){return gain;}
    private static void world(Level level) {
        if (world!=level) { world=level;stormEnd=0;scenes.clear();dread=0;gain=1; }
    }
    @SubscribeEvent public static void register(RegisterClientPayloadHandlersEvent e) {
        e.register(Omen.TYPE,(m,c)->c.enqueueWork(()->{
            var l=Minecraft.getInstance().level;
            world(l);
            if(l==null)return;
            if(m.age()==-3) {
                var player=Minecraft.getInstance().player;
                if(player!=null && player.getId()==m.base()) Birthright.receiveGift(player);
            } else if(m.age()==-2) stormEnd=m.base();
            else if(m.age()==-1) dread=60;
            else if(m.age()==0) scenes.remove(m.base());
            else scenes.put(m.base(),new Scene(Vec3.atBottomCenterOf(BlockPos.of(m.base())),m.age(),l.getGameTime()));
        }));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        var mc=Minecraft.getInstance();world(mc.level);
        if(world==null || mc.player==null || !mc.player.isAlive()){gain=1;dread=0;return;}
        if(mc.isPaused())return;
        scenes.values().removeIf(scene->world.getGameTime()-scene.received()>14);
        if(dread>0) {
            dread--;
            gain=1-.96F*Math.min(1F,Math.min((60-dread)/10F,dread/8F));
            if(dread==51 || dread==34 || dread==17) {
                BiteVisuals.playerId=mc.player.getId();BiteVisuals.receivedNanos=System.nanoTime();
            }
        } else gain=1;
    }
    public static float distortion() {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.level!=world || mc.player==null || scenes.isEmpty())return 0;
        var eye=mc.player.getEyePosition();
        float result=0;
        for(var scene:scenes.values()) {
            var diff=scene.bottom.add(0,1.85,0).subtract(eye);
            double distance=diff.length();
            double gaze=Math.max(0,mc.player.getLookAngle().dot(diff.normalize()));
            float pressure=(float)(Math.max(0,1-distance/36)*(.28+.72*gaze*gaze));
            result=Math.max(result,pressure*Math.clamp((scene.ageAt(world.getGameTime())-15)/85F,0,1));
        }
        return result;
    }
    @SubscribeEvent public static void hud(RegisterGuiLayersEvent e) {
        e.registerAboveAll(Birthright.id("dread"),(g,delta)->{
            if(dread<=0 || dread>45)return;
            int w=g.guiWidth(),h=g.guiHeight();
            float f=Math.min(1F,Math.min(dread/8F,(46-dread)/10F));
            g.fill(0,0,w,h,((int)(103*f)<<24)|0x990004);
            if(dread>35 || dread<5)return;
            int dx=(dread*17%5)-2,dy=(dread*11%3)-1;
            g.centeredText(Minecraft.getInstance().font,"You feel an overwhelming dread.",w/2+dx,h/2-4+dy,0xFFFF3037);
        });
    }
}
