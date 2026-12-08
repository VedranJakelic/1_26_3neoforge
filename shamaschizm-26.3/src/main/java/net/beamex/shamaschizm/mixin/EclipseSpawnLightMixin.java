package net.beamex.shamaschizm.mixin;

import net.beamex.shamaschizm.eclipse.Eclipses;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The placement event alone cannot bypass PathfinderMob's second light-dependent check. */
@Mixin(PathfinderMob.class)
public abstract class EclipseSpawnLightMixin {
    @Inject(method="checkSpawnRules",at=@At("HEAD"),cancellable=true)
    private void shamaschizm$eclipseLight(LevelAccessor level, EntitySpawnReason reason,
                                        CallbackInfoReturnable<Boolean> ci) {
        var mob=(PathfinderMob)(Object)this;
        if(reason!=EntitySpawnReason.NATURAL || mob.level().isClientSide()
                || level.getDifficulty()==Difficulty.PEACEFUL
                || !Eclipses.active(mob.level(),mob.blockPosition()))return;
        var type=mob.getType();
        if(type!=EntityTypes.ZOMBIE && type!=EntityTypes.SKELETON && type!=EntityTypes.HUSK
                && type!=EntityTypes.WITHER_SKELETON && type!=EntityTypes.SPIDER
                && type!=EntityTypes.CREEPER)return;
        // Retain vanilla support-block rules. Spawn callers still check obstruction,
        // and NeoForge placement/position handlers still apply their population guards.
        ci.setReturnValue(Mob.checkMobSpawnRules((net.minecraft.world.entity.EntityType<? extends Mob>)type,level,reason,mob.blockPosition(),level.getRandom()));
    }
}
