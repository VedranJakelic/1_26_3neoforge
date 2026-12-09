package net.beamex.shamaschizm.mixin;

import net.beamex.shamaschizm.world.Schizm;
import net.beamex.shamaschizm.world.atmosphere.SchizmRoomNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntryBiome;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Write the actual F3 biome line, scoped to the currently displayed client level. */
@Mixin(DebugEntryBiome.class)
public abstract class SchizmBiomeNameMixin {
    @Unique private static Object shamaschizm$labelLevel;
    @Inject(method = "display", at = @At("HEAD"), cancellable = true)
    private void shamaschizm$biomeLine(DebugScreenDisplayer output, Level level,
            LevelChunk clientChunk, LevelChunk serverChunk, CallbackInfo ci) {
        var mc = Minecraft.getInstance();
        if (shamaschizm$labelLevel != mc.level) {
            shamaschizm$labelLevel = mc.level;
            SchizmRoomNetwork.clear();
        }
        if (mc.level == null || !mc.level.dimension().equals(Schizm.KEY)) return;
        var entity = mc.getCameraEntity();
        if (entity == null) return;
        var pos = entity.blockPosition();
        String name = SchizmRoomNetwork.name(pos);
        output.addLine("Biome: " + name);
        ci.cancel();
    }
}
