package live.elitecraft.gmate.core.model;

public class GuildJoinRequest {
    public final String id;
    public final String username;
    public final int playtimeHours;
    public final int smpKills;
    public final String note;
    public final long createdAtMs;

    public GuildJoinRequest(String id, String username, int playtimeHours, int smpKills, String note) {
        this.id = id;
        this.username = username;
        this.playtimeHours = playtimeHours;
        this.smpKills = smpKills;
        this.note = note == null ? "" : note;
        this.createdAtMs = System.currentTimeMillis();
    }
}
