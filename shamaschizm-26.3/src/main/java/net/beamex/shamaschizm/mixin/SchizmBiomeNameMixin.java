package net.beamex.shamaschizm.mixin;

import net.beamex.shamaschizm.world.Schizm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntryBiome;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Display-only name: preserves Plains data, tags and existing chunk palettes. */
@Mixin(DebugEntryBiome.class)
public abstract class SchizmBiomeNameMixin {
    @Inject(method = "printBiome", at = @At("HEAD"), cancellable = true)
    private static void shamaschizm$biomeName(Holder<Biome> biome, CallbackInfoReturnable<String> cir) {
        var camera = Minecraft.getInstance().getCameraEntity();
        if (camera != null && camera.level().dimension().equals(Schizm.KEY)) {
            cir.setReturnValue("Schizm");
        }
    }
}
