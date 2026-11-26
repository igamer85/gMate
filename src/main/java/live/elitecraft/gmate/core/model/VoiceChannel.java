package live.elitecraft.gmate.core.model;

public enum VoiceChannel {
    OFF("VC: OFF", 0xFF94A3B8),
    TEAM("Team VC", 0xFF4ADE80),
    GUILD("Guild VC", 0xFF38BDF8);

    public final String label;
    public final int color;

    VoiceChannel(String label, int color) {
        this.label = label;
        this.color = color;
    }
}
