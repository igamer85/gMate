package live.elitecraft.gmate.ui.panel;

import java.util.List;
import java.util.function.Consumer;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.core.model.*;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.ui.stage.PlayerSkinCache;
import live.elitecraft.gmate.ui.theme.GmateAssets;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class SquadAndChatDrawers {
    private static String selectedChatUser = null;
    private static String selectedChatTag = "";
    public enum ChatTab { WORLD, TEAM, GUILD, DM }

    private SquadAndChatDrawers() {}

    public static void drawSquadPanel(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                      GmateSessionStore s, List<GlassHitbox> hits, Runnable onClose) {
        McUiBridge.drawPanel(g, "panels/panel_team_roster.png", x, y, w, h, true);
        GmateFonts.drawHeading(g, f, s.isInSquad() ? ("SQUAD " + s.squad.size() + "/4") : "SQUAD ROOM",
            x + 10, y + 7, SunsetGlassTheme.ACCENT_GOLD);
        hits.add(new GlassHitbox(x + w - 21, y + 5, 15, 14, "X", GlassHitbox.Style.DANGER, true, onClose));

        int ry = y + 23, vw = (w - 22) / 3;
        hits.add(new GlassHitbox(x + 8, ry, vw, 15, "Team VC",
            s.activeVoiceChannel == VoiceChannel.TEAM ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.TAB, true,
            () -> GmateClient.net().switchVoiceChannel(VoiceChannel.TEAM)));
        hits.add(new GlassHitbox(x + 11 + vw, ry, vw, 15, "Guild VC",
            s.activeVoiceChannel == VoiceChannel.GUILD ? GlassHitbox.Style.ACCENT_CYAN : GlassHitbox.Style.TAB,
            s.myGuild != null, () -> GmateClient.net().switchVoiceChannel(VoiceChannel.GUILD)));
        hits.add(new GlassHitbox(x + 14 + vw * 2, ry, vw, 15, "VC Off",
            s.activeVoiceChannel == VoiceChannel.OFF ? GlassHitbox.Style.DANGER : GlassHitbox.Style.TAB, true,
            () -> GmateClient.net().switchVoiceChannel(VoiceChannel.OFF)));
        ry += 20;

        if (s.isInSquad() && s.isLeader()) {
            g.fill(x + 8, ry, x + w - 8, ry + 18, SunsetGlassTheme.GLASS_ROW);
            GmateFonts.drawBody(g, f, s.leaderCodeVisible ? ("CODE: " + s.roomCode) : "CODE: •••••••",
                x + 12, ry + 5, s.leaderCodeVisible ? SunsetGlassTheme.ACCENT_GOLD : SunsetGlassTheme.TEXT_MUTED);
            hits.add(new GlassHitbox(x + w - 52, ry + 2, 18, 14, "",
                s.leaderCodeVisible ? GmateAssets.iconEyeHide() : GmateAssets.iconEyeShow(),
                GlassHitbox.Style.SECONDARY, true, () -> GmateClient.net().toggleLeaderCodeVisibility()));
            hits.add(new GlassHitbox(x + w - 31, ry + 2, 21, 14, "Cp", GlassHitbox.Style.SECONDARY,
                s.leaderCodeVisible, () -> {
                    Minecraft.getInstance().keyboardHandler.setClipboard(s.roomCode);
                    s.statusBanner = "Copied squad code";
                }));
            ry += 22;
        }

        if (!s.isInSquad()) {
            GmateFonts.drawBody(g, f, "Create a squad or accept an invite.", x + 10, ry + 4, SunsetGlassTheme.TEXT_MUTED);
            ry += 18;
            for (SquadInvite inv : s.squadInvites) {
                if (ry + 25 > y + h - 28) break;
                g.fill(x + 8, ry, x + w - 8, ry + 23, SunsetGlassTheme.GLASS_ROW_SEL);
                GmateFonts.drawBodyClipped(g, f, inv.fromUsername + " invited you", x + 12, ry + 3, w - 76, SunsetGlassTheme.ACCENT_GOLD_BRIGHT);
                GmateFonts.drawBodyClipped(g, f, inv.serverName + " (" + inv.currentSize + "/4)", x + 12, ry + 13, w - 76, SunsetGlassTheme.TEXT_MUTED);
                String iid = inv.id;
                hits.add(new GlassHitbox(x + w - 54, ry + 4, 22, 15, "✓", GlassHitbox.Style.SUCCESS, true,
                    () -> GmateClient.net().acceptSquadInvite(iid)));
                hits.add(new GlassHitbox(x + w - 29, ry + 4, 19, 15, "X", GlassHitbox.Style.DANGER, true,
                    () -> GmateClient.net().declineSquadInvite(iid)));
                ry += 26;
            }
            hits.add(new GlassHitbox(x + 8, y + h - 24, w - 16, 18, "CREATE SQUAD", null,
                GlassHitbox.Style.PRIMARY, true, true, 0, () -> GmateClient.net().createSquad()));
            return;
        }

        for (SquadMember m : s.squad) {
            if (ry + 24 > y + h - 26) break;
            g.fill(x + 8, ry, x + w - 8, ry + 22, SunsetGlassTheme.GLASS_ROW);
            Identifier face = PlayerSkinCache.getFace(m.username);
            if (face != null) g.blit(RenderPipelines.GUI_TEXTURED, face, x + 11, ry + 3, 0.0f, 0.0f, 16, 16, 16, 16);

            int nx = x + 31;
            if (m.leader && McUiBridge.drawIcon(g, GmateAssets.iconCrown(), nx, ry + 5, 10)) nx += 12;
            String pfx = m.guildTag.isEmpty() ? "" : ("[" + m.guildTag + "] ");
            GmateFonts.drawBodyClipped(g, f, pfx + m.username + (m.onWeb ? " [W]" : ""), nx, ry + 2, Math.max(24, w - 92), SunsetGlassTheme.TEXT_PRIMARY);
            GmateFonts.drawBody(g, f, m.leader ? "Leader" : (m.ready ? "Ready" : "Waiting"), x + 31, ry + 12,
                m.leader ? SunsetGlassTheme.ACCENT_GOLD : (m.ready ? SunsetGlassTheme.STATUS_OK : SunsetGlassTheme.STATUS_WARN));

            boolean muted = m.username.equalsIgnoreCase(s.username) ? s.selfMuted : m.voiceMuted;
            String mn = m.username;
            int rx = x + w - 10;
            if (s.isLeader() && !m.username.equalsIgnoreCase(s.username)) {
                rx -= 17;
                hits.add(new GlassHitbox(rx, ry + 4, 16, 14, "X", GlassHitbox.Style.DANGER, true,
                    () -> GmateClient.net().kickFromSquad(mn)));
            }
            rx -= 20;
            hits.add(new GlassHitbox(rx, ry + 4, 18, 14, "",
                muted ? "icons/icon_mic_off.png" : "icons/icon_mic_on.png",
                muted ? GlassHitbox.Style.DANGER : GlassHitbox.Style.SECONDARY, true,
                () -> GmateClient.net().toggleMemberMute(mn)));
            ry += 25;
        }
        hits.add(new GlassHitbox(x + 8, y + h - 23, w - 16, 17, "Leave Squad",
            GlassHitbox.Style.DANGER, true, () -> GmateClient.net().leaveSquad()));
    }

    public static void drawMiniChatStrip(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                         GmateSessionStore s, ChatTab activeTab) {
        s.purgeExpiredMessages();
        McUiBridge.drawPanel(g, "panels/panel_chat.png", x, y, w, h, false);
        String label = switch (activeTab) {
            case TEAM -> "TEAM CHAT (Squad)";
            case GUILD -> s.myGuild != null ? ("[" + s.myGuild.tag + "] GUILD") : "GUILD CHAT";
            case DM -> (s.activeDmPeer != null && !s.activeDmPeer.isBlank()) ? ("DM: " + s.activeDmPeer + "") : "DM";
            default -> "WORLD CHAT (5m)";
        };
        GmateFonts.drawBody(g, f, label, x + 8, y + 4, SunsetGlassTheme.ACCENT_GOLD);

        List<ChatMessage> list = resolveChatList(s, activeTab);
        int cy = y + 15;
        if (list.isEmpty()) {
            GmateFonts.drawBody(g, f, "Tap to open chat...", x + 8, cy, SunsetGlassTheme.TEXT_MUTED);
            return;
        }
        for (int i = Math.max(0, list.size() - 2); i < list.size(); i++) {
            ChatMessage m = list.get(i);
            String tag = (!m.system && !m.guildTag.isEmpty()) ? ("[" + m.guildTag + "] ") : "";
            GmateFonts.drawBodyClipped(g, f, (m.system ? "" : tag + m.sender + ": ") + m.text, x + 8, cy, w - 16,
                m.system ? SunsetGlassTheme.STATUS_WARN : SunsetGlassTheme.TEXT_PRIMARY);
            cy += 10;
        }
    }

    public static void drawExpandedChat(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                        GmateSessionStore s, ChatTab activeTab,
                                        Consumer<ChatTab> onSwitchTab, List<GlassHitbox> hits, Runnable onClose) {
        s.purgeExpiredMessages();
        McUiBridge.drawPanel(g, "panels/panel_chat.png", x, y, w, h, true);

        int tw = Math.max(36, (w - 38) / 4);
        int tx = x + 7;
        hits.add(new GlassHitbox(tx, y + 5, tw, 15, "World",
            activeTab == ChatTab.WORLD ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true,
            () -> onSwitchTab.accept(ChatTab.WORLD)));
        tx += tw + 2;
        hits.add(new GlassHitbox(tx, y + 5, tw, 15, "Team",
            activeTab == ChatTab.TEAM ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.TAB, s.isInSquad(),
            () -> onSwitchTab.accept(ChatTab.TEAM)));
        tx += tw + 2;
        hits.add(new GlassHitbox(tx, y + 5, tw, 15, "Guild",
            activeTab == ChatTab.GUILD ? GlassHitbox.Style.ACCENT_CYAN : GlassHitbox.Style.TAB, s.myGuild != null,
            () -> onSwitchTab.accept(ChatTab.GUILD)));
        tx += tw + 2;
        boolean hasDm = s.activeDmPeer != null && !s.activeDmPeer.isBlank();
        hits.add(new GlassHitbox(tx, y + 5, Math.max(30, x + w - 24 - tx), 15, hasDm ? "DM" : "DM",
            activeTab == ChatTab.DM ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, hasDm,
            () -> onSwitchTab.accept(ChatTab.DM)));
        hits.add(new GlassHitbox(x + w - 21, y + 5, 15, 15, "X", GlassHitbox.Style.DANGER, true, onClose));

        List<ChatMessage> msgs = resolveChatList(s, activeTab);
        int cy = y + 25, maxLines = Math.max(2, (h - 50) / 11);
        if (msgs.isEmpty()) {
            String empty = switch (activeTab) {
                case TEAM -> "Team Chat is live for your current squad.";
                case GUILD -> "Say hi to your guild (7d history).";
                case DM -> "Select a friend from Social to start a 7d DM.";
                default -> "World messages auto-expire after 5 minutes.";
            };
            GmateFonts.drawBodyClipped(g, f, empty, x + 9, cy + 4, w - 18, SunsetGlassTheme.TEXT_MUTED);
        } else {
            for (int i = Math.max(0, msgs.size() - maxLines); i < msgs.size(); i++) {
                ChatMessage m = msgs.get(i);
                String tag = (!m.system && !m.guildTag.isEmpty()) ? ("[" + m.guildTag + "] ") : "";
                int col = m.system ? SunsetGlassTheme.STATUS_WARN
                    : (activeTab == ChatTab.TEAM ? SunsetGlassTheme.STATUS_OK
                    : (activeTab == ChatTab.GUILD ? SunsetGlassTheme.ACCENT_CYAN : SunsetGlassTheme.TEXT_PRIMARY));
                if (!m.system && m.sender != null && !m.sender.isBlank()) {
                    String head = tag + m.sender + ": ";
                    int hw = Math.min(w - 28, GmateFonts.bodyWidth(f, head));
                    GmateFonts.drawBodyClipped(g, f, head, x + 9, cy, hw + 2, SunsetGlassTheme.ACCENT_GOLD_BRIGHT);
                    GmateFonts.drawBodyClipped(g, f, m.text, x + 9 + hw, cy, Math.max(10, w - 18 - hw), col);
                    if (!m.sender.equalsIgnoreCase(s.username)) {
                        final String su = m.sender, st = m.guildTag;
                        hits.add(new GlassHitbox(x + 8, cy - 1, hw + 2, 10, "", GlassHitbox.Style.GHOST, true, () -> {
                            selectedChatUser = su; selectedChatTag = st;
                        }));
                    }
                } else {
                    GmateFonts.drawBodyClipped(g, f, m.text, x + 9, cy, w - 18, col);
                }
                cy += 11;
            }
            if (selectedChatUser != null) {
                int cw = 132, ch = 73, cx = x + w - cw - 8, cyCard = y + 24;
                g.fill(cx, cyCard, cx + cw, cyCard + ch, 0xF50B0D14);
                g.fill(cx, cyCard, cx + cw, cyCard + 1, SunsetGlassTheme.ACCENT_GOLD);
                g.fill(cx, cyCard + ch - 1, cx + cw, cyCard + ch, SunsetGlassTheme.ACCENT_GOLD);
                g.fill(cx, cyCard, cx + 1, cyCard + ch, SunsetGlassTheme.ACCENT_GOLD);
                g.fill(cx + cw - 1, cyCard, cx + cw, cyCard + ch, SunsetGlassTheme.ACCENT_GOLD);
                String title = (selectedChatTag != null && !selectedChatTag.isEmpty() ? "[" + selectedChatTag + "] " : "") + selectedChatUser;
                GmateFonts.drawBodyClipped(g, f, title, cx + 6, cyCard + 6, cw - 24, SunsetGlassTheme.ACCENT_GOLD_BRIGHT);
                final String target = selectedChatUser;
                hits.add(new GlassHitbox(cx + cw - 15, cyCard + 4, 11, 11, "X", GlassHitbox.Style.DANGER, true, () -> selectedChatUser = null));
                hits.add(new GlassHitbox(cx + 6, cyCard + 20, cw - 12, 14, "+ Add Friend", GlassHitbox.Style.SUCCESS, true, () -> {
                    GmateClient.net().sendFriendRequest(target); selectedChatUser = null;
                }));
                hits.add(new GlassHitbox(cx + 6, cyCard + 37, cw - 12, 14, "Invite to Team", GlassHitbox.Style.PRIMARY, true, () -> {
                    GmateClient.net().inviteFriend(target); selectedChatUser = null;
                }));
                hits.add(new GlassHitbox(cx + 6, cyCard + 54, cw - 12, 14, "Send DM", GlassHitbox.Style.ACCENT_CYAN, true, () -> {
                    s.activeDmPeer = target; onSwitchTab.accept(ChatTab.DM); selectedChatUser = null;
                }));
            }
        }
    }

    public static void drawFloatingInviteToast(GuiGraphicsExtractor g, Font f, int screenW, int topY,
                                               GmateSessionStore s, List<GlassHitbox> hits) {
        SquadInvite inv = s.getLatestSquadInvite();
        if (inv == null || s.isInSquad()) return;

        int tw = Math.min(188, screenW - 20), tx = screenW - tw - 10;
        McUiBridge.drawAestheticPanel(g, tx, topY, tw, 42, true, SunsetGlassTheme.ACCENT_GOLD);
        Identifier face = PlayerSkinCache.getFace(inv.fromUsername);
        if (face != null) g.blit(RenderPipelines.GUI_TEXTURED, face, tx + 7, topY + 7, 0.0f, 0.0f, 18, 18, 18, 18);

        String pfx = inv.fromGuildTag.isEmpty() ? "" : ("[" + inv.fromGuildTag + "] ");
        GmateFonts.drawBodyClipped(g, f, pfx + inv.fromUsername + " • Squad Invite", tx + 29, topY + 6, tw - 36, SunsetGlassTheme.ACCENT_GOLD_BRIGHT);
        GmateFonts.drawBodyClipped(g, f, inv.serverName + " (" + inv.currentSize + "/4)", tx + 29, topY + 16, tw - 36, SunsetGlassTheme.TEXT_SECONDARY);

        String iid = inv.id;
        int bw = (tw - 20) / 2;
        hits.add(new GlassHitbox(tx + 7, topY + 26, bw, 12, "Accept", GlassHitbox.Style.SUCCESS, true,
            () -> GmateClient.net().acceptSquadInvite(iid)));
        hits.add(new GlassHitbox(tx + 13 + bw, topY + 26, bw, 12, "Decline", GlassHitbox.Style.DANGER, true,
            () -> GmateClient.net().declineSquadInvite(iid)));
    }

    private static List<ChatMessage> resolveChatList(GmateSessionStore s, ChatTab tab) {
        return switch (tab) {
            case TEAM -> s.teamChat;
            case GUILD -> s.guildChat;
            case DM -> s.getDmMessages(s.activeDmPeer);
            default -> s.worldChat;
        };
    }
}
