package live.elitecraft.gmate.core.model;

import java.util.ArrayList;
import java.util.List;

public class GuildEntry {
    public final String id;
    public String name;
    public String tag;
    public String slogan;
    public int level;
    public int glory;
    public int maxMembers;
    public boolean approvalRequired;
    public final List<GuildMember> members = new ArrayList<>();
    public final List<GuildJoinRequest> joinRequests = new ArrayList<>();

    public GuildEntry(String id, String name, String tag, String slogan, int level,
                      int glory, int maxMembers, boolean approvalRequired) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.slogan = slogan;
        this.level = level;
        this.glory = glory;
        this.maxMembers = maxMembers;
        this.approvalRequired = approvalRequired;
    }

    public int onlineCount() {
        int c = 0;
        for (GuildMember m : members) {
            if (m.presence != PresenceState.OFFLINE) c++;
        }
        return c;
    }

    public GuildMember findMember(String username) {
        for (GuildMember m : members) {
            if (m.username.equalsIgnoreCase(username)) return m;
        }
        return null;
    }
}
