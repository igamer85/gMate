package live.elitecraft.gmate.core.model;

public class SquadMember {
    public final String username;
    public final String userId;
    public String guildTag;
    public String equippedCosmeticId;
    public boolean leader;
    public boolean onWeb;
    public boolean ready;
    public boolean voiceMuted;

    public SquadMember(String username, String userId, String guildTag, String equippedCosmeticId,
                       boolean leader, boolean onWeb, boolean ready) {
        this.username = username;
        this.userId = userId;
        this.guildTag = guildTag == null ? "" : guildTag;
        this.equippedCosmeticId = equippedCosmeticId == null ? "" : equippedCosmeticId;
        this.leader = leader;
        this.onWeb = onWeb;
        this.ready = ready;
    }
}
