package live.elitecraft.gmate.core.model;

public class FriendEntry {
    public final String username;
  public double playtimeMinutes = 0.0;
  public final java.util.List<SmpStatEntry> smpStats = new java.util.ArrayList<>();
    public final String userId;
    public PresenceState presence;
    public String moneyDisplay;
    public int playtimeHours;
    public int smpKills;
    public int loginStreak;
    public String statusNote;
    public String guildTag;
    public String equippedCosmeticId;
    public boolean accountVerified;
    public boolean friendVerified;
    public boolean voiceMuted;

    public FriendEntry(String username, String userId, PresenceState presence, String moneyDisplay,
                       int playtimeHours, int smpKills, int loginStreak, String statusNote,
                       String guildTag, String equippedCosmeticId,
                       boolean accountVerified, boolean friendVerified) {
        this.username = username;
        this.userId = userId;
        this.presence = presence;
        this.moneyDisplay = moneyDisplay;
        this.playtimeHours = playtimeHours;
        this.smpKills = smpKills;
        this.loginStreak = loginStreak;
        this.statusNote = statusNote;
        this.guildTag = guildTag == null ? "" : guildTag;
        this.equippedCosmeticId = equippedCosmeticId == null ? "" : equippedCosmeticId;
        this.accountVerified = accountVerified;
        this.friendVerified = friendVerified;
    }
}
