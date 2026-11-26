import java.nio.file.*;

public class PatchLobby {
    public static void main(String[] args) throws Exception {
        Path p = Path.of("src/main/java/live/elitecraft/gmate/ui/screen/GmateLobbyScreen.java");
        String s = Files.readString(p);

        s = s.replace(
            "import live.elitecraft.gmate.ui.panel.GlassHitbox;",
            "import live.elitecraft.gmate.ui.panel.DailyRewardDrawer;\nimport live.elitecraft.gmate.ui.panel.GlassHitbox;"
        );
        s = s.replace(
            "private enum ActiveDrawer { NONE, FRIENDS, SQUAD, GUILD }",
            "private enum ActiveDrawer { NONE, FRIENDS, SQUAD, GUILD, REWARDS }"
        );
        s = s.replace(
            "private GuildDrawer.GuildTab guildTab = GuildDrawer.GuildTab.OVERVIEW;",
            "private GuildDrawer.GuildTab guildTab = GuildDrawer.GuildTab.OVERVIEW;\n    private DailyRewardDrawer.RewardTab rewardTab = DailyRewardDrawer.RewardTab.DAILY;"
        );
        s = s.replace(
            "case GUILD -> \"Message guild...\";",
            "case TEAM -> \"Message squad...\";\n                case GUILD -> \"Message guild...\";"
        );
        s = s.replace(
            "case GUILD -> GmateClient.net().sendGuildChat(text);",
            "case TEAM -> GmateClient.net().sendTeamChat(text);\n            case GUILD -> GmateClient.net().sendGuildChat(text);"
        );

        String oldDock = """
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
        ly += 24;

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
        hits.add(new GlassHitbox(8, ly, dockW, 15, "Quit", GlassHitbox.Style.DANGER, true, () -> minecraft.stop()));""";

        String newDock = """
        // Left Tactical Dock (clean compact layout + Rewards + badges)
        int ly = 32, dockW = 72;
        hits.add(new GlassHitbox(8, ly, dockW, 17, "Friends", "icons/icon_friends.png",
            drawer == ActiveDrawer.FRIENDS ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY,
            true, false, s.incomingFriendRequestCount(), () -> setDrawer(ActiveDrawer.FRIENDS)));
        ly += 19;
        hits.add(new GlassHitbox(8, ly, dockW, 17, "Squad", GmateAssets.iconCrown(),
            drawer == ActiveDrawer.SQUAD ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY,
            true, false, s.isInSquad() ? 0 : s.squadInvites.size(), () -> setDrawer(ActiveDrawer.SQUAD)));
        ly += 19;
        hits.add(new GlassHitbox(8, ly, dockW, 17, "Guild", "icons/icon_team.png",
            drawer == ActiveDrawer.GUILD ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY,
            true, false, s.pendingGuildRequestCount(), () -> setDrawer(ActiveDrawer.GUILD)));
        ly += 19;
        hits.add(new GlassHitbox(8, ly, dockW, 17, "Rewards", "icons/icon_gift.png",
            drawer == ActiveDrawer.REWARDS ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.SECONDARY,
            true, false, s.canClaimDailyRewardToday() ? 1 : 0, () -> setDrawer(ActiveDrawer.REWARDS)));
        ly += 21;

        GlassHitbox.Style vcStyle = switch (s.activeVoiceChannel) {
            case TEAM -> GlassHitbox.Style.SUCCESS;
            case GUILD -> GlassHitbox.Style.ACCENT_CYAN;
            default -> GlassHitbox.Style.TAB;
        };
        hits.add(new GlassHitbox(8, ly, dockW, 16, s.activeVoiceChannel.label, null, vcStyle, true,
            () -> GmateClient.net().cycleVoiceChannel()));
        ly += 18;
        hits.add(new GlassHitbox(8, ly, dockW, 16, s.selfMuted ? "Muted" : "Mic On",
            s.selfMuted ? "icons/icon_mic_off.png" : "icons/icon_mic_on.png",
            s.selfMuted ? GlassHitbox.Style.DANGER : GlassHitbox.Style.SUCCESS, true,
            () -> GmateClient.net().toggleSelfMute()));
        ly += 20;

        int hw = (dockW - 2) / 2;
        if (!s.isInSquad()) {
            hits.add(new GlassHitbox(8, ly, hw, 15, "Solo", GlassHitbox.Style.TAB, true, () -> McUiBridge.openSingleplayer(this)));
            hits.add(new GlassHitbox(10 + hw, ly, hw, 15, "Multi", GlassHitbox.Style.TAB, true, () -> McUiBridge.openMultiplayer(this)));
            ly += 17;
        }
        hits.add(new GlassHitbox(8, ly, hw, 15, "MC", GlassHitbox.Style.TAB, true, () -> McUiBridge.openMcOptions(this)));
        hits.add(new GlassHitbox(10 + hw, ly, hw, 15, "Quit", GlassHitbox.Style.DANGER, true, () -> minecraft.stop()));""";

        if (!s.contains(oldDock)) throw new IllegalStateException("oldDock mismatch!");
        s = s.replace(oldDock, newDock);

        s = s.replace(
            "buildControls(s, c);",
            "if (chatTab == SquadAndChatDrawers.ChatTab.TEAM && !s.isInSquad()) chatTab = SquadAndChatDrawers.ChatTab.WORLD;\n        buildControls(s, c);"
        );
        s = s.replace(
            "nextTab -> { guildTab = nextTab; init(); }, hits, () -> { drawer = ActiveDrawer.NONE; init(); });\n        }",
            "nextTab -> { guildTab = nextTab; init(); }, hits, () -> { drawer = ActiveDrawer.NONE; init(); });\n        } else if (drawer == ActiveDrawer.REWARDS) {\n            DailyRewardDrawer.draw(g, font, dx, dy, dw, dh, s, rewardTab,\n                nextTab -> rewardTab = nextTab, hits, () -> { drawer = ActiveDrawer.NONE; init(); });\n        }"
        );

        Files.writeString(p, s);
        System.out.println("STEP 1 OK: GmateLobbyScreen patched!");
    }
}
