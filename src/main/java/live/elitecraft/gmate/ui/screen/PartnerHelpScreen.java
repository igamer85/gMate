package live.elitecraft.gmate.ui.screen;

import java.util.ArrayList;
import java.util.List;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.ui.panel.GlassHitbox;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class PartnerHelpScreen extends Screen {
    public enum Mode { PARTNER_SIGNUP, HELP }

    private final Screen parent;
    private final Mode mode;
    private final List<GlassHitbox> hits = new ArrayList<>();

    public PartnerHelpScreen(Screen parent, Mode mode) {
        super(Component.literal("gMate Hub"));
        this.parent = parent;
        this.mode = mode;
    }

    private void rebuildHits(int px, int py, int pw, int ph) {
        hits.clear();
        int bw = (pw - 28) / 2;
        int by = py + ph - 26;
        if (mode == Mode.PARTNER_SIGNUP) {
            hits.add(new GlassHitbox(px + 10, by, bw, 18, "Open Partner API", GlassHitbox.Style.PRIMARY, true,
                () -> McUiBridge.openUrl("https://api.elitecraft.live")));
        } else {
            hits.add(new GlassHitbox(px + 10, by, bw, 18, "Open Website", GlassHitbox.Style.PRIMARY, true,
                () -> McUiBridge.openUrl("https://elitecraft.live")));
        }
        hits.add(new GlassHitbox(px + 18 + bw, by, bw, 18, "Back", GlassHitbox.Style.SECONDARY, true,
            () -> minecraft.gui.setScreen(parent)));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (GlassHitbox h : hits) if (h.hit(event.x(), event.y())) { h.onClick.run(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float dt) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        McUiBridge.drawSunsetBackdrop(g, width, height);
        int pw = Math.min(292, width - 24);
        int ph = 136;
        int px = (width - pw) / 2;
        int py = (height - ph) / 2;

        McUiBridge.drawPanel(g, "panels/panel_popup.png", px, py, pw, ph, true);
        if (mode == Mode.PARTNER_SIGNUP) {
            GmateFonts.drawHeadingCentered(g, font, "PARTNER SMP HUB", width / 2, py + 14, SunsetGlassTheme.ACCENT_GOLD);
            GmateFonts.drawBodyCentered(g, font, "Add Squad VC, Guilds & Social Lobby", width / 2, py + 38, SunsetGlassTheme.TEXT_PRIMARY);
            GmateFonts.drawBodyCentered(g, font, "100% Free via api.elitecraft.live", width / 2, py + 54, SunsetGlassTheme.STATUS_OK);
            GmateFonts.drawBodyCentered(g, font, "Players pick your SMP beside START.", width / 2, py + 72, SunsetGlassTheme.TEXT_MUTED);
        } else {
            GmateFonts.drawHeadingCentered(g, font, "GMATE V1 HUB", width / 2, py + 14, SunsetGlassTheme.ACCENT_GOLD);
            GmateFonts.drawBodyCentered(g, font, "World Chat: 5m • Guild & DMs: 7d", width / 2, py + 38, SunsetGlassTheme.TEXT_PRIMARY);
            GmateFonts.drawBodyCentered(g, font, "Switch Team VC / Guild VC anytime.", width / 2, py + 54, SunsetGlassTheme.ACCENT_CYAN);
            GmateFonts.drawBodyCentered(g, font, "Portal: elitecraft.live", width / 2, py + 72, SunsetGlassTheme.STATUS_OK);
        }
        rebuildHits(px, py, pw, ph);
        for (GlassHitbox h : hits) h.draw(g, font, mx, my);
        super.extractRenderState(g, mx, my, dt);
    }
}
