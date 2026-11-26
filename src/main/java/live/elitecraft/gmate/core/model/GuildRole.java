package live.elitecraft.gmate.core.model;

public enum GuildRole {
    LEADER("Leader", 3, 0xFFFFB703),
    ACTING_LEADER("Acting Leader", 2, 0xFFFF7B3A),
    OFFICER("Officer", 1, 0xFF38BDF8),
    MEMBER("Member", 0, 0xFFE2E8F0);

    public final String label;
    public final int rank;
    public final int color;

    GuildRole(String label, int rank, int color) {
        this.label = label;
        this.rank = rank;
        this.color = color;
    }

    public boolean canManage() {
        return this.rank >= OFFICER.rank;
    }
}
