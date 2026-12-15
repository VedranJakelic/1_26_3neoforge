package net.beamex.shamaschizm.mixin;

import net.beamex.shamaschizm.providence.Birthright;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(WingsLayer.class)
public abstract class ProvidenceWingsMixin {
    // Only the wings layer sees this virtual item. Armor and inventory retain the real chestplate.
    @Redirect(method="submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
        at=@At(value="FIELD", target="Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;chestEquipment:Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack shamaschizm$naturalWings(HumanoidRenderState state) {
        var level = Minecraft.getInstance().level;
        if (state instanceof AvatarRenderState avatar && level != null && Birthright.winged(level.getEntity(avatar.id)))
            return new ItemStack(Items.ELYTRA);
        return state.chestEquipment;
    }
}
