package live.elitecraft.gmate.ui.screen;

import java.util.*;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.network.LiveNetworkAdapter;
import live.elitecraft.gmate.ui.panel.GlassHitbox;
import live.elitecraft.gmate.ui.theme.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class AuthScreen extends Screen {
    private EditBox passBox;
    private final List<GlassHitbox> hits = new ArrayList<>();
    private String error = "";

    public AuthScreen() { super(Component.literal("gMate")); }

    @Override
    protected void init() {
        if (minecraft != null && minecraft.getUser() != null) {
            String mcName = minecraft.getUser().getName();
            if (mcName != null && !mcName.isBlank()) GmateClient.ensureConnected(mcName);
        }
        int pw = Math.min(220, width - 28), px = (width - pw) / 2, py = (height - 108) / 2;
        passBox = addRenderableWidget(new EditBox(font, px + 16, py + 44, pw - 32, 18, Component.literal("Password")));
        passBox.setMaxLength(48);
        passBox.setHint(Component.literal("Password"));
    }

    private void submit() {
        String p = passBox == null ? "" : passBox.getValue().trim();
        if (p.length() < 4) { error = "Min 4 characters"; return; }
        GmateSessionStore s = GmateSessionStore.get();
        if (GmateClient.net() instanceof LiveNetworkAdapter live) live.authenticateWithPassword(p);
        s.authenticated = true;
        s.needsPasswordCreate = false;
        minecraft.gui.setScreen(new GmateLobbyScreen());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        for (GlassHitbox h : hits) if (h.hit(e.x(), e.y())) { h.onClick.run(); return true; }
        return super.mouseClicked(e, dbl);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float dt) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        McUiBridge.drawSunsetBackdrop(g, width, height);
        int pw = Math.min(220, width - 28), ph = 108, px = (width - pw) / 2, py = (height - ph) / 2;
        McUiBridge.drawPanel(g, "panels/panel_main.png", px, py, pw, ph, true);
        GmateFonts.drawHeadingCentered(g, font, "gMate", width / 2, py + 11, SunsetGlassTheme.ACCENT_GOLD);
        GmateFonts.drawBodyCentered(g, font, GmateSessionStore.get().username, width / 2, py + 27, SunsetGlassTheme.TEXT_PRIMARY);
        if (!error.isEmpty()) GmateFonts.drawBodyCentered(g, font, error, width / 2, py + ph + 6, SunsetGlassTheme.STATUS_DANGER);
        hits.clear();
        hits.add(new GlassHitbox(px + 16, py + 72, pw - 32, 20, "LOGIN", null, GlassHitbox.Style.PRIMARY, true, true, 0, this::submit));
        for (GlassHitbox h : hits) h.draw(g, font, mx, my);
        super.extractRenderState(g, mx, my, dt);
    }
}
