package live.elitecraft.gmate.core.model;

public class FriendRequest {
    public final String id;
    public final String username;
  public double playtimeMinutes = 0.0;
  public final java.util.List<SmpStatEntry> smpStats = new java.util.ArrayList<>();
    public final String guildTag;
    public final int playtimeHours;
    public final int smpKills;
    public final int loginStreak;
    public final boolean incoming;
    public final long createdAtMs;

    public FriendRequest(String id, String username, String guildTag, int playtimeHours,
                         int smpKills, int loginStreak, boolean incoming) {
        this.id = id;
        this.username = username;
        this.guildTag = guildTag == null ? "" : guildTag;
        this.playtimeHours = playtimeHours;
        this.smpKills = smpKills;
        this.loginStreak = loginStreak;
        this.incoming = incoming;
        this.createdAtMs = System.currentTimeMillis();
    }
}
