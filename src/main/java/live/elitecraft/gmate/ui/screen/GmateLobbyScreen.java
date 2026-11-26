package live.elitecraft.gmate.ui.screen;

import java.util.ArrayList;
import java.util.List;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.ServerEntry;
import live.elitecraft.gmate.core.model.SquadMember;
import live.elitecraft.gmate.core.model.VoiceChannel;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.ui.layout.UiScale;
import live.elitecraft.gmate.ui.panel.GlassHitbox;
import live.elitecraft.gmate.ui.panel.DailyRewardDrawer;
import live.elitecraft.gmate.ui.panel.GuildDrawer;
import live.elitecraft.gmate.ui.panel.LobbyDrawers;
import live.elitecraft.gmate.ui.panel.SquadAndChatDrawers;
import live.elitecraft.gmate.ui.stage.PlayerSkinCache;
import live.elitecraft.gmate.ui.stage.SquadStageRenderer;
import live.elitecraft.gmate.ui.theme.GmateAssets;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class GmateLobbyScreen extends Screen {
    private enum ActiveDrawer { NONE, FRIENDS, SQUAD, GUILD, REWARDS }

    private final List<GlassHitbox> hits = new ArrayList<>();
    private final List<SquadStageRenderer.StageHit> stageHits = new ArrayList<>();

    private ActiveDrawer drawer = ActiveDrawer.NONE;
    private LobbyDrawers.FriendsTab friendsTab = LobbyDrawers.FriendsTab.FRIENDS;
    private GuildDrawer.GuildTab guildTab = GuildDrawer.GuildTab.OVERVIEW;
    private DailyRewardDrawer.RewardTab rewardTab = DailyRewardDrawer.RewardTab.values()[0];
    private SquadAndChatDrawers.ChatTab chatTab = SquadAndChatDrawers.ChatTab.WORLD;

    private boolean chatOpen = false;
    private boolean serverMenuOpen = false, emoteMenuOpen = false, draggingStage = false, didDragStage = false;
    private boolean createGuildApproval = true;

    private EditBox chatInput;
    private EditBox addFriendInput;
    private EditBox guildSearchInput;
    private EditBox guildNameInput, guildTagInput, guildSloganInput;

    public GmateLobbyScreen() {
        super(Component.literal("gMate Lobby"));
    }

    private int drawerX() { return 84; }
    private int drawerY() { return 32; }
    private int drawerW() { return Math.min(220, Math.max(166, width - 190)); }
    private int drawerH() { return Math.min(176, height - 84); }

    @Override
    protected void init() {
        clearWidgets();
        chatInput = null;
        addFriendInput = null;
        guildSearchInput = null;
        guildNameInput = null;
        guildTagInput = null;
        guildSloganInput = null;

        GmateSessionStore s = GmateSessionStore.get();
        if (minecraft != null && minecraft.getUser() != null) {
            String mcName = minecraft.getUser().getName();
            if (mcName != null && !mcName.isBlank()) GmateClient.ensureConnected(mcName);
        }

        int dx = drawerX(), dy = drawerY(), dw = drawerW();

        if (drawer == ActiveDrawer.FRIENDS && friendsTab == LobbyDrawers.FriendsTab.REQUESTS) {
            addFriendInput = addRenderableWidget(new EditBox(font, dx + 8, dy + 42, dw - 60, 15, Component.literal("Add Friend")));
            addFriendInput.setMaxLength(20);
            addFriendInput.setHint(Component.literal("Player username..."));
        }

        if (drawer == ActiveDrawer.GUILD) {
            boolean hasGuild = s.myGuild != null;
            if (!hasGuild && guildTab != GuildDrawer.GuildTab.CREATE) guildTab = GuildDrawer.GuildTab.SEARCH;
            if (guildTab == GuildDrawer.GuildTab.SEARCH) {
                guildSearchInput = addRenderableWidget(new EditBox(font, dx + 8, dy + 42, dw - 16, 15, Component.literal("Search Guild")));
                guildSearchInput.setMaxLength(28);
                guildSearchInput.setHint(Component.literal("Search guild name or tag..."));
            } else if (guildTab == GuildDrawer.GuildTab.CREATE) {
                int nameW = dw - 66;
                guildNameInput = addRenderableWidget(new EditBox(font, dx + 8, dy + 54, nameW, 15, Component.literal("Guild Name")));
                guildNameInput.setMaxLength(22);
                guildNameInput.setHint(Component.literal("Guild Name"));

                guildTagInput = addRenderableWidget(new EditBox(font, dx + 12 + nameW, dy + 54, 46, 15, Component.literal("Tag")));
                guildTagInput.setMaxLength(5);
                guildTagInput.setHint(Component.literal("TAG"));

                guildSloganInput = addRenderableWidget(new EditBox(font, dx + 8, dy + 85, dw - 16, 15, Component.literal("Slogan")));
                guildSloganInput.setMaxLength(44);
                guildSloganInput.setHint(Component.literal("Guild slogan / rules..."));
            }
        }

        if (chatOpen) {
            int cw = Math.min(252, width - 96);
            int ch = Math.min(138, height - 74);
            int cy = height - 42 - ch;
            chatInput = addRenderableWidget(new EditBox(font, 14, cy + ch - 21, cw - 56, 15, Component.literal("Chat")));
            chatInput.setMaxLength(160);
            String hint = switch (chatTab) {
                case GUILD -> "Message guild...";
                case DM -> (s.activeDmPeer != null ? ("DM " + s.activeDmPeer + "...") : "Select a friend...");
                default -> "World chat (5m)...";
            };
            chatInput.setHint(Component.literal(hint));
        }
    }

    private void setDrawer(ActiveDrawer next) {
        drawer = (drawer == next) ? ActiveDrawer.NONE : next;
        serverMenuOpen = false;
        GmateSessionStore st = GmateSessionStore.get();
    if (drawer != ActiveDrawer.FRIENDS && st.selectedFriendForDetail != null && !st.selectedFriendForDetail.equalsIgnoreCase(st.username)) st.selectedFriendForDetail = null;
        if (drawer == ActiveDrawer.GUILD) {
            guildTab = GmateSessionStore.get().myGuild != null ? GuildDrawer.GuildTab.OVERVIEW : GuildDrawer.GuildTab.SEARCH;
        }
        init();
    }

    private void openChatTab(SquadAndChatDrawers.ChatTab tab) {
        chatTab = tab;
        chatOpen = true;
        serverMenuOpen = false;
        init();
    }

    private void sendChat() {
        if (chatInput == null) return;
        String text = chatInput.getValue().trim();
        if (text.isEmpty()) return;
        GmateSessionStore s = GmateSessionStore.get();
        switch (chatTab) {
            case TEAM -> GmateClient.net().sendTeamChat(text);
      case GUILD -> GmateClient.net().sendGuildChat(text);
            case DM -> GmateClient.net().sendDirectMessage(s.activeDmPeer, text);
            default -> GmateClient.net().sendWorldChat(text);
        }
        chatInput.setValue("");
    }

    private void submitAddFriend() {
        if (addFriendInput == null) return;
        String name = addFriendInput.getValue().trim();
        if (!name.isEmpty()) {
            GmateClient.net().sendFriendRequest(name);
            addFriendInput.setValue("");
        }
    }

    private void submitCreateGuild() {
        String name = guildNameInput != null ? guildNameInput.getValue() : "";
        String tag = guildTagInput != null ? guildTagInput.getValue() : "";
        String slogan = guildSloganInput != null ? guildSloganInput.getValue() : "";
        GmateClient.net().createGuild(name, tag, slogan, createGuildApproval);
        guildTab = GuildDrawer.GuildTab.OVERVIEW;
        init();
    }

    private ServerEntry currentServer(GmateSessionStore s) {
        for (ServerEntry e : s.servers) if (e.id.equals(s.selectedServerId)) return e;
        return s.servers.isEmpty() ? null : s.servers.get(0);
    }

    private void buildControls(GmateSessionStore s, GmateConfig c) {
        hits.clear();
    hits.add(new GlassHitbox(6, 3, 132, 21, "", GlassHitbox.Style.GHOST, true, () -> {
      s.selectedFriendForDetail = s.username;
      if (GmateClient.net() instanceof live.elitecraft.gmate.network.LiveNetworkAdapter lna) lna.refreshSelfProfile();
    }));

        // Top-right clean utility bar
        int rx = width - 40;
        hits.add(new GlassHitbox(rx, 5, 34, 16, "?", "icons/icon_info.png", GlassHitbox.Style.SECONDARY, true,
            () -> minecraft.gui.setScreen(new PartnerHelpScreen(this, PartnerHelpScreen.Mode.HELP))));
        rx -= 58;
        hits.add(new GlassHitbox(rx, 5, 54, 16, "Opts", "icons/icon_settings.png", GlassHitbox.Style.SECONDARY, true,
            () -> minecraft.gui.setScreen(new GmateSettingsScreen(this))));
        if (!c.hidePartnerSignupBanner) {
            rx -= 76;
            hits.add(new GlassHitbox(rx, 5, 72, 16, "Partner", GmateAssets.iconPartner(), GlassHitbox.Style.SECONDARY, true,
                () -> minecraft.gui.setScreen(new PartnerHelpScreen(this, PartnerHelpScreen.Mode.PARTNER_SIGNUP))));
        }

        // Left Tactical Dock (clean spacing + notification badges)
        int ly = 32;
        int dockW = 70;
        hits.add(new GlassHitbox(8, ly, dockW, 18, "Friends", "icons/icon_friends.png",
            drawer == ActiveDrawer.FRIENDS ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY,
            true, false, s.incomingFriendRequestCount(), () -> setDrawer(ActiveDrawer.FRIENDS)));
        ly += 21;
        hits.add(new GlassHitbox(8, ly, dockW, 18, "Squad", GmateAssets.iconCrown(),
            drawer == ActiveDrawer.SQUAD ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY,
            true, false, s.isInSquad() ? 0 : s.squadInvites.size(), () -> setDrawer(ActiveDrawer.SQUAD)));
        ly += 21;
        hits.add(new GlassHitbox(8, ly, dockW, 18, "Guild", "icons/icon_team.png",
            drawer == ActiveDrawer.GUILD ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY,
            true, false, s.pendingGuildRequestCount(), () -> setDrawer(ActiveDrawer.GUILD)));
        ly += 20;
        hits.add(new GlassHitbox(8, ly, dockW, 18, "Rewards", GmateAssets.iconCrown(),
            drawer == ActiveDrawer.REWARDS ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY,
            true, false, 0, () -> setDrawer(ActiveDrawer.REWARDS)));
        ly += 22;

        // Voice Switcher (Team VC <-> Guild VC <-> Off) + Self Mic Mute
        GlassHitbox.Style vcStyle = switch (s.activeVoiceChannel) {
            case TEAM -> GlassHitbox.Style.SUCCESS;
            case GUILD -> GlassHitbox.Style.ACCENT_CYAN;
            default -> GlassHitbox.Style.TAB;
        };
        hits.add(new GlassHitbox(8, ly, dockW, 17, s.activeVoiceChannel.label, null, vcStyle, true,
            () -> GmateClient.net().cycleVoiceChannel()));
        ly += 20;
        hits.add(new GlassHitbox(8, ly, dockW, 17, s.selfMuted ? "Muted" : "Mic On",
            s.selfMuted ? "icons/icon_mic_off.png" : "icons/icon_mic_on.png",
            s.selfMuted ? GlassHitbox.Style.DANGER : GlassHitbox.Style.SUCCESS, true,
            () -> GmateClient.net().toggleSelfMute()));
        ly += 23;

        if (!s.isInSquad()) {
            hits.add(new GlassHitbox(8, ly, dockW, 15, "Single", GlassHitbox.Style.TAB, true, () -> McUiBridge.openSingleplayer(this)));
            ly += 18;
            hits.add(new GlassHitbox(8, ly, dockW, 15, "Multi", GlassHitbox.Style.TAB, true, () -> McUiBridge.openMultiplayer(this)));
            ly += 18;
        }
        hits.add(new GlassHitbox(8, ly, dockW, 15, "MC Opts", GlassHitbox.Style.TAB, true, () -> McUiBridge.openMcOptions(this)));
        ly += 18;
        hits.add(new GlassHitbox(8, ly, dockW, 15, "Quit", GlassHitbox.Style.DANGER, true, () -> minecraft.stop()));

        int emW = 58; boolean seatedSlot = SquadStageRenderer.isSelfInSeatedSlot(s);
        int stageBtnX = (width - (seatedSlot ? emW + 66 : emW)) / 2, stageBtnY = height - 38;
        hits.add(new GlassHitbox(stageBtnX, stageBtnY, emW, 16, "Emotes", null,
            emoteMenuOpen ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.ACCENT_CYAN, true, () -> emoteMenuOpen = !emoteMenuOpen));
        if (seatedSlot) {
            boolean st = SquadStageRenderer.isSelfStanding(s);
            hits.add(new GlassHitbox(stageBtnX + emW + 4, stageBtnY, 62, 16, st ? "Sit Down" : "Stand Up", null,
                st ? GlassHitbox.Style.SECONDARY : GlassHitbox.Style.SUCCESS, true, () -> SquadStageRenderer.toggleSelfStand(s)));
        }
        if (emoteMenuOpen) {
            List<live.elitecraft.gmate.core.model.LobbyCosmetic> ems = new ArrayList<>();
            for (var it : live.elitecraft.gmate.core.model.LobbyCosmetic.CATALOG)
                if (it.category == live.elitecraft.gmate.core.model.LobbyCosmetic.Category.EMOTE && (it.isDefaultUnlocked() || c.unlockedCosmetics.contains(it.id))) ems.add(it);
            int bw = 54, gap = 3, bx = Math.max(8, (width - (ems.size() * (bw + gap) - gap)) / 2), by = stageBtnY - 21;
            for (var em : ems) {
                String eid = em.id;
                hits.add(new GlassHitbox(bx, by, bw, 16, em.name, null,
                    eid.equals(SquadStageRenderer.getActiveEmoteId()) ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY, true,
                    () -> { SquadStageRenderer.triggerEmote(eid, s); emoteMenuOpen = false; }));
                bx += bw + gap;
            }
        }
        // Bottom-left Chat trigger / Send button
        if (!chatOpen) {
            int cw = Math.min(204, Math.max(136, width / 3));
            hits.add(new GlassHitbox(8, height - 42, cw, 34, "", GlassHitbox.Style.GHOST, true, () -> openChatTab(chatTab)));
        } else {
            int cw = Math.min(252, width - 96);
            int ch = Math.min(138, height - 74);
            int cy = height - 42 - ch;
            hits.add(new GlassHitbox(8 + cw - 40, cy + ch - 21, 34, 15, "Send", GlassHitbox.Style.PRIMARY, true, this::sendChat));
        }

        // Bottom-right Hero Action Zone: Compact Server Selector + START/READY (Chomage Heading)
        boolean canStart = !s.isInSquad() || s.isLeader();
        ServerEntry srv = currentServer(s);
        String srvText = (srv != null ? srv.displayName : "EliteCraft SMP") + " ▾";
        int actionW = 108;
        int actionX = width - actionW - 10;

        hits.add(new GlassHitbox(actionX - 18, height - 51, actionW + 18, 17, srvText, GmateAssets.iconServer(),
            serverMenuOpen ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY, canStart,
            () -> serverMenuOpen = !serverMenuOpen));

        if (s.isInSquad() && !s.isLeader()) {
            SquadMember self = s.getSelfMember();
            boolean ready = self != null && self.ready;
            hits.add(new GlassHitbox(actionX, height - 30, actionW, 22, ready ? "UNREADY" : "READY",
                "icons/icon_ready.png", ready ? GlassHitbox.Style.SECONDARY : GlassHitbox.Style.SUCCESS,
                true, true, 0, () -> GmateClient.net().toggleReady()));
        } else {
            String goLabel = s.matchStarting ? "STOP" : "START";
            GlassHitbox.Style goStyle = s.matchStarting ? GlassHitbox.Style.DANGER : GlassHitbox.Style.PRIMARY;
            hits.add(new GlassHitbox(actionX, height - 30, actionW, 22, goLabel, "icons/icon_play.png",
                goStyle, true, true, 0, () -> {
                    if (s.matchStarting) {
                        GmateClient.net().stopMatch();
                    } else {
                        GmateClient.net().startMatch();
                        ServerEntry target = currentServer(s);
                        String targetName = (target != null && target.displayName != null && !target.displayName.isBlank()) ? target.displayName : "EliteCraft SMP";
                        String targetAddr = (target != null && target.address != null && !target.address.isBlank()) ? target.address : "play.elitecraft.live:20047";
                        s.matchStarting = false;
                        McUiBridge.connectToServer(this, targetName, targetAddr);
                    }
                }));
        }

        if (s.isInSquad() && s.isLeader()) {
            String autoLbl = s.autoSwitchIfFull ? "Auto: ON" : "Auto: OFF";
            hits.add(new GlassHitbox(actionX - 66, height - 30, 62, 22, autoLbl, GlassHitbox.Style.TAB, true,
                () -> s.autoSwitchIfFull = !s.autoSwitchIfFull));
        }
    }

    private void drawTopBar(GuiGraphicsExtractor g, GmateSessionStore s) {
        g.fillGradient(0, 0, width, 26, 0xE60B0716, 0xCC070510);
        g.fill(0, 26, width, 27, 0x88FFC13B);

        Identifier face = PlayerSkinCache.getFace(s.username);
        if (face != null) g.blit(RenderPipelines.GUI_TEXTURED, face, 8, 5, 0.0f, 0.0f, 16, 16, 16, 16);

        String tag = s.myGuildTag().isEmpty() ? "" : ("[" + s.myGuildTag() + "] ");
        GmateFonts.drawBody(g, font, tag + s.username, 28, 4, SunsetGlassTheme.TEXT_PRIMARY);
        String role = s.isInSquad() ? ("SQUAD " + s.squad.size() + "/4") : "SOLO LOBBY";
        GmateFonts.drawBody(g, font, role + " • " + s.activeVoiceChannel.label, 28, 14,
            s.activeVoiceChannel == VoiceChannel.GUILD ? SunsetGlassTheme.ACCENT_CYAN : SunsetGlassTheme.ACCENT_GOLD);

        ServerEntry srv = currentServer(s);
        if (srv != null) {
            String mid = srv.displayName + " • " + srv.pingMs + "ms";
            GmateFonts.drawHeadingCentered(g, font, mid, width / 2, 8,
                srv.pingMs < 40 ? SunsetGlassTheme.STATUS_OK : SunsetGlassTheme.STATUS_WARN);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (int i = hits.size() - 1; i >= 0; i--) {
            GlassHitbox h = hits.get(i);
            if (h.hit(mx, my)) {
                h.onClick.run();
                return true;
            }
        }
        GmateSessionStore s = GmateSessionStore.get();
        for (SquadStageRenderer.StageHit sh : stageHits) {
            if (sh.contains(mx, my)) {
                if (sh.empty()) {
                    drawer = ActiveDrawer.FRIENDS;
                    friendsTab = LobbyDrawers.FriendsTab.FRIENDS;
                    init();
                } else if (sh.username().equalsIgnoreCase(s.username)) {
                    draggingStage = true; didDragStage = false; return true;
                } else if (s.findFriend(sh.username()) != null) {
                    s.selectedFriendForDetail = sh.username();
                    drawer = ActiveDrawer.FRIENDS;
                    friendsTab = LobbyDrawers.FriendsTab.FRIENDS;
                    init();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (draggingStage) { if (Math.abs(dx) > 0.4) { didDragStage = true; SquadStageRenderer.dragRotate(dx, GmateSessionStore.get()); } return true; }
        return super.mouseDragged(e, dx, dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) {
        if (draggingStage) { draggingStage = false; if (!didDragStage && !SquadStageRenderer.isSelfStanding(GmateSessionStore.get())) SquadStageRenderer.toggleSelfStand(GmateSessionStore.get()); didDragStage = false; return true; }
        return super.mouseReleased(e);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float dt) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        GmateSessionStore s = GmateSessionStore.get();
        GmateConfig c = GmateConfig.get();
        UiScale ui = new UiScale(width, height);

        McUiBridge.drawSunsetBackdrop(g, width, height, s.isInSquad());
        stageHits.clear();
        SquadStageRenderer.render(g, font, ui, s, mx, my, stageHits);
        drawTopBar(g, s);

        // Hint removed
        if (s.statusBanner != null && !s.statusBanner.isBlank()) {
            GmateFonts.drawBodyCentered(g, font, s.statusBanner, width / 2, height - 15, SunsetGlassTheme.STATUS_OK);
        }

        buildControls(s, c);

        // Mini or Expanded 3-Tab Chat (World 5m / Guild 7d / DM)
        if (!chatOpen) {
            int cw = Math.min(204, Math.max(136, width / 3));
            SquadAndChatDrawers.drawMiniChatStrip(g, font, 8, height - 42, cw, 34, s, chatTab);
        } else {
            int cw = Math.min(252, width - 96);
            int ch = Math.min(138, height - 74);
            SquadAndChatDrawers.drawExpandedChat(g, font, 8, height - 42 - ch, cw, ch, s, chatTab,
                nextTab -> { chatTab = nextTab; init(); }, hits, () -> { chatOpen = false; init(); });
        }

        // Active Left-Center Drawer
        int dx = drawerX(), dy = drawerY(), dw = drawerW(), dh = drawerH();
        if (drawer == ActiveDrawer.FRIENDS) {
            LobbyDrawers.drawFriendsDrawer(g, font, dx, dy, dw, dh, s, friendsTab,
                nextTab -> { friendsTab = nextTab; init(); }, this::submitAddFriend, hits,
                () -> openChatTab(SquadAndChatDrawers.ChatTab.DM), () -> { drawer = ActiveDrawer.NONE; init(); });
        } else if (drawer == ActiveDrawer.SQUAD) {
            SquadAndChatDrawers.drawSquadPanel(g, font, dx, dy, dw, dh, s, hits, () -> { drawer = ActiveDrawer.NONE; init(); });
        } else if (drawer == ActiveDrawer.GUILD) {
            String q = guildSearchInput != null ? guildSearchInput.getValue() : "";
            GuildDrawer.draw(g, font, dx, dy, dw, dh, s, guildTab, q, createGuildApproval,
                () -> createGuildApproval = !createGuildApproval, this::submitCreateGuild,
                () -> openChatTab(SquadAndChatDrawers.ChatTab.GUILD),
                nextTab -> { guildTab = nextTab; init(); }, hits, () -> { drawer = ActiveDrawer.NONE; init(); });
        } else if (drawer == ActiveDrawer.REWARDS) {
            DailyRewardDrawer.draw(g, font, dx, dy, dw, dh, s, rewardTab,
                nextTab -> { rewardTab = nextTab; init(); }, hits, () -> { drawer = ActiveDrawer.NONE; init(); });
        }

        // Player Profile & Stats Card (opens cleanly beside Friends drawer)
        if (s.selectedFriendForDetail != null) {
      int pw = Math.min(224, width - 24);
      int ph = Math.min(162, height - 62);
      int px = drawer == ActiveDrawer.NONE ? dx : Math.min(width - pw - 10, dx + dw + 8);
      if (px < 10) px = (width - pw) / 2;
            LobbyDrawers.drawFriendProfileCard(g, font, px, dy, pw, ph, s, hits,
                () -> openChatTab(SquadAndChatDrawers.ChatTab.DM));
        }

        // Compact Server Selector Dropdown
        if (serverMenuOpen) {
            int sw = Math.min(214, width - 20);
            int sh = 32 + s.servers.size() * 24;
            int sx = width - sw - 10;
            int sy = Math.max(30, height - 56 - sh);
            LobbyDrawers.drawServerDropdown(g, font, sx, sy, sw, s, hits, () -> serverMenuOpen = false);
        }

        // Floating Incoming Squad Invite Toast
        SquadAndChatDrawers.drawFloatingInviteToast(g, font, width, 32, s, hits);

        for (GlassHitbox h : hits) h.draw(g, font, mx, my);
        super.extractRenderState(g, mx, my, dt);
    }
}
