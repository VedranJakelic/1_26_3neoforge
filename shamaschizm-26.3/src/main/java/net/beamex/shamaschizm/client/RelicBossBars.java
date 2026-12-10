package net.beamex.shamaschizm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/** Native-resolution frames for the existing server boss events. */
@EventBusSubscriber(modid = "shamaschizm", value = Dist.CLIENT)
public final class RelicBossBars {
    private static final Identifier STYLITE = Identifier.fromNamespaceAndPath("shamaschizm", "textures/gui/bossbar/stylite.png");
    private static final Identifier VINDICATION = Identifier.fromNamespaceAndPath("shamaschizm", "textures/gui/bossbar/vindication.png");
    // Wick tips in the 224x74 Stylite texture; never scaled independently of the GUI.
    private static final int[][] WICKS = {{93, 24}, {101, 19}, {112, 14}, {123, 20}, {131, 26}};

    private RelicBossBars() {}

    @SubscribeEvent
    public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        String name = event.getBossEvent().getName().getString();
        boolean stylite = name.equals("The Stylite");
        if (!stylite && !name.equals("Vindication of the Templars")) return;
        event.setCanceled(true);
        var mc = Minecraft.getInstance();
        var gui = event.getGuiGraphics();
        int center = event.getX() + 91;
        int x = center - 112;
        int y = event.getY();
        int height = stylite ? 74 : 72;
        int left = x + 24;
        int width = stylite ? 176 : 180;
        int top = y + (stylite ? 37 : 31);
        int bottom = y + (stylite ? 46 : 38);
        float progress = Math.max(0, Math.min(1, event.getBossEvent().getProgress()));
        int filled = Math.round(width * progress);
        gui.fill(left, top, left + width, bottom, 0xFF21191C);
        if (filled > 0) {
            gui.fill(left, top, left + filled, bottom, stylite ? 0xFF803D43 : 0xFF285A83);
            gui.fill(left, top, left + filled, top + 1, stylite ? 0xFFB67270 : 0xFF79B5C9);
            gui.fill(left, bottom - 1, left + filled, bottom, stylite ? 0xFF4F272E : 0xFF173650);
        }
        gui.blit(RenderPipelines.GUI_TEXTURED, stylite ? STYLITE : VINDICATION,
                x, y, 0, 0, 224, height, 224, height);
        if (stylite && mc.level != null) {
            double seconds = (mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / 20.0;
            smoke(gui, x, y, seconds);
        }
        gui.centeredText(mc.font, event.getBossEvent().getName(), center, y - 9, 0xFFE5D9C6);
        event.setIncrement(height + 10);
    }

    /** Faint one-pixel wisps rising and drifting left, with staggered emission. */
    private static void smoke(GuiGraphicsExtractor gui, int x, int y, double seconds) {
        for (int candle = 0; candle < WICKS.length; candle++) {
            for (int puff = 0; puff < 4; puff++) {
                double age = (seconds * 0.45 + puff * 0.25 + candle * 0.137) % 1.0;
                int alpha = (int) (58 * Math.sin(Math.PI * age));
                int px = x + WICKS[candle][0] - (int) Math.round(age * 8 + Math.sin(age * 7 + candle) * age);
                int py = y + WICKS[candle][1] - 1 - (int) Math.round(age * 9);
                gui.fill(px, py, px + (age > 0.45 ? 2 : 1), py + 1, (alpha << 24) | 0xB4B3B7);
            }
        }
    }
}
