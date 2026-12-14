package net.beamex.shamaschizm.advancement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

@EventBusSubscriber(modid = "shamaschizm", value = Dist.CLIENT)
public final class DepthNotice {
    private static final Identifier PANEL = Identifier.withDefaultNamespace("toast/system");
    private static final Identifier DARK = Identifier.withDefaultNamespace("textures/mob_effect/darkness.png");
    private static final Component DESCRIPTION = Component.literal(SchizmMilestones.DESCRIPTION);

    @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
        // Vanilla toasts play entrance and exit sounds, so draw this one directly.
        event.registerAboveAll(SchizmMilestones.id("depth_notice"), (gui, delta) -> {
            long start = SchizmMilestones.noticeTime;
            if (start == 0) return;
            double seconds = (System.nanoTime() - start) / 1e9;
            var mc = Minecraft.getInstance();
            if (seconds >= 6 || mc.level == null) {
                SchizmMilestones.noticeTime = 0;
                return;
            }
            if (mc.gui.hud.isHidden()) return;
            int width = Math.min(216, gui.guiWidth() - 8);
            var lines = mc.font.split(DESCRIPTION, width - 36);
            int height = 20 + lines.size() * mc.font.lineHeight;
            double slide = Math.min(1, Math.min(seconds, 6 - seconds) / 0.25);
            int x = gui.guiWidth() - (int)Math.round(width * slide * (2 - slide));
            gui.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL, x, 0, width, height);
            gui.blit(RenderPipelines.GUI_TEXTURED, DARK, x + 6, (height - 18) / 2, 0, 0, 18, 18, 18, 18);
            gui.text(mc.font, SchizmMilestones.TITLE, x + 29, 5, 0xFFFFFF55);
            int y = 16;
            for (var line : lines) {
                gui.text(mc.font, line, x + 29, y, 0xFFFFFFFF);
                y += mc.font.lineHeight;
            }
        });
    }
}
