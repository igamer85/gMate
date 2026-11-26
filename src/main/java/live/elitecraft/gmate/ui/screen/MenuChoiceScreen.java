package live.elitecraft.gmate.ui.screen;

import java.util.*;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.network.LiveNetworkAdapter;
import live.elitecraft.gmate.ui.panel.GlassHitbox;
import live.elitecraft.gmate.ui.theme.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class MenuChoiceScreen extends Screen {
  private final List<GlassHitbox> hits = new ArrayList<>();
  public MenuChoiceScreen() { super(Component.literal("Choose Menu Style")); }

  private void pick(boolean vanilla) {
    if (GmateClient.net() instanceof LiveNetworkAdapter live) live.saveMenuPreference(vanilla);
    minecraft.gui.setScreen(vanilla ? new TitleScreen() : new GmateLobbyScreen());
  }

  @Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
    for (GlassHitbox h : hits) if (h.hit(e.x(), e.y())) { h.onClick.run(); return true; }
    return super.mouseClicked(e, dbl);
  }

  @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float dt) {}

  @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
    McUiBridge.drawSunsetBackdrop(g, width, height);
    int pw = Math.min(286, width - 24), ph = 148, px = (width - pw) / 2, py = (height - ph) / 2;
    McUiBridge.drawPanel(g, "panels/panel_main.png", px, py, pw, ph, true);
    GmateFonts.drawHeadingCentered(g, font, "CHOOSE YOUR MENU", width / 2, py + 12, SunsetGlassTheme.ACCENT_GOLD);
    GmateFonts.drawBodyCentered(g, font, "Saved to your account • Toggle anytime in Opts", width / 2, py + 28, SunsetGlassTheme.TEXT_MUTED);
    hits.clear();
    hits.add(new GlassHitbox(px + 16, py + 48, pw - 32, 26, "gMate Custom Lobby", null, GlassHitbox.Style.PRIMARY, true, true, 0, () -> pick(false)));
    GmateFonts.drawBodyCentered(g, font, "3D Squad Stage, Friends, Guilds & Voice", width / 2, py + 78, SunsetGlassTheme.TEXT_SECONDARY);
    hits.add(new GlassHitbox(px + 16, py + 94, pw - 32, 26, "Vanilla Minecraft Menu", null, GlassHitbox.Style.SECONDARY, true, true, 0, () -> pick(true)));
    GmateFonts.drawBodyCentered(g, font, "Classic title screen • Press [K] for gMate", width / 2, py + 124, SunsetGlassTheme.TEXT_SECONDARY);
    for (GlassHitbox h : hits) h.draw(g, font, mx, my);
    super.extractRenderState(g, mx, my, dt);
  }
}
