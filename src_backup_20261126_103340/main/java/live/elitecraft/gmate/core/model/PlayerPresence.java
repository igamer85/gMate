package live.elitecraft.gmate.core.model;

public enum PlayerPresence {
    IN_LOBBY("In Lobby", 0xFF4ADE80),
    IN_MATCH("In Match", 0xFFFF8C42),
    ONLINE_WEB("Online via Web", 0xFF38BDF8),
    BUSY("Busy", 0xFFF43F5E),
    OFFLINE("Offline", 0xFF94A3B8);

    public final String label;
    public final int color;

    PlayerPresence(String label, int color) {
        this.label = label;
        this.color = color;
    }
}
