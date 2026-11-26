package live.elitecraft.gmate.ui.screen;

import java.util.*;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.ui.panel.GlassHitbox;
import live.elitecraft.gmate.ui.theme.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class GmateHudLayoutScreen extends Screen {
    private final Screen parent;
    private final List<GlassHitbox> hits = new ArrayList<>();
    private int moving = 0; // 0=none, 1=teamHud, 2=chatHud

    public GmateHudLayoutScreen(Screen parent) {
        super(Component.literal("HUD Layout"));
        this.parent = parent;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (moving != 0) { moving = 0; GmateConfig.save(); return true; }
        for (GlassHitbox h : hits) if (h.hit(e.x(), e.y())) { h.onClick.run(); return true; }
        return super.mouseClicked(e, dbl);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float dt) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        GmateConfig c = GmateConfig.get();
        if (moving == 1) { c.teamHudX = Math.max(4, Math.min(width - 90, mx - 40)); c.teamHudY = Math.max(4, Math.min(height - 40, my - 10)); }
        else if (moving == 2) { c.chatHudX = Math.max(4, Math.min(width - 110, mx - 50)); c.chatHudY = Math.max(4, Math.min(height - 40, my - 10)); }

        hits.clear();
        // Live preview boxes (click Move or click box to reposition)
        int tw = Math.round(118 * c.teamHudScale), th = Math.round(46 * c.teamHudScale);
        int tA = ((int)(c.teamHudOpacity * 255) & 0xFF) << 24;
        g.fill(c.teamHudX, c.teamHudY, c.teamHudX + tw, c.teamHudY + th, tA | 0x0B0E16);
        g.fill(c.teamHudX, c.teamHudY, c.teamHudX + tw, c.teamHudY + 1, moving == 1 ? 0xFF4ADE80 : SunsetGlassTheme.ACCENT_GOLD);
        GmateFonts.drawBody(g, font, "TEAM HUD (HP)", c.teamHudX + 5, c.teamHudY + 5, SunsetGlassTheme.ACCENT_GOLD);
        g.fill(c.teamHudX + 5, c.teamHudY + 18, c.teamHudX + tw - 8, c.teamHudY + 23, 0xFF22C55E);
        hits.add(new GlassHitbox(c.teamHudX, c.teamHudY, tw, th, "", GlassHitbox.Style.GHOST, true, () -> moving = 1));

        int cw = Math.round(148 * c.chatHudScale), ch = Math.round(52 * c.chatHudScale);
        int cA = ((int)(c.chatHudOpacity * 255) & 0xFF) << 24;
        g.fill(c.chatHudX, c.chatHudY, c.chatHudX + cw, c.chatHudY + ch, cA | 0x0B0E16);
        g.fill(c.chatHudX, c.chatHudY, c.chatHudX + cw, c.chatHudY + 1, moving == 2 ? 0xFF4ADE80 : 0xFF38BDF8);
        GmateFonts.drawBody(g, font, "[WC] Mini Chat HUD", c.chatHudX + 5, c.chatHudY + 5, 0xFF38BDF8);
        GmateFonts.drawBody(g, font, "[TC] Squad msg...", c.chatHudX + 5, c.chatHudY + 17, 0xFF4ADE80);
        hits.add(new GlassHitbox(c.chatHudX, c.chatHudY, cw, ch, "", GlassHitbox.Style.GHOST, true, () -> moving = 2));

        // Bottom control bar (Solid Obsidian)
        int bw = Math.min(310, width - 16), bh = 86, bx = (width - bw) / 2, by = height - bh - 8;
        g.fill(bx, by, bx + bw, by + bh, 0xFF0B0E16);
        g.fill(bx, by, bx + bw, by + 1, SunsetGlassTheme.ACCENT_GOLD);
        String hint = moving != 0 ? "Move cursor & tap anywhere to place" : "Tap any HUD box to move it";
        GmateFonts.drawBodyCentered(g, font, hint, width / 2, by + 6, SunsetGlassTheme.ACCENT_GOLD);

        // Row 1: Team HUD controls
        GmateFonts.drawBody(g, font, "Team:", bx + 8, by + 23, SunsetGlassTheme.TEXT_PRIMARY);
        hits.add(new GlassHitbox(bx + 46, by + 19, 36, 15, c.showTeamHud ? "ON" : "OFF",
            c.showTeamHud ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.DANGER, true, () -> { c.showTeamHud = !c.showTeamHud; GmateConfig.save(); }));
        hits.add(new GlassHitbox(bx + 86, by + 19, 52, 15, "Sz:" + Math.round(c.teamHudScale * 100) + "%",
            GlassHitbox.Style.SECONDARY, true, () -> { c.teamHudScale = c.teamHudScale >= 1.35f ? 0.8f : c.teamHudScale + 0.15f; GmateConfig.save(); }));
        hits.add(new GlassHitbox(bx + 142, by + 19, 58, 15, "Op:" + Math.round(c.teamHudOpacity * 100) + "%",
            GlassHitbox.Style.SECONDARY, true, () -> { c.teamHudOpacity = c.teamHudOpacity >= 0.95f ? 0.35f : c.teamHudOpacity + 0.2f; GmateConfig.save(); }));
        hits.add(new GlassHitbox(bx + 204, by + 19, 44, 15, "Move", GlassHitbox.Style.ACCENT_CYAN, true, () -> moving = 1));

        // Row 2: Chat HUD controls
        GmateFonts.drawBody(g, font, "Chat:", bx + 8, by + 43, SunsetGlassTheme.TEXT_PRIMARY);
        hits.add(new GlassHitbox(bx + 46, by + 39, 36, 15, c.showSideChatHud ? "ON" : "OFF",
            c.showSideChatHud ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.DANGER, true, () -> { c.showSideChatHud = !c.showSideChatHud; GmateConfig.save(); }));
        hits.add(new GlassHitbox(bx + 86, by + 39, 52, 15, "Sz:" + Math.round(c.chatHudScale * 100) + "%",
            GlassHitbox.Style.SECONDARY, true, () -> { c.chatHudScale = c.chatHudScale >= 1.35f ? 0.8f : c.chatHudScale + 0.15f; GmateConfig.save(); }));
        hits.add(new GlassHitbox(bx + 142, by + 39, 58, 15, "Op:" + Math.round(c.chatHudOpacity * 100) + "%",
            GlassHitbox.Style.SECONDARY, true, () -> { c.chatHudOpacity = c.chatHudOpacity >= 0.95f ? 0.35f : c.chatHudOpacity + 0.2f; GmateConfig.save(); }));
        hits.add(new GlassHitbox(bx + 204, by + 39, 44, 15, "Move", GlassHitbox.Style.ACCENT_CYAN, true, () -> moving = 2));

        hits.add(new GlassHitbox(bx + bw - 54, by + 63, 46, 16, "Done", GlassHitbox.Style.PRIMARY, true, () -> {
            GmateConfig.save(); minecraft.gui.setScreen(parent);
        }));
        hits.add(new GlassHitbox(bx + 8, by + 63, 58, 16, "Reset", GlassHitbox.Style.SECONDARY, true, () -> {
            c.teamHudX = 8; c.teamHudY = 48; c.teamHudScale = 1f; c.teamHudOpacity = 0.78f;
            c.chatHudX = 8; c.chatHudY = 120; c.chatHudScale = 1f; c.chatHudOpacity = 0.78f;
            GmateConfig.save();
        }));

        for (GlassHitbox h : hits) h.draw(g, font, mx, my);
        super.extractRenderState(g, mx, my, dt);
    }
}
