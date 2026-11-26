package live.elitecraft.gmate.core.model;

import java.util.List;

public class LobbyCosmetic {
    public enum Category {
        EMOTE("Emote"), HAT("3D Hat"), CAPE("3D Cape");
        public final String label;
        Category(String label) { this.label = label; }
    }

    public enum Tier {
        COMMON("Common", 0xFFCBD5E1, 0xFF64748B, false, false),
        RARE("Rare", 0xFF38BDF8, 0xFF0284C7, false, true),
        EPIC("Epic", 0xFFC084FC, 0xFF7E22CE, true, true),
        MYTHIC("Mythic", 0xFFFFC13B, 0xFFEA580C, true, true);
        public final String label;
        public final int color, glowColor;
        public final boolean animatedGlint, floatSparkle;
        Tier(String label, int color, int glowColor, boolean animatedGlint, boolean floatSparkle) {
            this.label = label; this.color = color; this.glowColor = glowColor;
            this.animatedGlint = animatedGlint; this.floatSparkle = floatSparkle;
        }
    }

    public final String id, name, badge, texturePath;
    public final Category category;
    public final Tier tier;
    public final int rewardDay;

    public LobbyCosmetic(String id, String name, Category category, String badge, Tier tier, int rewardDay) {
        this.id = id; this.name = name; this.category = category;
        this.badge = badge; this.texturePath = ""; this.tier = tier; this.rewardDay = rewardDay;
    }

    public boolean isDefaultUnlocked() { return rewardDay == 0; }

    public static final List<LobbyCosmetic> CATALOG = List.of(
        new LobbyCosmetic("emote_hiii", "Hiii", Category.EMOTE, "HI", Tier.COMMON, 0),
        new LobbyCosmetic("emote_namaste", "Namaste", Category.EMOTE, "NM", Tier.COMMON, 0),
        new LobbyCosmetic("emote_salute", "Salute", Category.EMOTE, "SL", Tier.COMMON, 1),
        new LobbyCosmetic("hat_crown", "Royal Crown", Category.HAT, "CR", Tier.RARE, 2),
        new LobbyCosmetic("emote_clap", "Clap Cheer", Category.EMOTE, "CL", Tier.RARE, 3),
        new LobbyCosmetic("cape_obsidian", "Obsidian Cape", Category.CAPE, "OC", Tier.RARE, 4),
        new LobbyCosmetic("hat_wizard", "Arcane Hat", Category.HAT, "WZ", Tier.EPIC, 5),
        new LobbyCosmetic("emote_victory", "Victory Jump", Category.EMOTE, "VJ", Tier.EPIC, 6),
        new LobbyCosmetic("cape_solar", "Solar Cape", Category.CAPE, "SC", Tier.MYTHIC, 7),
        new LobbyCosmetic("hat_halo", "Sunset Halo", Category.HAT, "HL", Tier.MYTHIC, 7)
    );

    public static LobbyCosmetic byId(String id) {
        if (id == null || id.isBlank()) return null;
        for (LobbyCosmetic c : CATALOG) if (c.id.equalsIgnoreCase(id)) return c;
        return null;
    }
}
