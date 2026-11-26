package live.elitecraft.gmate.core.model;

public class ChatMessage {
    public final String sender;
    public final String guildTag;
    public final String text;
    public final boolean system;
    public final long timestampMs;

    public ChatMessage(String sender, String text, boolean system) {
        this(sender, "", text, system, System.currentTimeMillis());
    }

    public ChatMessage(String sender, String text, boolean system, long timestampMs) {
        this(sender, "", text, system, timestampMs);
    }

    public ChatMessage(String sender, String guildTag, String text, boolean system, long timestampMs) {
        this.sender = sender;
        this.guildTag = guildTag == null ? "" : guildTag;
        this.text = text;
        this.system = system;
        this.timestampMs = timestampMs;
    }
}
