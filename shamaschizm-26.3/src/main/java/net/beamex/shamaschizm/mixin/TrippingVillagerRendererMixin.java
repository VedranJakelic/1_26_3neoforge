package net.beamex.shamaschizm.mixin;

import net.beamex.shamaschizm.effect.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Viewer-only hallucination, using the same base artwork as RitualClient.QuestionRenderer. */
@Mixin(VillagerRenderer.class)
public abstract class TrippingVillagerRendererMixin {
    @Unique private static final Identifier shamaschizm$questionTexture=
            Identifier.fromNamespaceAndPath("shamaschizm","textures/entity/question_villager.png");

    @Inject(method="getTextureLocation(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)Lnet/minecraft/resources/Identifier;",
            at=@At("HEAD"),cancellable=true)
    private void shamaschizm$trippingAppearance(VillagerRenderState state,CallbackInfoReturnable<Identifier> ci){
        // Use the viewing player, not the villager or a temporary portal camera entity.
        var player=Minecraft.getInstance().player;
        if(player!=null && player.isAlive() && player.hasEffect(ModEffects.TRIPPING))
            ci.setReturnValue(shamaschizm$questionTexture);
    }
}
