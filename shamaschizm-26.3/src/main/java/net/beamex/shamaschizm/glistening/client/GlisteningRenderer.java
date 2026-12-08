package net.beamex.shamaschizm.glistening.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.beamex.shamaschizm.glistening.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.*;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
@EventBusSubscriber(modid="shamaschizm",value=Dist.CLIENT)
public final class GlisteningRenderer extends MobRenderer<GlisteningOne,GlisteningRenderer.State,GlisteningModel> {
    public static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("shamaschizm","textures/entity/glistening_one.png");
    private final ItemModelResolver items;
    public static final class State extends LivingEntityRenderState {
        public final ItemStackRenderState tongue=new ItemStackRenderState();
        public float capeTilt;public boolean skull;
    }
    public GlisteningRenderer(EntityRendererProvider.Context c){
        super(c,new GlisteningModel(c.bakeLayer(GlisteningModel.LAYER)),.4F);items=c.getItemModelResolver();
        addLayer(new CustomHeadLayer<>(this,c.getModelSet(),c.getPlayerSkinRenderCache()));
        addLayer(new Details(this));
    }
    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(GlisteningOne e,State s,float partial){
        super.extractRenderState(e,s,partial);s.skull=!e.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        s.capeTilt=Math.min(.45F,s.walkAnimationSpeed*.45F);
        items.updateForLiving(s.tongue,e.tongue(),ItemDisplayContext.FIXED,e);
    }
    @Override public Identifier getTextureLocation(State s){return TEXTURE;}
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e){e.registerLayerDefinition(GlisteningModel.LAYER,GlisteningModel::layer);}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(GlisteningRegistration.TYPE,GlisteningRenderer::new);}
    private static final class Details extends RenderLayer<State,GlisteningModel> {
        private static final Identifier GLOW=Identifier.fromNamespaceAndPath("shamaschizm","textures/entity/glistening_eye_glow.png");
        Details(GlisteningRenderer parent){super(parent);}
        @Override public void submit(PoseStack pose,SubmitNodeCollector collector,int light,State s,float yaw,float pitch){
            if(s.isInvisible)return;
            pose.pushPose();getParentModel().getHead().translateAndRotate(pose);
            float z=-.125F;
            collector.submitCustomGeometry(pose,RenderTypes.entityCutout(GLOW),(matrix,v)->{
                // Tiny solid points inside the head. The opaque/cutout pass precedes
                // translucent head surfaces, avoiding their depth-write occlusion.
                int[][] faces={{0,2,4},{2,1,4},{1,3,4},{3,0,4},{2,0,5},{1,2,5},{3,1,5},{0,3,5}};
                for(int side:new int[]{-1,1}){
                    float x=side*.125F,y=-.3125F,r=.0125F;
                    float[][] points={{x+r,y,z},{x-r,y,z},{x,y+r,z},{x,y-r,z},{x,y,z+r},{x,y,z-r}};
                    for(var face:faces)for(int corner:new int[]{0,1,2,2}){
                        var p=points[face[corner]];
                        v.addVertex(matrix,p[0],p[1],p[2]).setColor(255,242,181,255).setUv(.5F,.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(matrix,(p[0]-x)/r,(p[1]-y)/r,(p[2]-z)/r);
                    }
                }
            });
            if(!s.tongue.isEmpty()){
                // Horizontal tongue inside the mouth: rotate the item's XY plane into XZ.
                // Its entire footprint fits within the head's +/-0.25 block interior.
                pose.translate(0,-.10,-.025);
                pose.rotateDegrees(com.mojang.math.Axis.XP,90);
                pose.scale(.32F,.32F,.32F);
                s.tongue.submit(pose,collector,light,OverlayTexture.NO_OVERLAY,0);
            }
            pose.popPose();
        }
    }
}
