package live.elitecraft.gmate.core.state;

import java.time.LocalDate;
import java.util.*;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.*;

public class GmateSessionStore {
    public static final long WORLD_CHAT_TTL_MS = 5L * 60L * 1000L;
    public static final long LONG_CHAT_TTL_MS = 7L * 24L * 60L * 60L * 1000L;

    private static final GmateSessionStore INSTANCE = new GmateSessionStore();

    public String username = "Player";
    public boolean authenticated = false;
    public boolean needsPasswordCreate = false;
  public boolean isNewRegistration = false;
  public String menuPreference = "";
  public int selfLoginStreak = 0;
  public boolean selfVerified = false;
  public final List<SmpStatEntry> selfSmpStats = new ArrayList<>();
  public static String formatPlaytime(double mins) { int m = (int) Math.round(Math.max(0.0, mins)); return m >= 60 ? (m / 60) + "h " + (m % 60) + "m" : m + "m"; }

    public String selectedServerId = "elitecraft";
    public boolean autoSwitchIfFull = true;
    public boolean matchStarting = false;
    public String statusBanner = "Ready in Lobby";

    public String roomCode = "";
    public boolean leaderCodeVisible = false;

    public VoiceChannel activeVoiceChannel = VoiceChannel.TEAM;
    public boolean selfMuted = false;

    public String selectedFriendForDetail = null;
    public String activeDmPeer = null;

    public final List<ServerEntry> servers = new ArrayList<>();
    public final List<FriendEntry> friends = new ArrayList<>();
    public final List<FriendRequest> friendRequests = new ArrayList<>();
    public final List<SquadMember> squad = new ArrayList<>();
    public final List<SquadInvite> squadInvites = new ArrayList<>();

    public GuildEntry myGuild = null;
    public final List<GuildEntry> guildDirectory = new ArrayList<>();
    public final Set<String> sentGuildJoinRequests = new HashSet<>();

    public final List<ChatMessage> worldChat = new ArrayList<>();
    public final List<ChatMessage> teamChat = new ArrayList<>();
    public final List<ChatMessage> guildChat = new ArrayList<>();
    public final Map<String, List<ChatMessage>> dmChats = new LinkedHashMap<>();

    private GmateSessionStore() {}

    public static GmateSessionStore get() { return INSTANCE; }

    public boolean isInSquad() { return !squad.isEmpty(); }

    public SquadMember getSelfMember() {
        for (SquadMember m : squad) if (m.username.equalsIgnoreCase(username)) return m;
        return null;
    }

    public boolean isLeader() {
        SquadMember self = getSelfMember();
        return self != null && self.leader;
    }

    public FriendEntry findFriend(String name) {
        if (name == null) return null;
        for (FriendEntry f : friends) if (f.username.equalsIgnoreCase(name)) return f;
        return null;
    }

    public String myGuildTag() { return myGuild != null ? myGuild.tag : ""; }

    public GuildRole myGuildRole() {
        if (myGuild == null) return null;
        GuildMember m = myGuild.findMember(username);
        return m != null ? m.role : null;
    }

    public boolean canManageGuild() {
        GuildRole r = myGuildRole();
        return r != null && r.canManage();
    }

    public boolean canClaimDailyRewardToday() {
        String today = LocalDate.now().toString();
        return !today.equals(GmateConfig.get().lastDailyClaimDate);
    }

    public int nextRewardDayNumber() {
        int s = GmateConfig.get().dailyRewardStreak;
        return (s % 7) + 1;
    }

    public int incomingFriendRequestCount() {
        int c = 0;
        for (FriendRequest r : friendRequests) if (r.incoming) c++;
        return c;
    }

    public int pendingGuildRequestCount() {
        return (myGuild != null && canManageGuild()) ? myGuild.joinRequests.size() : 0;
    }

    public SquadInvite getLatestSquadInvite() {
        purgeExpiredMessages();
        return squadInvites.isEmpty() ? null : squadInvites.get(0);
    }

    private boolean isDuplicate(List<ChatMessage> list, ChatMessage msg) {
        if (msg == null || msg.text == null) return true;
        String txt = msg.text.trim();
        int start = Math.max(0, list.size() - 20);
        for (int i = list.size() - 1; i >= start; i--) {
            ChatMessage m = list.get(i);
            if (m.sender != null && m.sender.equalsIgnoreCase(msg.sender)
                    && m.text != null && m.text.trim().equals(txt)
                    && Math.abs(m.timestampMs - msg.timestampMs) < 12000L) {
                return true;
            }
        }
        return false;
    }

    public void addWorldMessage(ChatMessage msg) { if (!isDuplicate(worldChat, msg)) worldChat.add(msg); purgeExpiredMessages(); }
    public void addTeamMessage(ChatMessage msg) { if (!isDuplicate(teamChat, msg)) teamChat.add(msg); purgeExpiredMessages(); }
    public void addGuildMessage(ChatMessage msg) { if (!isDuplicate(guildChat, msg)) guildChat.add(msg); purgeExpiredMessages(); }

    public void addDmMessage(String peer, ChatMessage msg) {
        if (peer == null || peer.isBlank()) return;
        List<ChatMessage> list = dmChats.computeIfAbsent(peer.trim(), k -> new ArrayList<>());
        if (!isDuplicate(list, msg)) list.add(msg);
        purgeExpiredMessages();
    }

    public List<ChatMessage> getDmMessages(String peer) {
        purgeExpiredMessages();
        if (peer == null || peer.isBlank()) return Collections.emptyList();
        for (Map.Entry<String, List<ChatMessage>> e : dmChats.entrySet()) {
            if (e.getKey().equalsIgnoreCase(peer.trim())) return e.getValue();
        }
        return Collections.emptyList();
    }

    public void purgeExpiredMessages() {
        long now = System.currentTimeMillis();
        long worldCutoff = now - WORLD_CHAT_TTL_MS;
        long longCutoff = now - LONG_CHAT_TTL_MS;

        worldChat.removeIf(m -> m.timestampMs < worldCutoff);
        while (worldChat.size() > 50) worldChat.remove(0);
        teamChat.removeIf(m -> m.timestampMs < longCutoff);
        guildChat.removeIf(m -> m.timestampMs < longCutoff);
        for (List<ChatMessage> list : dmChats.values()) list.removeIf(m -> m.timestampMs < longCutoff);
        squadInvites.removeIf(SquadInvite::isExpired);
    }
}
