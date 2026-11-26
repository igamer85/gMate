package live.elitecraft.gmate.core.model;

public class SquadInvite {
    public final String id;
    public final String fromUsername;
    public final String fromGuildTag;
    public final String serverName;
    public final int currentSize;
    public final long expiresAtMs;

    public SquadInvite(String id, String fromUsername, String fromGuildTag, String serverName, int currentSize) {
        this.id = id;
        this.fromUsername = fromUsername;
        this.fromGuildTag = fromGuildTag == null ? "" : fromGuildTag;
        this.serverName = serverName;
        this.currentSize = currentSize;
        this.expiresAtMs = System.currentTimeMillis() + 45_000L;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() > expiresAtMs;
    }
}
