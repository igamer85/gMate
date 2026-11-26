package live.elitecraft.gmate.bridge;

import com.mojang.blaze3d.platform.NativeImage;
import java.net.URI;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.ui.theme.GmateAssets;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class McUiBridge {
    private static final long START_MS = System.currentTimeMillis();
    private static Identifier vignetteTexId = null;

    private McUiBridge() {}

    public static void drawSunsetBackdrop(GuiGraphicsExtractor g, int w, int h) {
        drawSunsetBackdrop(g, w, h, false);
    }

    public static void drawSunsetBackdrop(GuiGraphicsExtractor g, int w, int h, boolean teamMode) {
        String bg = teamMode ? GmateAssets.lobbyTeamBg() : GmateAssets.lobbySoloBg();
        boolean hasBg = GmateTextureLoader.drawCover(g, bg, w, h);
        if (!hasBg && teamMode) hasBg = GmateTextureLoader.drawCover(g, GmateAssets.lobbySoloBg(), w, h);
        if (!hasBg) drawFallbackDepthBackdrop(g, w, h);

        // Very slow, subtle sun glow drift along sunset horizon (off in Low-End Mode)
        if (!GmateConfig.get().lowEndMode) {
            double phase = (System.currentTimeMillis() - START_MS) * 0.000032;
            int sunSize = Math.max(68, Math.min(w, h) / 3);
            int sunX = (int) (w * (teamMode ? 0.72 : 0.28) - sunSize / 2.0 + Math.sin(phase) * (w * 0.014));
            int sunY = (int) (h * 0.43 - sunSize / 2.0 + Math.cos(phase) * (h * 0.010));
            GmateTextureLoader.draw(g, GmateAssets.sunGlow(), sunX, sunY, sunSize, sunSize, 512);
        }

        // Smooth Radial Cinematic Vignette (darkens edges/corners so UI & 3D characters pop)
        drawVignette(g, w, h);
    }

    public static void drawVignette(GuiGraphicsExtractor g, int w, int h) {
        Identifier id = ensureVignetteTexture();
        if (id != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0f, 0.0f, w, h, w, h);
        }
        // Subtle top & bottom framing gradients for crisp HUD legibility
        g.fillGradient(0, 0, w, Math.max(38, h / 6), 0xC8070510, 0x00070510);
        g.fillGradient(0, h - Math.max(54, h / 4), w, h, 0x00070510, 0xDD070510);
    }

    private static Identifier ensureVignetteTexture() {
        if (vignetteTexId != null) return vignetteTexId;
        try {
            int sz = 256;
            NativeImage img = new NativeImage(sz, sz, false);
            double half = sz * 0.5;
            for (int y = 0; y < sz; y++) {
                double ny = (y - half) / half;
                for (int x = 0; x < sz; x++) {
                    double nx = (x - half) / half;
                    double dist = Math.hypot(nx * 0.92, ny * 1.04);
                    double t = Math.clamp((dist - 0.52) / 0.78, 0.0, 1.0);
                    double smooth = t * t * (3.0 - 2.0 * t);
                    int alpha = Math.clamp((int) Math.round(smooth * 195.0), 0, 210);
                    img.setPixel(x, y, (alpha << 24) | 0x07040F);
                }
            }
            Identifier id = Identifier.fromNamespaceAndPath("gmate", "dyn_vignette_overlay");
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "gmate_vignette", img));
            vignetteTexId = id;
        } catch (Throwable ignored) {}
        return vignetteTexId;
    }

    private static void drawFallbackDepthBackdrop(GuiGraphicsExtractor g, int w, int h) {
        int horizon = (int) (h * 0.62f);
        g.fillGradient(0, 0, w, horizon, 0xFF1A1033, 0xFF5D264B);
        g.fillGradient(0, horizon, w, h, 0xFF231836, 0xFF0C0816);
    }

    public static void drawGlassCard(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active) {
        drawAestheticPanel(g, x, y, w, h, active, active ? SunsetGlassTheme.ACCENT_GOLD : SunsetGlassTheme.BORDER_SUBTLE);
    }

    public static void drawPanel(GuiGraphicsExtractor g, String panelAsset, int x, int y, int w, int h, boolean active) {
        // Drop shadow for floating depth
        g.fill(x + 2, y + 3, x + w + 3, y + h + 3, 0x66040208);
        // Frosted dark obsidian gradient base (always clean & high-contrast)
        g.fillGradient(x, y, x + w, y + h, SunsetGlassTheme.GLASS_TOP, SunsetGlassTheme.GLASS_BOTTOM);
        if (panelAsset != null) {
            GmateTextureLoader.draw(g, panelAsset, x, y, w, h, 512);
            // Subtle dark scrim so bright textures never wash out text
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x7A090614);
        }
        int border = active ? SunsetGlassTheme.ACCENT_GOLD : SunsetGlassTheme.BORDER_SUBTLE;
        g.fill(x, y, x + w, y + 1, border);
        g.fill(x, y + h - 1, x + w, y + h, border);
        g.fill(x, y, x + 1, y + h, border);
        g.fill(x + w - 1, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, SunsetGlassTheme.HIGHLIGHT_TOP);
        if (active) drawCornerTicks(g, x, y, w, h, SunsetGlassTheme.ACCENT_GOLD_BRIGHT);
    }

    public static void drawAestheticPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, int accent) {
        g.fill(x + 2, y + 3, x + w + 3, y + h + 3, 0x66040208);
        g.fillGradient(x, y, x + w, y + h, SunsetGlassTheme.GLASS_TOP, SunsetGlassTheme.GLASS_BOTTOM);
        g.fill(x, y, x + w, y + 1, accent);
        g.fill(x, y + h - 1, x + w, y + h, accent);
        g.fill(x, y, x + 1, y + h, accent);
        g.fill(x + w - 1, y, x + w, y + h, accent);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, SunsetGlassTheme.HIGHLIGHT_TOP);
        if (active) drawCornerTicks(g, x, y, w, h, accent);
    }

    public static void drawCornerTicks(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        int len = Math.min(8, Math.min(w, h) / 4);
        g.fill(x, y, x + len, y + 2, c);
        g.fill(x, y, x + 2, y + len, c);
        g.fill(x + w - len, y, x + w, y + 2, c);
        g.fill(x + w - 2, y, x + w, y + len, c);
        g.fill(x, y + h - 2, x + len, y + h, c);
        g.fill(x, y + h - len, x + 2, y + h, c);
        g.fill(x + w - len, y + h - 2, x + w, y + h, c);
        g.fill(x + w - 2, y + h - len, x + w, y + h, c);
    }

    public static void drawBadge(GuiGraphicsExtractor g, Font f, String text, int x, int y, int bg, int fg) {
        int bw = GmateFonts.bodyWidth(f, text) + 6;
        g.fill(x, y, x + bw, y + 10, bg);
        g.fill(x, y, x + bw, y + 1, fg);
        GmateFonts.drawBody(g, f, text, x + 3, y + 1, fg);
    }

    public static void drawNotifyDot(GuiGraphicsExtractor g, Font f, int count, int x, int y) {
        if (count <= 0) return;
        String txt = count > 9 ? "9+" : String.valueOf(count);
        int bw = Math.max(10, GmateFonts.bodyWidth(f, txt) + 4);
        g.fill(x, y, x + bw, y + 10, SunsetGlassTheme.BADGE_NOTIFY);
        g.fill(x, y, x + bw, y + 1, 0xFFFFB4B4);
        GmateFonts.drawBodyCentered(g, f, txt, x + bw / 2, y + 1, 0xFFFFFFFF);
    }

    public static boolean drawIcon(GuiGraphicsExtractor g, String iconAsset, int x, int y, int size) {
        return iconAsset != null && GmateTextureLoader.draw(g, iconAsset, x, y, size, size, 128);
    }

    public static void openUrl(String url) {
        try { Util.getPlatform().openUri(URI.create(url)); } catch (Exception ignored) {}
    }

    public static void openSingleplayer(Screen parent) {
        Minecraft.getInstance().gui.setScreen(new SelectWorldScreen(parent));
    }

    public static void openMultiplayer(Screen parent) {
        Minecraft.getInstance().gui.setScreen(new JoinMultiplayerScreen(parent));
    }

    public static void connectToServer(Screen parent, String displayName, String address) {
        Minecraft mc = Minecraft.getInstance();
        String host = (address == null || address.isBlank()) ? "play.elitecraft.live:20047" : address.trim();
        String name = (displayName == null || displayName.isBlank()) ? "EliteCraft SMP" : displayName.trim();
        ServerAddress serverAddress = ServerAddress.parseString(host);
        ServerData serverData = new ServerData(name, host, ServerData.Type.OTHER);
        mc.execute(() -> ConnectScreen.startConnecting(parent, mc, serverAddress, serverData, false, null));
    }

    public static void openMcOptions(Screen parent) {
        Minecraft mc = Minecraft.getInstance();
        mc.gui.setScreen(new OptionsScreen(parent, mc.options, false));
    }
}
