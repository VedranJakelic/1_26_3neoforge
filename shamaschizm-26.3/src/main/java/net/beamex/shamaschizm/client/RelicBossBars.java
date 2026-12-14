package net.beamex.shamaschizm.client;

import net.minecraft.client.Minecraft;
import net.beamex.shamaschizm.saints.vindication.VindicationEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/** Pixel-aligned frames for the existing server boss events. */
@EventBusSubscriber(modid = "shamaschizm", value = Dist.CLIENT)
public final class RelicBossBars {
    private static final Identifier STYLITE = Identifier.fromNamespaceAndPath("shamaschizm", "textures/gui/bossbar/stylite.png");
    private static final Identifier VINDICATION = Identifier.fromNamespaceAndPath("shamaschizm", "textures/gui/bossbar/vindication.png");
    // Native 232 x 21 sprite. The six candle tops are relative to its upper left.
    private static final int[][] WICKS = {{105, 6}, {109, 3}, {112, 1}, {116, 0}, {120, 4}, {124, 2}};

    private RelicBossBars() {}

    @SubscribeEvent
    public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        String name = event.getBossEvent().getName().getString();
        boolean stylite = name.equals("The Stylite");
        if (!stylite && !name.equals("Vindication of the Templars")) return;
        event.setCanceled(true);
        var mc = Minecraft.getInstance();
        var gui = event.getGuiGraphics();
        int center = gui.guiWidth() / 2;
        int x = center - 116;
        int y = stylite ? Math.max(7, event.getY() - 5) : Math.max(mc.font.lineHeight + 3, event.getY());
        // Both supplied frames have identical rails. Keep the health behind the ornaments.
        int left = x + 17;
        int width = 198;
        int top = y + 9;
        int bottom = y + 13;
        float progress = Math.max(0, Math.min(1, event.getBossEvent().getProgress()));
        int filled = Math.round(width * progress);
        gui.fill(left, top, left + width, bottom, 0xFF21191C);
        if (filled > 0) {
            gui.fill(left, top, left + filled, bottom, stylite ? 0xFF803D43 : 0xFF285A83);
            gui.fill(left, top, left + filled, top + 1, stylite ? 0xFFB67270 : 0xFF79B5C9);
            gui.fill(left, bottom - 1, left + filled, bottom, stylite ? 0xFF4F272E : 0xFF173650);
        }
        double ticks = mc.level == null ? 0.0 :
                mc.level.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (stylite) {
            if (mc.level != null) smoke(gui, x, y, ticks / 20.0);
            gui.blit(RenderPipelines.GUI_TEXTURED, STYLITE, x, y, 0, 0, 232, 21, 232, 21);
        } else {
            drawSkull(gui, x, y, mc, ticks);
        }
        // Keep the title clear of the frame.
        int titleY = stylite ? y + 23 : y - mc.font.lineHeight - 1;
        gui.centeredText(mc.font, event.getBossEvent().getName(), center, titleY, 0xFFE5D9C6);
        int contentBottom = stylite ? titleY + mc.font.lineHeight : y + 29;
        event.setIncrement(contentBottom + 14 - event.getY());
    }

    private static final int[] JITTER_X = {0, 1, -1, 0, -1, 1, 0, 1, -1, 1, 0, -1};
    private static final int[] JITTER_Y = {0, 0, 1, -1, 0, 1, 0, -1, 0, 0, 1, -1};

    private static void drawSkull(GuiGraphicsExtractor gui, int x, int y, Minecraft mc, double ticks) {
        gui.blit(RenderPipelines.GUI_TEXTURED, VINDICATION, x, y, 0, 0, 232, 33, 232, 33);
        if (mc.level == null || mc.player == null) return;
        VindicationEntity boss = null;
        double nearest = Double.MAX_VALUE;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof VindicationEntity candidate) || !candidate.isAlive()) continue;
            double distance = candidate.distanceToSqr(mc.player);
            if (distance < nearest) {
                nearest = distance;
                boss = candidate;
            }
        }
        if (boss == null || !boss.isCharging()) return;
        float charge = Math.min(1F, boss.chargeProgress() + (float)(ticks - Math.floor(ticks)) / 20F);
        int step = Math.floorMod((int)Math.floor(ticks * 2), JITTER_X.length);
        int dx = charge < 0.35F && step % 2 == 0 ? 0 : JITTER_X[step];
        int dy = charge < 0.55F ? 0 : JITTER_Y[step];

        // Clear only the eye inside the mouth. The jaw, skull and rails stay fixed.
        gui.fill(x + 113, y + 12, x + 121, y + 17, 0xFF170F26);
        gui.fill(x + 114, y + 17, x + 120, y + 18, 0xFF170F26);
        int cx = x + 117 + dx;
        int cy = y + 15 + dy;
        // Taper the lower edge so the moving sprite never carries jaw pixels.
        gui.blit(RenderPipelines.GUI_TEXTURED, VINDICATION, cx - 4, cy - 3, 113, 12, 8, 5, 232, 33);
        gui.blit(RenderPipelines.GUI_TEXTURED, VINDICATION, cx - 3, cy + 2, 114, 17, 6, 1, 232, 33);
        int glow = ((int)(14 + 46 * charge) << 24) | 0x003EAFFF;
        gui.fill(cx - 6, cy - 2, cx + 6, cy + 2, glow);
        gui.fill(cx - 4, cy - 4, cx + 4, cy + 4, glow);
        int shine = ((int)(55 + 195 * charge) << 24) | 0x00DCFFFF;
        gui.fill(cx - 2, cy - 1, cx - 1, cy + 1, shine);
        gui.fill(cx + 1, cy - 1, cx + 2, cy + 1, shine);
        if (charge > 0.75F) {
            gui.fill(cx - 8, cy, cx + 8, cy + 1, ((int)((charge - 0.75F) * 440) << 24) | 0x009FEFFF);
        }
    }

    /** Faint one-pixel wisps rising and drifting left, with staggered emission. */
    private static void smoke(GuiGraphicsExtractor gui, int x, int y, double seconds) {
        for (int candle = 0; candle < WICKS.length; candle++) {
            for (int puff = 0; puff < 4; puff++) {
                double age = (seconds * 0.45 + puff * 0.25 + candle * 0.137) % 1.0;
                int alpha = (int) (58 * Math.sin(Math.PI * age));
                int px = x + WICKS[candle][0] - (int) Math.round(age * 6 + Math.sin(age * 7 + candle) * age);
                int py = y + WICKS[candle][1] - 1 - (int) Math.round(age * 6);
                gui.fill(px, py, px + (age > 0.45 ? 2 : 1), py + 1, (alpha << 24) | 0xB4B3B7);
            }
        }
    }
}
