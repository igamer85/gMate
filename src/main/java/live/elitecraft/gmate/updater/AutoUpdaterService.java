package live.elitecraft.gmate.updater;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

public final class AutoUpdaterService {
    private static final String CATALOG_URL = "https://api.elitecraft.live/v1/catalog";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();

    public static volatile String latestVersion = "1.0.01";
    public static volatile String downloadUrl = "";
    public static volatile boolean updateAvailable = false;
    public static volatile boolean downloading = false;
    public static volatile String updateStatus = "Click Check Update";

    public static void checkAsync(String currentVersion) {
        updateStatus = "Checking...";
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(CATALOG_URL))
                        .timeout(Duration.ofSeconds(10)).GET().build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
                JsonArray items = root.has("items") ? root.getAsJsonArray("items")
                        : (root.has("mods") ? root.getAsJsonArray("mods") : new JsonArray());
                for (JsonElement el : items) {
                    JsonObject o = el.getAsJsonObject();
                    String slug = o.has("slug") ? o.get("slug").getAsString() : "";
                    if ("gmate".equalsIgnoreCase(slug)) {
                        String ver = o.has("version") ? o.get("version").getAsString().replaceFirst("^v", "") : "";
                        String url = o.has("download_url") ? o.get("download_url").getAsString()
                                : (o.has("downloadUrl") ? o.get("downloadUrl").getAsString() : "");
                        String cur = currentVersion.replaceFirst("^v", "");
                        latestVersion = ver.isEmpty() ? cur : ver;
                        downloadUrl = (url != null && url.startsWith("/")) ? ("https://elitecraft.live" + url) : url;
                        updateAvailable = !ver.isEmpty() && !ver.equalsIgnoreCase(cur) && !url.isEmpty();
                        updateStatus = updateAvailable ? ("Update v" + ver + " available!") : ("Up to date (v" + cur + ")");
                        return;
                    }
                }
                updateStatus = "Up to date (" + currentVersion + ")";
            } catch (Exception e) {
                updateStatus = "Check failed";
            }
        });
    }

    public static void downloadUpdateAsync() {
        if (downloading || !updateAvailable || downloadUrl.isBlank()) return;
        downloading = true;
        updateStatus = "Downloading v" + latestVersion + "...";
        CompletableFuture.runAsync(() -> {
            try {
                Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
                Files.createDirectories(modsDir);
                Path target = modsDir.resolve("gmate-v" + latestVersion + ".jar");
                HttpRequest req = HttpRequest.newBuilder(URI.create(downloadUrl))
                        .timeout(Duration.ofSeconds(60)).header("User-Agent", "gMate/1.0.01").GET().build();
                HttpResponse<Path> res = HTTP.send(req, HttpResponse.BodyHandlers.ofFile(target));
                if (res.statusCode() >= 200 && res.statusCode() < 300 && Files.size(target) > 10000) {
                    updateAvailable = false;
                    updateStatus = "Downloaded! Restart game.";
                } else {
                    Files.deleteIfExists(target);
                    updateStatus = "Download failed (" + res.statusCode() + ")";
                }
            } catch (Exception e) {
                updateStatus = "Error: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            } finally {
                downloading = false;
            }
        });
    }
}
