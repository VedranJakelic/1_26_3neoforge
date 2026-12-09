package net.beamex.shamaschizm.mixin;
import net.beamex.shamaschizm.mimic.MimicChests;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(ChestBlock.class)
public abstract class MimicChestOpenMixin {
 @Inject(method="useWithoutItem",at=@At("HEAD"),cancellable=true)
 private void open(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit,CallbackInfoReturnable<InteractionResult> ci){
  if(MimicChests.open(level,pos,state,player))ci.setReturnValue(InteractionResult.SUCCESS);
 }
}
