package live.elitecraft.gmate.ui.screen;

import java.util.ArrayList;
import java.util.List;
import live.elitecraft.gmate.bridge.GmateTextureLoader;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.updater.AutoUpdaterService;
import live.elitecraft.gmate.ui.panel.GlassHitbox;
import live.elitecraft.gmate.ui.theme.GmateAssets;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class GmateSettingsScreen extends Screen {
    private final Screen parent;
    private final List<GlassHitbox> hits = new ArrayList<>();
    private EditBox feedbackBox;
    private String notice = "";

    public GmateSettingsScreen(Screen parent) {
        super(Component.literal("gMate Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int pw = Math.min(310, width - 24);
        int ph = 252;
        int px = (width - pw) / 2;
        int py = (height - ph) / 2;
        feedbackBox = new EditBox(font, px + 14, py + 148, pw - 86, 18, Component.literal("Suggestion or bug..."));
        feedbackBox.setMaxLength(300);
        feedbackBox.setHint(Component.literal("Type suggestion / bug..."));
        addRenderableWidget(feedbackBox);
    }

    private void rebuildHits(int px, int py, int pw, int ph) {
        hits.clear();
        GmateConfig c = GmateConfig.get();
        int tx = px + pw - 56;
        int ry = py + 34;

        hits.add(new GlassHitbox(tx, ry, 44, 16, c.publicStatsEnabled ? "ON" : "OFF",
            c.publicStatsEnabled ? GmateAssets.toggleOn() : GmateAssets.toggleOff(),
            c.publicStatsEnabled ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> {
                c.publicStatsEnabled = !c.publicStatsEnabled; GmateConfig.save();
            }));
        ry += 20;
        hits.add(new GlassHitbox(tx, ry, 44, 16, c.showMoneyInStats ? "ON" : "OFF",
            c.showMoneyInStats ? GmateAssets.toggleOn() : GmateAssets.toggleOff(),
            c.showMoneyInStats ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> {
                c.showMoneyInStats = !c.showMoneyInStats; GmateConfig.save();
            }));
        ry += 20;
        hits.add(new GlassHitbox(tx, ry, 44, 16, c.lowEndMode ? "ON" : "OFF",
            c.lowEndMode ? GmateAssets.toggleOn() : GmateAssets.toggleOff(),
            c.lowEndMode ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> {
                c.lowEndMode = !c.lowEndMode; GmateConfig.save();
            }));
        ry += 20;
        hits.add(new GlassHitbox(tx, ry, 44, 16, c.hidePartnerSignupBanner ? "ON" : "OFF",
            c.hidePartnerSignupBanner ? GmateAssets.toggleOn() : GmateAssets.toggleOff(),
            c.hidePartnerSignupBanner ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> {
                c.hidePartnerSignupBanner = !c.hidePartnerSignupBanner; GmateConfig.save();
            }));
        ry += 20;
        int sx = px + pw - 168;
        hits.add(new GlassHitbox(sx, ry, 36, 15, c.soundUiClick ? "UI:ON" : "UI:OFF", c.soundUiClick ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.soundUiClick = !c.soundUiClick; GmateConfig.save(); live.elitecraft.gmate.ui.theme.GmateSounds.playUiClick(); }));
        hits.add(new GlassHitbox(sx + 39, ry, 38, 15, c.soundFriendAlert ? "FRD:ON" : "FRD:OFF", c.soundFriendAlert ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.soundFriendAlert = !c.soundFriendAlert; GmateConfig.save(); live.elitecraft.gmate.ui.theme.GmateSounds.playFriendAlert(); }));
        hits.add(new GlassHitbox(sx + 80, ry, 36, 15, c.soundDmAlert ? "DM:ON" : "DM:OFF", c.soundDmAlert ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.soundDmAlert = !c.soundDmAlert; GmateConfig.save(); live.elitecraft.gmate.ui.theme.GmateSounds.playDmAlert(); }));
        hits.add(new GlassHitbox(sx + 119, ry, 38, 15, c.soundSquadAlert ? "SQD:ON" : "SQD:OFF", c.soundSquadAlert ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> { c.soundSquadAlert = !c.soundSquadAlert; GmateConfig.save(); live.elitecraft.gmate.ui.theme.GmateSounds.playSquadAlert(); }));

        hits.add(new GlassHitbox(px + pw - 66, py + 148, 52, 18, "Send", "icons/icon_check.png",
            GlassHitbox.Style.PRIMARY, true, () -> {
                String txt = feedbackBox != null ? feedbackBox.getValue().trim() : "";
                if (txt.length() < 4) {
                    notice = "Enter at least 4 characters";
                    return;
                }
                GmateClient.net().sendFeedback("SUGGESTION", txt);
                feedbackBox.setValue("");
                notice = "Sent to Dev Portal!";
            }));

        String upLabel = AutoUpdaterService.updateAvailable ? ("Download v" + AutoUpdaterService.latestVersion) : "Check Update";
        hits.add(new GlassHitbox(px + pw - 96, py + 174, 82, 18, upLabel,
            AutoUpdaterService.updateAvailable ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.ACCENT_CYAN,
            !AutoUpdaterService.downloading, () -> {
                if (AutoUpdaterService.updateAvailable) AutoUpdaterService.downloadUpdateAsync();
                else AutoUpdaterService.checkAsync("1.0.0");
            }));

        int bw = (pw - 28) / 2;
        int by = py + ph - 26;
        hits.add(new GlassHitbox(px + 10, by, bw, 18, "HUD Layout", "icons/icon_settings.png", GlassHitbox.Style.ACCENT_CYAN, true, () -> minecraft.gui.setScreen(new GmateHudLayoutScreen(this))));
        hits.add(new GlassHitbox(px + 18 + bw, by, bw, 18, "DONE", "icons/icon_check.png",
            GlassHitbox.Style.PRIMARY, true, true, 0, () -> minecraft.gui.setScreen(parent)));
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
        int pw = Math.min(310, width - 24);
        int ph = 252;
        int px = (width - pw) / 2;
        int py = (height - ph) / 2;

        McUiBridge.drawPanel(g, "panels/panel_settings.png", px, py, pw, ph, true);
        GmateFonts.drawHeadingCentered(g, font, "GMATE SETTINGS", width / 2, py + 10, SunsetGlassTheme.ACCENT_GOLD);

        int ry = py + 38;
        GmateFonts.drawBody(g, font, "Public Friend Stats", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY); ry += 20;
        GmateFonts.drawBody(g, font, "Show SMP Balance in Profile", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY); ry += 20;
        GmateFonts.drawBody(g, font, "Low-End Mode (Static Sunset)", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY); ry += 20;
        GmateFonts.drawBody(g, font, "Hide Partner SMP Button", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY); ry += 20; GmateFonts.drawBody(g, font, "Alert Sounds", px + 14, ry, SunsetGlassTheme.TEXT_PRIMARY);

        GmateFonts.drawBody(g, font, "Send Feedback / Suggestion to Dev:", px + 14, py + 135, SunsetGlassTheme.ACCENT_GOLD);

        GmateFonts.drawBodyClipped(g, font, "Mod: " + AutoUpdaterService.updateStatus, px + 14, py + 179, pw - 114, SunsetGlassTheme.TEXT_MUTED);
        if (!notice.isEmpty()) {
            GmateFonts.drawBodyCentered(g, font, notice, width / 2, py + ph - 40, SunsetGlassTheme.STATUS_OK);
        }
        rebuildHits(px, py, pw, ph);
        for (GlassHitbox h : hits) h.draw(g, font, mx, my);
        // Extra footer removed
        GmateFonts.drawBodyCentered(g, font, "Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.", width / 2, py + ph + 18, SunsetGlassTheme.TEXT_MUTED);
        super.extractRenderState(g, mx, my, dt);
    }
}
