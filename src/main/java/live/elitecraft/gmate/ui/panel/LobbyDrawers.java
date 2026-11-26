package live.elitecraft.gmate.ui.panel;

import java.util.List;
import java.util.function.Consumer;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.FriendEntry;
import live.elitecraft.gmate.core.model.FriendRequest;
import live.elitecraft.gmate.core.model.ServerEntry;
import live.elitecraft.gmate.core.model.SmpStatEntry;
import live.elitecraft.gmate.network.LiveNetworkAdapter;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.ui.stage.PlayerSkinCache;
import live.elitecraft.gmate.ui.theme.GmateAssets;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class LobbyDrawers {
    public enum FriendsTab { FRIENDS, REQUESTS }

    private LobbyDrawers() {}

    public static void drawFriendsDrawer(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                         GmateSessionStore s, FriendsTab tab,
                                         Consumer<FriendsTab> onSwitchTab,
                                         Runnable onSendAddFriend,
                                         List<GlassHitbox> hits, Runnable onOpenDm, Runnable onClose) {
        McUiBridge.drawPanel(g, "panels/panel_friends.png", x, y, w, h, true);

        // Heading in Chomage font + Close
        GmateFonts.drawHeading(g, f, "SOCIAL", x + 10, y + 7, SunsetGlassTheme.ACCENT_GOLD);
        hits.add(new GlassHitbox(x + w - 21, y + 5, 15, 14, "X", GlassHitbox.Style.DANGER, true, onClose));

        // Tabs: Friends | Requests (with notification badge)
        int ty = y + 22;
        int tw = (w - 20) / 2;
        hits.add(new GlassHitbox(x + 8, ty, tw, 15, "Friends (" + s.friends.size() + ")", null,
            tab == FriendsTab.FRIENDS ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false, 0,
            () -> onSwitchTab.accept(FriendsTab.FRIENDS)));
        hits.add(new GlassHitbox(x + 12 + tw, ty, tw, 15, "Requests", null,
            tab == FriendsTab.REQUESTS ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false,
            s.incomingFriendRequestCount(), () -> onSwitchTab.accept(FriendsTab.REQUESTS)));

        if (tab == FriendsTab.FRIENDS) {
            boolean showMoney = GmateConfig.get().publicStatsEnabled && GmateConfig.get().showMoneyInStats;
            int ry = ty + 20;
            if (s.friends.isEmpty()) {
                GmateFonts.drawBody(g, f, "No friends yet. Open Requests to add!", x + 10, ry + 8, SunsetGlassTheme.TEXT_MUTED);
                return;
            }
            for (FriendEntry fr : s.friends) {
                if (ry + 28 > y + h - 6) break;
                boolean sel = fr.username.equalsIgnoreCase(s.selectedFriendForDetail);
                g.fill(x + 7, ry, x + w - 7, ry + 26, sel ? SunsetGlassTheme.GLASS_ROW_SEL : SunsetGlassTheme.GLASS_ROW);
                g.fill(x + 7, ry + 25, x + w - 7, ry + 26, sel ? SunsetGlassTheme.ACCENT_GOLD : 0x33FFFFFF);

                Identifier face = PlayerSkinCache.getFace(fr.username);
                if (face != null) g.blit(RenderPipelines.GUI_TEXTURED, face, x + 10, ry + 5, 0.0f, 0.0f, 16, 16, 16, 16);
                g.fill(x + 24, ry + 17, x + 28, ry + 21, fr.presence.color);

                String fn = fr.username;
                String tag = fr.guildTag.isEmpty() ? "" : ("[" + fr.guildTag + "] ");
                String mark = (fr.accountVerified ? " ✔" : "") + (fr.friendVerified ? " ★" : "");
                GmateFonts.drawBodyClipped(g, f, tag + fn + mark, x + 31, ry + 3, Math.max(30, w - 88), SunsetGlassTheme.TEXT_PRIMARY);
                String bal = (showMoney && fr.moneyDisplay != null && !fr.moneyDisplay.isBlank()) ? (" • " + fr.moneyDisplay) : "";
        String sub = fr.presence.label + bal;
                GmateFonts.drawBodyClipped(g, f, sub, x + 31, ry + 14, Math.max(30, w - 88), fr.presence.color);

                // Click row to inspect Profile
                hits.add(new GlassHitbox(x + 7, ry, Math.max(40, w - 64), 26, "", GlassHitbox.Style.GHOST, true,
                    () -> s.selectedFriendForDetail = fn));

                // Quick DM & Squad Invite
                hits.add(new GlassHitbox(x + w - 52, ry + 5, 20, 15, "", GmateAssets.iconDm(),
                    GlassHitbox.Style.SECONDARY, true, () -> {
                        s.activeDmPeer = fn;
                        s.selectedFriendForDetail = null;
                        if (onOpenDm != null) onOpenDm.run();
                    }));
                hits.add(new GlassHitbox(x + w - 29, ry + 5, 19, 15, "+",
                    GlassHitbox.Style.PRIMARY, true, () -> GmateClient.net().inviteFriend(fn)));
                ry += 29;
            }
        } else {
            // Add Friend input bar slot (EditBox rendered by GmateLobbyScreen at x+8, ty+20, w-60, 15)
            int addY = ty + 20;
            hits.add(new GlassHitbox(x + w - 48, addY, 40, 15, "Add", GlassHitbox.Style.PRIMARY, true, onSendAddFriend));

            int ry = addY + 21;
            if (s.friendRequests.isEmpty()) {
                GmateFonts.drawBody(g, f, "No pending friend requests.", x + 10, ry + 6, SunsetGlassTheme.TEXT_MUTED);
                return;
            }
            for (FriendRequest req : s.friendRequests) {
                if (ry + 28 > y + h - 6) break;
                g.fill(x + 7, ry, x + w - 7, ry + 26, SunsetGlassTheme.GLASS_ROW);
                g.fill(x + 7, ry + 25, x + w - 7, ry + 26, req.incoming ? SunsetGlassTheme.ACCENT_GOLD : 0x33FFFFFF);

                Identifier face = PlayerSkinCache.getFace(req.username);
                if (face != null) g.blit(RenderPipelines.GUI_TEXTURED, face, x + 10, ry + 5, 0.0f, 0.0f, 16, 16, 16, 16);

                String prefix = req.guildTag.isEmpty() ? "" : ("[" + req.guildTag + "] ");
                GmateFonts.drawBodyClipped(g, f, prefix + req.username, x + 31, ry + 3, Math.max(30, w - 92), SunsetGlassTheme.TEXT_PRIMARY);
                String meta = req.incoming
                    ? (GmateSessionStore.formatPlaytime(req.playtimeMinutes) + " • " + req.smpKills + " Kills • In")
                    : "Outgoing request...";
                GmateFonts.drawBodyClipped(g, f, meta, x + 31, ry + 14, Math.max(30, w - 92),
                    req.incoming ? SunsetGlassTheme.STATUS_OK : SunsetGlassTheme.TEXT_MUTED);

                String reqName = req.username;
                String reqId = req.id;
                hits.add(new GlassHitbox(x + 7, ry, Math.max(36, w - 68), 26, "", GlassHitbox.Style.GHOST, true,
                    () -> s.selectedFriendForDetail = reqName));

                if (req.incoming) {
                    hits.add(new GlassHitbox(x + w - 54, ry + 5, 22, 15, "✓", GlassHitbox.Style.SUCCESS, true,
                        () -> GmateClient.net().acceptFriendRequest(reqId)));
                    hits.add(new GlassHitbox(x + w - 29, ry + 5, 19, 15, "X", GlassHitbox.Style.DANGER, true,
                        () -> GmateClient.net().declineFriendRequest(reqId)));
                } else {
                    hits.add(new GlassHitbox(x + w - 48, ry + 5, 38, 15, "Cancel", GlassHitbox.Style.DANGER, true,
                        () -> GmateClient.net().declineFriendRequest(reqId)));
                }
                ry += 29;
            }
        }
    }

    public static void drawFriendProfileCard(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
      GmateSessionStore s, List<GlassHitbox> hits, Runnable onOpenDm) {
    if (s.selectedFriendForDetail == null) return;
    String target = s.selectedFriendForDetail;
    boolean isSelf = target.equalsIgnoreCase(s.username);
    FriendEntry fr = isSelf ? null : s.findFriend(target);
    FriendRequest req = null;
    if (!isSelf && fr == null) {
      for (FriendRequest r : s.friendRequests) if (r.username.equalsIgnoreCase(target)) { req = r; break; }
    }
    if (!isSelf && fr == null && req == null) { s.selectedFriendForDetail = null; return; }

    McUiBridge.drawPanel(g, GmateAssets.friendStatsCard(), x, y, w, h, true);
    GmateFonts.drawHeading(g, f, isSelf ? "MY PROFILE" : "PROFILE", x + 10, y + 7, SunsetGlassTheme.ACCENT_GOLD);
    hits.add(new GlassHitbox(x + w - 21, y + 5, 15, 14, "X", GlassHitbox.Style.DANGER, true, () -> s.selectedFriendForDetail = null));

    String uname = isSelf ? s.username : (fr != null ? fr.username : req.username);
    String gTag = isSelf ? s.myGuildTag() : (fr != null ? fr.guildTag : req.guildTag);
    int streak = isSelf ? s.selfLoginStreak : (fr != null ? fr.loginStreak : req.loginStreak);
    List<SmpStatEntry> smpList = isSelf ? s.selfSmpStats : (fr != null ? fr.smpStats : req.smpStats);

    Identifier face = PlayerSkinCache.getFace(uname);
    if (face != null) g.blit(RenderPipelines.GUI_TEXTURED, face, x + 10, y + 23, 0.0f, 0.0f, 28, 28, 28, 28);
    String title = (gTag.isEmpty() ? "" : "[" + gTag + "] ") + uname;
    GmateFonts.drawBodyClipped(g, f, title, x + 44, y + 24, w - 54, SunsetGlassTheme.TEXT_PRIMARY);
    String statusTxt = isSelf ? ("Streak: " + streak + "d")
        : (fr != null ? (fr.presence.label + " • Streak: " + streak + "d") : (req.incoming ? "Incoming Request" : "Pending Request"));
    int statusCol = isSelf ? SunsetGlassTheme.ACCENT_GOLD : (fr != null ? fr.presence.color : SunsetGlassTheme.ACCENT_GOLD);
    GmateFonts.drawBodyClipped(g, f, statusTxt, x + 44, y + 36, w - 54, statusCol);

    int sy = y + 56, maxY = y + h - 28;
    boolean showStats = isSelf || GmateConfig.get().publicStatsEnabled;
    boolean showBal = isSelf || GmateConfig.get().showMoneyInStats;
    if (!showStats) {
      GmateFonts.drawBody(g, f, "Public stats hidden in Settings", x + 10, sy + 4, SunsetGlassTheme.TEXT_MUTED);
    } else {
      GmateFonts.drawBody(g, f, "PER-SMP STATS:", x + 10, sy, SunsetGlassTheme.ACCENT_GOLD);
      sy += 11;
      if (smpList.isEmpty()) {
        GmateFonts.drawBody(g, f, "No SMP stats synced yet.", x + 10, sy + 2, SunsetGlassTheme.TEXT_MUTED);
      } else {
        for (SmpStatEntry st : smpList) {
          if (sy + 21 > maxY) break;
          g.fill(x + 8, sy, x + w - 8, sy + 20, SunsetGlassTheme.GLASS_ROW);
          g.fill(x + 8, sy, x + 10, sy + 20, SunsetGlassTheme.ACCENT_GOLD);
          String balTxt = (showBal && !st.balance.isEmpty()) ? st.balance : "";
          int bwBal = balTxt.isEmpty() ? 0 : GmateFonts.bodyWidth(f, balTxt) + 6;
          GmateFonts.drawBodyClipped(g, f, st.serverName, x + 13, sy + 1, Math.max(30, w - 26 - bwBal), SunsetGlassTheme.TEXT_PRIMARY);
          if (!balTxt.isEmpty()) GmateFonts.drawBody(g, f, balTxt, x + w - 10 - GmateFonts.bodyWidth(f, balTxt), sy + 1, SunsetGlassTheme.STATUS_OK);
          GmateFonts.drawBodyClipped(g, f, "Time: " + GmateSessionStore.formatPlaytime(st.playtimeMinutes) + " • Kills: " + st.smpKills, x + 13, sy + 10, w - 24, SunsetGlassTheme.TEXT_SECONDARY);
          sy += 22;
        }
      }
    }

    int by = y + h - 23;
    if (isSelf) {
      int bw = (w - 22) / 2;
      hits.add(new GlassHitbox(x + 8, by, bw, 17, "Refresh", GlassHitbox.Style.ACCENT_CYAN, true, () -> {
        if (GmateClient.net() instanceof LiveNetworkAdapter lna) lna.refreshSelfProfile();
      }));
      hits.add(new GlassHitbox(x + 14 + bw, by, bw, 17, "Close", GlassHitbox.Style.SECONDARY, true, () -> s.selectedFriendForDetail = null));
    } else if (fr != null) {
      int bw = (w - 30) / 4;
      hits.add(new GlassHitbox(x + 8, by, bw, 17, "DM", GmateAssets.iconDm(), GlassHitbox.Style.SECONDARY, true, () -> {
        s.activeDmPeer = uname; s.selectedFriendForDetail = null; if (onOpenDm != null) onOpenDm.run();
      }));
      hits.add(new GlassHitbox(x + 12 + bw, by, bw, 17, "Squad", GlassHitbox.Style.PRIMARY, true, () -> GmateClient.net().inviteFriend(uname)));
      hits.add(new GlassHitbox(x + 16 + bw * 2, by, bw, 17, fr.voiceMuted ? "Unmt" : "Mute", fr.voiceMuted ? GlassHitbox.Style.SUCCESS : GlassHitbox.Style.SECONDARY, true, () -> GmateClient.net().toggleMemberMute(uname)));
      hits.add(new GlassHitbox(x + 20 + bw * 3, by, bw, 17, "Rem", GlassHitbox.Style.DANGER, true, () -> GmateClient.net().removeFriend(uname)));
    } else {
      String rid = req.id; int bw = (w - 22) / 2;
      if (req.incoming) {
        hits.add(new GlassHitbox(x + 8, by, bw, 17, "Accept", GlassHitbox.Style.SUCCESS, true, () -> { GmateClient.net().acceptFriendRequest(rid); s.selectedFriendForDetail = uname; }));
        hits.add(new GlassHitbox(x + 14 + bw, by, bw, 17, "Decline", GlassHitbox.Style.DANGER, true, () -> { GmateClient.net().declineFriendRequest(rid); s.selectedFriendForDetail = null; }));
      } else {
        hits.add(new GlassHitbox(x + 8, by, w - 16, 17, "Cancel Request", GlassHitbox.Style.DANGER, true, () -> { GmateClient.net().declineFriendRequest(rid); s.selectedFriendForDetail = null; }));
      }
    }
  }

  public static void drawServerDropdown(GuiGraphicsExtractor g, Font f, int x, int y, int w,
                                          GmateSessionStore s, List<GlassHitbox> hits, Runnable onPicked) {
        int rowH = 24;
        int h = 26 + s.servers.size() * rowH + 6;
        McUiBridge.drawPanel(g, GmateAssets.serverDropdownPanel(), x, y, w, h, true);
        GmateFonts.drawHeading(g, f, "SELECT SERVER", x + 10, y + 7, SunsetGlassTheme.ACCENT_GOLD);

        int ry = y + 24;
        boolean canSwitch = !s.isInSquad() || s.isLeader();
        for (ServerEntry srv : s.servers) {
            boolean cur = srv.id.equals(s.selectedServerId);
            g.fill(x + 7, ry, x + w - 7, ry + rowH - 3, cur ? SunsetGlassTheme.GLASS_ROW_SEL : SunsetGlassTheme.GLASS_ROW);
            if (cur) g.fill(x + 7, ry, x + 9, ry + rowH - 3, SunsetGlassTheme.ACCENT_GOLD);

            int textX = x + 13;
            if (srv.partner && McUiBridge.drawIcon(g, GmateAssets.iconPartner(), x + 11, ry + 5, 11)) {
                textX = x + 25;
            }
            String meta = srv.onlinePlayers + "/" + srv.maxPlayers + " • " + srv.pingMs + "ms";
            int mw = GmateFonts.bodyWidth(f, meta);
            String title = srv.displayName + (srv.partner ? " [P]" : "");
            int maxTitleW = Math.max(24, w - (textX - x) - mw - 16);
            GmateFonts.drawBodyClipped(g, f, title, textX, ry + 5, maxTitleW,
                cur ? SunsetGlassTheme.ACCENT_GOLD : SunsetGlassTheme.TEXT_PRIMARY);
            GmateFonts.drawBody(g, f, meta, x + w - mw - 11, ry + 5,
                srv.pingMs < 40 ? SunsetGlassTheme.STATUS_OK : SunsetGlassTheme.STATUS_WARN);

            String sid = srv.id;
            hits.add(new GlassHitbox(x + 7, ry, w - 14, rowH - 3, "", GlassHitbox.Style.GHOST, canSwitch, () -> {
                GmateClient.net().selectServer(sid);
                if (onPicked != null) onPicked.run();
            }));
            ry += rowH;
        }
    }
}
