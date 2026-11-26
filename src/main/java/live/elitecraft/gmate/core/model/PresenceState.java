package live.elitecraft.gmate.core.model;

public enum PresenceState {
    ONLINE_LOBBY("In Lobby", 0xFF4ADE80),
    IN_MATCH("In Match", 0xFFFACC15),
    ONLINE_WEB("On Web", 0xFF38BDF8),
    OFFLINE("Offline", 0xFF94A3B8);

    public final String label;
    public final int color;

    PresenceState(String label, int color) {
        this.label = label;
        this.color = color;
    }
}
