package live.elitecraft.gmate.core.model;

public class GuildMember {
    public final String username;
    public final String userId;
    public GuildRole role;
    public PresenceState presence;
    public int weeklyGlory;
    public boolean inGuildVc;
    public boolean voiceMuted;

    public GuildMember(String username, String userId, GuildRole role, PresenceState presence,
                       int weeklyGlory, boolean inGuildVc) {
        this.username = username;
        this.userId = userId;
        this.role = role;
        this.presence = presence;
        this.weeklyGlory = weeklyGlory;
        this.inGuildVc = inGuildVc;
    }
}
