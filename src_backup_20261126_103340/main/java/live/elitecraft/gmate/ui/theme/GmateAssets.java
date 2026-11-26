package live.elitecraft.gmate.ui.theme;

import java.nio.file.Files;
import java.nio.file.Path;

public final class GmateAssets {
    private static final Path BASE_DIR = Path.of("config", "gmate", "assets");

    private GmateAssets() {}

    public static Path resolveAsset(String relativeName) {
        Path direct = BASE_DIR.resolve(relativeName);
        if (Files.exists(direct)) return direct;
        Path pngPack = BASE_DIR.resolve("01_clean_editable_assets").resolve("png").resolve(relativeName);
        if (Files.exists(pngPack)) return pngPack;
        return direct;
    }

    public static boolean exists(String relativeName) {
        return Files.exists(resolveAsset(relativeName));
    }

    public static String lobbySoloBg() { return "lobby_solo_bg.png"; }
    public static String lobbyTeamBg() { return "lobby_team_bg.png"; }
    public static String lobbySunsetBg() { return "lobby_solo_bg.png"; }
    public static String sunGlow() { return "sun_glow.png"; }
    public static String iconCrown() { return "icons/icon_crown.png"; }
    public static String iconDm() { return "icons/icon_dm.png"; }
    public static String iconServer() { return "icons/icon_server.png"; }
    public static String iconEyeShow() { return "icons/icon_eye_show.png"; }
    public static String iconEyeHide() { return "icons/icon_eye_hide.png"; }
    public static String iconPartner() { return "icons/icon_partner.png"; }
    public static String serverDropdownPanel() { return "panels/server_dropdown_panel.png"; }
    public static String friendStatsCard() { return "slots/friend_stats_card.png"; }
    public static String toggleOn() { return "slots/toggle_on.png"; }
    public static String toggleOff() { return "slots/toggle_off.png"; }
}
