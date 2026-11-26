package live.elitecraft.gmate.ui.panel;

import java.util.List;
import java.util.function.Consumer;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.core.model.*;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.ui.stage.PlayerSkinCache;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class GuildDrawer {
    public enum GuildTab { OVERVIEW, MEMBERS, REQUESTS, SEARCH, CREATE }

    private GuildDrawer() {}

    public static void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                            GmateSessionStore s, GuildTab tab, String searchQuery,
                            boolean createApprovalMode, Runnable onToggleCreateApproval,
                            Runnable onSubmitCreateGuild, Runnable onOpenGuildChat,
                            Consumer<GuildTab> onSwitchTab, List<GlassHitbox> hits, Runnable onClose) {
        McUiBridge.drawPanel(g, "panels/panel_team_roster.png", x, y, w, h, true);

        boolean hasGuild = s.myGuild != null;
        String title = hasGuild ? ("[" + s.myGuild.tag + "] GUILD") : "GUILD HUB";
        GmateFonts.drawHeadingClipped(g, f, title, x + 10, y + 7, w - 42, SunsetGlassTheme.ACCENT_GOLD);
        hits.add(new GlassHitbox(x + w - 21, y + 5, 15, 14, "X", GlassHitbox.Style.DANGER, true, onClose));

        int ty = y + 22;
        if (hasGuild) {
            boolean mgr = s.canManageGuild();
            int cols = mgr ? 4 : 3;
            int tw = (w - 16 - (cols - 1) * 3) / cols;
            int tx = x + 8;
            hits.add(new GlassHitbox(tx, ty, tw, 15, "Info", null,
                tab == GuildTab.OVERVIEW ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false, 0,
                () -> onSwitchTab.accept(GuildTab.OVERVIEW)));
            tx += tw + 3;
            hits.add(new GlassHitbox(tx, ty, tw, 15, "Roster", null,
                tab == GuildTab.MEMBERS ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false, 0,
                () -> onSwitchTab.accept(GuildTab.MEMBERS)));
            tx += tw + 3;
            if (mgr) {
                hits.add(new GlassHitbox(tx, ty, tw, 15, "Req", null,
                    tab == GuildTab.REQUESTS ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false,
                    s.pendingGuildRequestCount(), () -> onSwitchTab.accept(GuildTab.REQUESTS)));
                tx += tw + 3;
            }
            hits.add(new GlassHitbox(tx, ty, tw, 15, "Find", null,
                tab == GuildTab.SEARCH ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false, 0,
                () -> onSwitchTab.accept(GuildTab.SEARCH)));
        } else {
            int tw = (w - 19) / 2;
            hits.add(new GlassHitbox(x + 8, ty, tw, 15, "Search Guilds", null,
                tab == GuildTab.SEARCH ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false, 0,
                () -> onSwitchTab.accept(GuildTab.SEARCH)));
            hits.add(new GlassHitbox(x + 11 + tw, ty, tw, 15, "Create Guild", null,
                tab == GuildTab.CREATE ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false, 0,
                () -> onSwitchTab.accept(GuildTab.CREATE)));
        }

        int cy = ty + 20;
        int ch = h - (cy - y) - 6;

        if (!hasGuild && tab != GuildTab.CREATE) {
            drawSearchTab(g, f, x, cy, w, ch, s, searchQuery, hits);
            return;
        }
        switch (tab) {
            case OVERVIEW -> drawOverview(g, f, x, cy, w, ch, s, onOpenGuildChat, hits);
            case MEMBERS -> drawMembers(g, f, x, cy, w, ch, s, hits);
            case REQUESTS -> drawRequests(g, f, x, cy, w, ch, s, hits);
            case SEARCH -> drawSearchTab(g, f, x, cy, w, ch, s, searchQuery, hits);
            case CREATE -> drawCreateTab(g, f, x, cy, w, ch, createApprovalMode, onToggleCreateApproval, onSubmitCreateGuild, hits);
        }
    }

    private static void drawOverview(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                     GmateSessionStore s, Runnable onOpenGuildChat, List<GlassHitbox> hits) {
        GuildEntry guild = s.myGuild;
        if (guild == null) return;

        g.fill(x + 8, y, x + w - 8, y + 40, SunsetGlassTheme.GLASS_ROW);
        g.fill(x + 8, y, x + 10, y + 40, SunsetGlassTheme.ACCENT_GOLD);
        GmateFonts.drawBodyClipped(g, f, guild.name + "  •  Lv." + guild.level, x + 14, y + 4, w - 28, SunsetGlassTheme.ACCENT_GOLD_BRIGHT);
        GmateFonts.drawBodyClipped(g, f, "\"" + guild.slogan + "\"", x + 14, y + 15, w - 28, SunsetGlassTheme.TEXT_SECONDARY);
        String stats = "Online: " + guild.onlineCount() + "/" + guild.members.size() + " (Max " + guild.maxMembers + ")  •  Glory: " + guild.glory;
        GmateFonts.drawBodyClipped(g, f, stats, x + 14, y + 27, w - 28, SunsetGlassTheme.STATUS_OK);

        // Guild Voice Room Card
        int vy = y + 45;
        boolean inGuildVc = s.activeVoiceChannel == VoiceChannel.GUILD;
        int vcCount = 0;
        for (GuildMember m : guild.members) if (m.inGuildVc) vcCount++;
        g.fill(x + 8, vy, x + w - 8, vy + 28, inGuildVc ? 0xCC0D2E44 : SunsetGlassTheme.GLASS_ROW);
        g.fill(x + 8, vy + 27, x + w - 8, vy + 28, inGuildVc ? SunsetGlassTheme.ACCENT_CYAN : 0x33FFFFFF);
        GmateFonts.drawBody(g, f, "Guild VC Room (" + vcCount + " live)", x + 14, vy + 4, SunsetGlassTheme.ACCENT_CYAN);
        GmateFonts.drawBody(g, f, inGuildVc ? "Connected • Speak with Guild" : "Tap to switch from " + s.activeVoiceChannel.label,
            x + 14, vy + 15, SunsetGlassTheme.TEXT_MUTED);

        hits.add(new GlassHitbox(x + w - 68, vy + 6, 56, 16, inGuildVc ? "Team VC" : "Join VC",
            inGuildVc ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.ACCENT_CYAN, true, () ->
                GmateClient.net().switchVoiceChannel(inGuildVc ? VoiceChannel.TEAM : VoiceChannel.GUILD)));

        // Action Buttons Row
        int by = y + h - 42;
        int hw = (w - 20) / 2;
        hits.add(new GlassHitbox(x + 8, by, hw, 17, "Guild Chat", GlassHitbox.Style.PRIMARY, true, onOpenGuildChat));
        if (s.canManageGuild()) {
            hits.add(new GlassHitbox(x + 12 + hw, by, hw, 17, guild.approvalRequired ? "Join: Approval" : "Join: Open",
                GlassHitbox.Style.SECONDARY, true, () -> GmateClient.net().toggleGuildApprovalMode()));
        } else {
            GmateFonts.drawBody(g, f, guild.approvalRequired ? "Approval Guild" : "Open Guild", x + 16 + hw, by + 5, SunsetGlassTheme.TEXT_MUTED);
        }

        hits.add(new GlassHitbox(x + 8, y + h - 21, w - 16, 17, "Leave Guild", GlassHitbox.Style.DANGER, true,
            () -> GmateClient.net().leaveGuild()));
    }

    private static void drawMembers(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                    GmateSessionStore s, List<GlassHitbox> hits) {
        GuildEntry guild = s.myGuild;
        if (guild == null) return;
        GuildRole myRole = s.myGuildRole();
        int ry = y;
        for (GuildMember m : guild.members) {
            if (ry + 25 > y + h) break;
            boolean isSelf = m.username.equalsIgnoreCase(s.username);
            g.fill(x + 8, ry, x + w - 8, ry + 23, isSelf ? SunsetGlassTheme.GLASS_ROW_SEL : SunsetGlassTheme.GLASS_ROW);

            Identifier face = PlayerSkinCache.getFace(m.username);
            if (face != null) g.blit(RenderPipelines.GUI_TEXTURED, face, x + 11, ry + 4, 0.0f, 0.0f, 15, 15, 15, 15);
            g.fill(x + 24, ry + 15, x + 28, ry + 19, m.presence.color);

            String vcTag = m.inGuildVc ? " [VC]" : "";
            GmateFonts.drawBodyClipped(g, f, m.username + vcTag, x + 31, ry + 2, Math.max(30, w - 110), SunsetGlassTheme.TEXT_PRIMARY);
            GmateFonts.drawBodyClipped(g, f, m.role.label + " • " + m.weeklyGlory + "g", x + 31, ry + 12, Math.max(30, w - 110), m.role.color);

            if (!isSelf) {
                String mn = m.username;
                int rx = x + w - 10;
                if (myRole != null && myRole.rank > m.role.rank) {
                    rx -= 17;
                    hits.add(new GlassHitbox(rx, ry + 4, 16, 15, "X", GlassHitbox.Style.DANGER, true,
                        () -> GmateClient.net().kickGuildMember(mn)));
                    if (myRole == GuildRole.LEADER && m.role.rank > GuildRole.MEMBER.rank) {
                        rx -= 18;
                        hits.add(new GlassHitbox(rx, ry + 4, 16, 15, "▼", GlassHitbox.Style.SECONDARY, true,
                            () -> GmateClient.net().demoteGuildMember(mn)));
                    }
                    if ((m.role == GuildRole.MEMBER && myRole.rank >= GuildRole.OFFICER.rank)
                        || (m.role == GuildRole.OFFICER && myRole == GuildRole.LEADER)) {
                        rx -= 18;
                        hits.add(new GlassHitbox(rx, ry + 4, 16, 15, "▲", GlassHitbox.Style.SUCCESS, true,
                            () -> GmateClient.net().promoteGuildMember(mn)));
                    }
                    if (myRole == GuildRole.LEADER && m.role == GuildRole.ACTING_LEADER) {
                        rx -= 18;
                        hits.add(new GlassHitbox(rx, ry + 4, 16, 15, "★", GlassHitbox.Style.PRIMARY, true,
                            () -> GmateClient.net().transferGuildLeadership(mn)));
                    }
                }
                if (m.presence != PresenceState.OFFLINE) {
                    rx -= 19;
                    hits.add(new GlassHitbox(rx, ry + 4, 17, 15, "+", GlassHitbox.Style.PRIMARY, true,
                        () -> GmateClient.net().inviteFriend(mn)));
                }
            }
            ry += 26;
        }
    }

    private static void drawRequests(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                     GmateSessionStore s, List<GlassHitbox> hits) {
        GuildEntry guild = s.myGuild;
        if (guild == null || guild.joinRequests.isEmpty()) {
            GmateFonts.drawBody(g, f, "No pending guild join requests.", x + 10, y + 10, SunsetGlassTheme.TEXT_MUTED);
            return;
        }
        int ry = y;
        for (GuildJoinRequest req : guild.joinRequests) {
            if (ry + 28 > y + h) break;
            g.fill(x + 8, ry, x + w - 8, ry + 26, SunsetGlassTheme.GLASS_ROW);
            Identifier face = PlayerSkinCache.getFace(req.username);
            if (face != null) g.blit(RenderPipelines.GUI_TEXTURED, face, x + 11, ry + 5, 0.0f, 0.0f, 16, 16, 16, 16);

            GmateFonts.drawBodyClipped(g, f, req.username + " (" + req.playtimeHours + "h • " + req.smpKills + "K)",
                x + 31, ry + 3, Math.max(30, w - 90), SunsetGlassTheme.TEXT_PRIMARY);
            GmateFonts.drawBodyClipped(g, f, req.note, x + 31, ry + 14, Math.max(30, w - 90), SunsetGlassTheme.TEXT_MUTED);

            String id = req.id;
            hits.add(new GlassHitbox(x + w - 54, ry + 5, 22, 15, "✓", GlassHitbox.Style.SUCCESS, true,
                () -> GmateClient.net().approveGuildJoinRequest(id)));
            hits.add(new GlassHitbox(x + w - 29, ry + 5, 19, 15, "X", GlassHitbox.Style.DANGER, true,
                () -> GmateClient.net().rejectGuildJoinRequest(id)));
            ry += 29;
        }
    }

    private static void drawSearchTab(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                      GmateSessionStore s, String query, List<GlassHitbox> hits) {
        // EditBox for Guild Search is placed at (x + 8, y, w - 16, 15) by GmateLobbyScreen
        int ry = y + 20;
        List<GuildEntry> results = GmateClient.net().searchGuilds(query);
        if (results.isEmpty()) {
            GmateFonts.drawBody(g, f, "No matching guilds found.", x + 10, ry + 6, SunsetGlassTheme.TEXT_MUTED);
            return;
        }
        for (GuildEntry ge : results) {
            if (ry + 28 > y + h) break;
            boolean isMine = s.myGuild != null && s.myGuild.id.equals(ge.id);
            boolean sent = s.sentGuildJoinRequests.contains(ge.id);
            g.fill(x + 8, ry, x + w - 8, ry + 26, isMine ? SunsetGlassTheme.GLASS_ROW_SEL : SunsetGlassTheme.GLASS_ROW);
            GmateFonts.drawBodyClipped(g, f, "[" + ge.tag + "] " + ge.name + " Lv." + ge.level,
                x + 12, ry + 3, Math.max(36, w - 76), SunsetGlassTheme.ACCENT_GOLD_BRIGHT);
            String sub = ge.members.size() + "/" + ge.maxMembers + " • " + (ge.approvalRequired ? "Approval" : "Open");
            GmateFonts.drawBodyClipped(g, f, sub, x + 12, ry + 14, Math.max(36, w - 76), SunsetGlassTheme.TEXT_MUTED);

            String gid = ge.id;
            if (isMine) {
                GmateFonts.drawBody(g, f, "JOINED", x + w - 48, ry + 8, SunsetGlassTheme.STATUS_OK);
            } else if (sent) {
                GmateFonts.drawBody(g, f, "SENT", x + w - 40, ry + 8, SunsetGlassTheme.STATUS_WARN);
            } else {
                hits.add(new GlassHitbox(x + w - 54, ry + 5, 44, 16, ge.approvalRequired ? "Apply" : "Join",
                    GlassHitbox.Style.PRIMARY, s.myGuild == null, () -> GmateClient.net().requestJoinGuild(gid)));
            }
            ry += 29;
        }
    }

    private static void drawCreateTab(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                      boolean approvalMode, Runnable onToggleApproval,
                                      Runnable onSubmit, List<GlassHitbox> hits) {
        // Labels for Name / Tag / Slogan EditBoxes positioned by GmateLobbyScreen
        GmateFonts.drawBody(g, f, "Guild Name & Tag (2-5 chars):", x + 10, y + 1, SunsetGlassTheme.TEXT_SECONDARY);
        GmateFonts.drawBody(g, f, "Guild Slogan:", x + 10, y + 32, SunsetGlassTheme.TEXT_SECONDARY);

        int ay = y + 63;
        hits.add(new GlassHitbox(x + 8, ay, w - 16, 16,
            approvalMode ? "Join Mode: Approval Required" : "Join Mode: Open Auto-Join",
            GlassHitbox.Style.SECONDARY, true, onToggleApproval));

        hits.add(new GlassHitbox(x + 8, y + h - 22, w - 16, 18, "CREATE GUILD", null,
            GlassHitbox.Style.PRIMARY, true, true, 0, onSubmit));
    }
}
