package live.elitecraft.gmate.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import live.elitecraft.gmate.core.model.LobbyCosmetic;

public class GmateConfig {
    private static final Path CONFIG_PATH = Path.of("config", "gmate", "gmate_config.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static GmateConfig INSTANCE = new GmateConfig();

    public boolean publicStatsEnabled = true, showMoneyInStats = true, lowEndMode = false;
    public boolean showSideChatHud = true, showTeamHud = true, hidePartnerSignupBanner = false;
    public float chatHudScale = 1.0f, chatHudOpacity = 0.78f, teamHudScale = 1.0f, teamHudOpacity = 0.78f;
    public int chatHudX = 8, chatHudY = 120, teamHudX = 8, teamHudY = 48;
    public float masterVoiceVolume = 1.0f;
    public boolean soundUiClick = true, soundFriendAlert = true, soundDmAlert = true, soundSquadAlert = true;
    public boolean useVanillaMenu = false;
  public String savedAuthToken = "", savedAuthUsername = "";
  public String apiBaseUrl = "https://api.elitecraft.live";

    public int dailyRewardStreak = 0;
    public String lastDailyClaimDate = "", equippedCosmeticId = "", equippedHatId = "", equippedCapeId = "";
    public List<String> unlockedCosmetics = new ArrayList<>();

    public GmateConfig() { ensureDefaults(); }

    public void ensureDefaults() {
        if (unlockedCosmetics == null) unlockedCosmetics = new ArrayList<>();
        if (equippedHatId == null) equippedHatId = "";
        if (equippedCapeId == null) equippedCapeId = "";
    if (savedAuthToken == null) savedAuthToken = "";
    if (savedAuthUsername == null) savedAuthUsername = "";
        unlockedCosmetics.removeIf(id -> LobbyCosmetic.byId(id) == null);
        if (!unlockedCosmetics.contains("emote_hiii")) unlockedCosmetics.add("emote_hiii");
        if (!unlockedCosmetics.contains("emote_namaste")) unlockedCosmetics.add("emote_namaste");
        if (!equippedHatId.isEmpty() && LobbyCosmetic.byId(equippedHatId) == null) equippedHatId = "";
        if (!equippedCapeId.isEmpty() && LobbyCosmetic.byId(equippedCapeId) == null) equippedCapeId = "";
        equippedCosmeticId = encodePair(equippedHatId, equippedCapeId);
    }

    public static String encodePair(String hat, String cape) {
        String h = hat == null ? "" : hat.trim(), c = cape == null ? "" : cape.trim();
        return (h.isEmpty() && c.isEmpty()) ? "" : (h + "|" + c);
    }

    public static String parseHat(String enc) {
        if (enc == null || enc.isBlank()) return "";
        if (enc.contains("|")) return enc.split("\\|", -1)[0].trim();
        LobbyCosmetic c = LobbyCosmetic.byId(enc);
        return (c != null && c.category == LobbyCosmetic.Category.HAT) ? c.id : "";
    }

    public static String parseCape(String enc) {
        if (enc == null || enc.isBlank()) return "";
        if (enc.contains("|")) { String[] p = enc.split("\\|", -1); return p.length > 1 ? p[1].trim() : ""; }
        LobbyCosmetic c = LobbyCosmetic.byId(enc);
        return (c != null && c.category == LobbyCosmetic.Category.CAPE) ? c.id : "";
    }

    public static GmateConfig get() { return INSTANCE; }

    public static void load() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                GmateConfig loaded = GSON.fromJson(Files.readString(CONFIG_PATH), GmateConfig.class);
                if (loaded != null) { loaded.ensureDefaults(); INSTANCE = loaded; return; }
            }
        } catch (Throwable ignored) {}
        INSTANCE.ensureDefaults();
    }

    public static void save() {
        try {
            INSTANCE.ensureDefaults();
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (Throwable ignored) {}
    }
}
