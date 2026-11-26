package live.elitecraft.gmate.network;

import java.util.List;
import live.elitecraft.gmate.core.model.GuildEntry;
import live.elitecraft.gmate.core.model.ServerEntry;
import live.elitecraft.gmate.core.model.VoiceChannel;
import live.elitecraft.gmate.core.state.GmateSessionStore;

public interface GmateService {
    void initSampleData(GmateSessionStore s);

    void createSquad();
    void toggleLeaderCodeVisibility();
    void inviteFriend(String username);
    void acceptSquadInvite(String inviteId);
    void declineSquadInvite(String inviteId);
    void kickFromSquad(String username);
    void leaveSquad();
    void toggleReady();

    void sendFriendRequest(String username);
    void acceptFriendRequest(String requestId);
    void declineFriendRequest(String requestId);
    void removeFriend(String username);

    void switchVoiceChannel(VoiceChannel channel);
    void cycleVoiceChannel();
    void toggleSelfMute();
    void toggleMemberMute(String targetName);

    void createGuild(String name, String tag, String slogan, boolean approvalRequired);
    void leaveGuild();
    List<GuildEntry> searchGuilds(String query);
    void requestJoinGuild(String guildId);
    void approveGuildJoinRequest(String requestId);
    void rejectGuildJoinRequest(String requestId);
    void promoteGuildMember(String username);
    void demoteGuildMember(String username);
    void kickGuildMember(String username);
    void transferGuildLeadership(String username);
    void toggleGuildApprovalMode();

    // Daily Rewards & Lobby Cosmetics
    void claimDailyReward();
    void equipCosmetic(String cosmeticId);

    // 4-Channel Chat (World 5m, Team, Guild 7d, DM 7d)
    void sendWorldChat(String raw);
    void sendTeamChat(String raw);
    void sendGuildChat(String raw);
    void sendDirectMessage(String peer, String raw);

    void selectServer(String id);
    void startMatch();
    void stopMatch();
    List<ServerEntry> getServers();

    void sendFeedback(String category, String message);
}
