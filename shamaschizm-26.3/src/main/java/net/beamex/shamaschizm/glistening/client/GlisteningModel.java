package net.beamex.shamaschizm.glistening.client;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
public final class GlisteningModel extends EntityModel<GlisteningRenderer.State> implements HeadedModel {
    public static final ModelLayerLocation LAYER=new ModelLayerLocation(Identifier.fromNamespaceAndPath("shamaschizm","glistening_one"),"main");
    private final ModelPart head,rightArm,leftArm,rightLeg,leftLeg,cape;
    public GlisteningModel(ModelPart root){super(root,net.minecraft.client.renderer.rendertype.RenderTypes::entityTranslucent);head=root.getChild("Head");rightArm=root.getChild("RightArm");leftArm=root.getChild("LeftArm");rightLeg=root.getChild("RightLeg");leftLeg=root.getChild("LeftLeg");cape=root.getChild("cape");}
    @Override public ModelPart getHead(){return head;}
    public static LayerDefinition layer(){
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        root.addOrReplaceChild("Head",CubeListBuilder.create().texOffs(0,41).mirror(false).addBox(-4.0F,-8.0F,-4.0F,8.0F,8.0F,8.0F,new CubeDeformation(0.5F)).texOffs(0,61).mirror(false).addBox(-4.0F,-8.0F,-4.0F,8.0F,8.0F,8.0F,new CubeDeformation(0.3F)).texOffs(42,0).mirror(false).addBox(-4.5F,-2.75F,-4.75F,9.0F,3.0F,5.0F,new CubeDeformation(0.4F)),PartPose.offset(0.0F,0.0F,0.0F));
        root.addOrReplaceChild("Body",CubeListBuilder.create().texOffs(32,41).mirror(false).addBox(-4.0F,0.0F,-2.0F,8.0F,12.0F,4.0F,new CubeDeformation(0.25F)).texOffs(0,0).mirror(false).addBox(-4.0F,0.0F,-2.0F,8.0F,7.0F,4.0F,new CubeDeformation(0.55F)).texOffs(0,11).mirror(false).addBox(-4.0F,9.0F,-2.0F,8.0F,4.0F,4.0F,new CubeDeformation(0.55F)),PartPose.offset(0.0F,0.0F,0.0F));
        root.addOrReplaceChild("RightArm",CubeListBuilder.create().texOffs(42,18).mirror(true).addBox(-3.0F,-2.0F,-2.0F,4.0F,12.0F,4.0F,new CubeDeformation(0.24F)).texOffs(56,50).mirror(true).addBox(-3.25F,-2.0F,-2.0F,4.0F,4.0F,4.0F,new CubeDeformation(0.5F)),PartPose.offset(-5.0F,2.0F,0.0F));
        root.addOrReplaceChild("LeftArm",CubeListBuilder.create().texOffs(42,18).mirror(false).addBox(-1.0F,-2.0F,-2.0F,4.0F,12.0F,4.0F,new CubeDeformation(0.24F)).texOffs(56,50).mirror(false).addBox(-0.75F,-2.0F,-2.0F,4.0F,4.0F,4.0F,new CubeDeformation(0.5F)),PartPose.offset(5.0F,2.0F,0.0F));
        root.addOrReplaceChild("RightLeg",CubeListBuilder.create().texOffs(56,34).mirror(false).addBox(-2.0F,0.0F,-2.0F,4.0F,12.0F,4.0F,new CubeDeformation(0.26F)),PartPose.offset(-1.9F,12.0F,0.0F));
        root.addOrReplaceChild("LeftLeg",CubeListBuilder.create().texOffs(56,34).mirror(true).addBox(-2.0F,0.0F,-2.0F,4.0F,12.0F,4.0F,new CubeDeformation(0.26F)),PartPose.offset(1.9F,12.0F,0.0F));
        root.addOrReplaceChild("cape",CubeListBuilder.create().texOffs(0,103).mirror(false).addBox(-9.0F,0.0F,-6.0F,18.0F,18.0F,7.0F,new CubeDeformation(-0.6F)),PartPose.offset(0.0F,0.0F,3.0F));
        return LayerDefinition.create(mesh,128,128);
    }
    @Override public void setupAnim(GlisteningRenderer.State s){
        super.setupAnim(s);head.yRot=s.yRot*(float)Math.PI/180;head.xRot=s.xRot*(float)Math.PI/180;
        float walk=s.walkAnimationPos*.6662F,amount=Math.min(1,s.walkAnimationSpeed);
        rightLeg.xRot=Mth.cos(walk)*1.1F*amount;leftLeg.xRot=-rightLeg.xRot;
        rightArm.xRot=-rightLeg.xRot*.65F;leftArm.xRot=-leftLeg.xRot*.65F;
        // Shoulder pivot, with a smooth speed-driven backward lift and gentle sway.
        cape.xRot=.06F+s.capeTilt;cape.zRot=Mth.sin(walk*.5F)*.035F*amount;
    }
}
