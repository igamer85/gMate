package live.elitecraft.gmate.core.model;

public class ServerEntry {
    public final String id;
    public final String displayName;
    public final String address;
    public final int pingMs;
    public final int onlinePlayers;
    public final int maxPlayers;
    public final boolean partner;

    public ServerEntry(String id, String displayName, String address, int pingMs,
                       int onlinePlayers, int maxPlayers, boolean partner) {
        this.id = id;
        this.displayName = displayName;
        this.address = address;
        this.pingMs = pingMs;
        this.onlinePlayers = onlinePlayers;
        this.maxPlayers = maxPlayers;
        this.partner = partner;
    }
}
