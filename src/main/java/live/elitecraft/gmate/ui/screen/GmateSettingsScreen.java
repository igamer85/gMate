package live.elitecraft.gmate.ui.screen;

import java.util.*;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.network.LiveNetworkAdapter;
import live.elitecraft.gmate.ui.panel.GlassHitbox;
import live.elitecraft.gmate.ui.theme.*;
import live.elitecraft.gmate.updater.AutoUpdaterService;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class GmateSettingsScreen extends Screen {
  private final Screen parent;
  private final List<GlassHitbox> hits = new ArrayList<>();
  private EditBox feedbackBox;
  private String notice = "";

  public GmateSettingsScreen(Screen parent) { super(Component.literal("gMate Settings")); this.parent = parent; }

  @Override protected void init() {
    int pw = Math.min(314, width - 20), ph = 258, px = (width - pw) / 2, py = (height - ph) / 2;
    feedbackBox = new EditBox(font, px + 14, py + 154, pw - 86, 17, Component.literal("Suggestion or bug..."));
    feedbackBox.setMaxLength(300);
    feedbackBox.setHint(Component.literal("Type suggestion / bug..."));
    addRenderableWidget(feedbackBox);
  }

  private void rebuildHits(int px, int py, int pw, int ph) {
    hits.clear();
    GmateConfig c = GmateConfig.get();
    int tx = px + pw - 62, ry = py + 28;
    hits.add(new GlassHitbox(tx, ry, 50, 15, c.publicStatsEnabled ? "ON" : "OFF", null, c.publicStatsEnabled ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.publicStatsEnabled = !c.publicStatsEnabled; GmateConfig.save(); }));
    ry += 18;
    hits.add(new GlassHitbox(tx, ry, 50, 15, c.showMoneyInStats ? "ON" : "OFF", null, c.showMoneyInStats ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.showMoneyInStats = !c.showMoneyInStats; GmateConfig.save(); }));
    ry += 18;
    hits.add(new GlassHitbox(tx, ry, 50, 15, c.lowEndMode ? "ON" : "OFF", null, c.lowEndMode ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.lowEndMode = !c.lowEndMode; GmateConfig.save(); }));
    ry += 18;
    hits.add(new GlassHitbox(tx, ry, 50, 15, c.hidePartnerSignupBanner ? "ON" : "OFF", null, c.hidePartnerSignupBanner ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.hidePartnerSignupBanner = !c.hidePartnerSignupBanner; GmateConfig.save(); }));
    ry += 18;
    hits.add(new GlassHitbox(tx - 16, ry, 66, 15, c.useVanillaMenu ? "VANILLA" : "LOBBY", null, c.useVanillaMenu ? GlassHitbox.Style.ACCENT_CYAN : GlassHitbox.Style.PRIMARY, true, () -> {
      boolean next = !c.useVanillaMenu;
      if (GmateClient.net() instanceof LiveNetworkAdapter lna) lna.saveMenuPreference(next);
      else { c.useVanillaMenu = next; GmateConfig.save(); }
      notice = next ? "Vanilla Menu saved (Press [K] for gMate)" : "gMate Custom Lobby saved";
    }));
    ry += 18;
    int sx = px + pw - 168;
    hits.add(new GlassHitbox(sx, ry, 36, 15, c.soundUiClick ? "UI:ON" : "UI:OFF", c.soundUiClick ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.soundUiClick = !c.soundUiClick; GmateConfig.save(); GmateSounds.playUiClick(); }));
    hits.add(new GlassHitbox(sx + 39, ry, 38, 15, c.soundFriendAlert ? "FRD:ON" : "FRD:OFF", c.soundFriendAlert ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.soundFriendAlert = !c.soundFriendAlert; GmateConfig.save(); GmateSounds.playFriendAlert(); }));
    hits.add(new GlassHitbox(sx + 80, ry, 36, 15, c.soundDmAlert ? "DM:ON" : "DM:OFF", c.soundDmAlert ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.soundDmAlert = !c.soundDmAlert; GmateConfig.save(); GmateSounds.playDmAlert(); }));
    hits.add(new GlassHitbox(sx + 119, ry, 38, 15, c.soundSquadAlert ? "SQD:ON" : "SQD:OFF", c.soundSquadAlert ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.soundSquadAlert = !c.soundSquadAlert; GmateConfig.save(); GmateSounds.playSquadAlert(); }));

    hits.add(new GlassHitbox(px + pw - 66, py + 154, 52, 17, "Send", "icons/icon_check.png", GlassHitbox.Style.PRIMARY, true, () -> {
      String txt = feedbackBox != null ? feedbackBox.getValue().trim() : "";
      if (txt.length() < 4) { notice = "Enter at least 4 characters"; return; }
      GmateClient.net().sendFeedback("SUGGESTION", txt); feedbackBox.setValue(""); notice = "Sent to Dev Portal!";
    }));
    String upLabel = AutoUpdaterService.updateAvailable ? ("Download v" + AutoUpdaterService.latestVersion) : "Check Update";
    hits.add(new GlassHitbox(px + pw - 96, py + 178, 82, 17, upLabel, AutoUpdaterService.updateAvailable ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.ACCENT_CYAN, !AutoUpdaterService.downloading, () -> {
      if (AutoUpdaterService.updateAvailable) AutoUpdaterService.downloadUpdateAsync(); else AutoUpdaterService.checkAsync("1.0.01");
    }));

    int bw = (pw - 32) / 3, by = py + ph - 25;
    hits.add(new GlassHitbox(px + 10, by, bw, 17, "HUD Layout", GlassHitbox.Style.ACCENT_CYAN, true, () -> minecraft.gui.setScreen(new GmateHudLayoutScreen(this))));
    hits.add(new GlassHitbox(px + 16 + bw, by, bw, 17, "Logout", GlassHitbox.Style.DANGER, true, () -> {
      if (GmateClient.net() instanceof LiveNetworkAdapter lna) lna.logout(null);
    }));
    hits.add(new GlassHitbox(px + 22 + bw * 2, by, bw, 17, "DONE", GlassHitbox.Style.PRIMARY, true, () -> {
      minecraft.gui.setScreen((parent instanceof GmateLobbyScreen && c.useVanillaMenu) ? new TitleScreen() : parent);
    }));
  }

  @Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
    for (GlassHitbox h : hits) if (h.hit(e.x(), e.y())) { h.onClick.run(); return true; }
    return super.mouseClicked(e, dbl);
  }

  @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float dt) {}

  @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
    McUiBridge.drawSunsetBackdrop(g, width, height);
    int pw = Math.min(314, width - 20), ph = 258, px = (width - pw) / 2, py = (height - ph) / 2;
    McUiBridge.drawPanel(g, "panels/panel_settings.png", px, py, pw, ph, true);
    GmateFonts.drawHeadingCentered(g, font, "GMATE SETTINGS", width / 2, py + 9, SunsetGlassTheme.ACCENT_GOLD);

    int ry = py + 31;
    GmateFonts.drawBody(g, font, "Public Friend Stats", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY); ry += 18;
    GmateFonts.drawBody(g, font, "Show SMP Balance in Profile", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY); ry += 18;
    GmateFonts.drawBody(g, font, "Low-End Mode (Static Sunset)", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY); ry += 18;
    GmateFonts.drawBody(g, font, "Hide Partner SMP Button", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY); ry += 18;
    GmateFonts.drawBody(g, font, "Start Menu Style (Cloud Synced)", px + 14, ry, SunsetGlassTheme.ACCENT_GOLD_BRIGHT); ry += 18;
    GmateFonts.drawBody(g, font, "Alert Sounds", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY);

    GmateFonts.drawBody(g, font, "Send Feedback / Suggestion to Dev:", px + 14, py + 142, SunsetGlassTheme.ACCENT_GOLD);
    GmateFonts.drawBodyClipped(g, font, "Mod: " + AutoUpdaterService.updateStatus, px + 14, py + 182, pw - 114, SunsetGlassTheme.TEXT_MUTED);
    if (!notice.isEmpty()) GmateFonts.drawBodyCentered(g, font, notice, width / 2, py + ph - 38, SunsetGlassTheme.STATUS_OK);

    rebuildHits(px, py, pw, ph);
    for (GlassHitbox h : hits) h.draw(g, font, mx, my);
    super.extractRenderState(g, mx, my, dt);
  }
}
