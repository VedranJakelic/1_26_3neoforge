package net.beamex.shamaschizm.mixin;
import net.beamex.shamaschizm.mimic.MimicChest;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ChestBlockEntity.class)
public abstract class MimicChestStateMixin implements MimicChest {
 @Unique private int shamaschizm$mimic;
 public int mimicDecision(){return shamaschizm$mimic;}
 public void mimicDecision(int value){shamaschizm$mimic=value;((ChestBlockEntity)(Object)this).setChanged();}
 @Inject(method="loadAdditional",at=@At("TAIL")) private void load(ValueInput input,CallbackInfo ci){shamaschizm$mimic=Math.clamp(input.getIntOr("ShamaschizmMimic",0),0,3);}
 @Inject(method="saveAdditional",at=@At("TAIL")) private void save(ValueOutput output,CallbackInfo ci){output.putInt("ShamaschizmMimic",shamaschizm$mimic);}
 @Inject(method="startOpen",at=@At("HEAD")) private void opened(ContainerUser user,CallbackInfo ci){if(user.getLivingEntity() instanceof Player p&&!p.isSpectator())mimicDecision(OPENED);}
}
