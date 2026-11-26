package live.elitecraft.gmate.network;

import com.google.gson.*;
import java.net.URI;
import live.elitecraft.gmate.core.model.SmpStatEntry;
import net.minecraft.client.Minecraft;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.ChatMessage;
import live.elitecraft.gmate.core.model.FriendEntry;
import live.elitecraft.gmate.core.model.FriendRequest;
import live.elitecraft.gmate.core.model.GuildEntry;
import live.elitecraft.gmate.core.model.GuildJoinRequest;
import live.elitecraft.gmate.core.model.GuildMember;
import live.elitecraft.gmate.core.model.GuildRole;
import live.elitecraft.gmate.core.model.LobbyCosmetic;
import live.elitecraft.gmate.core.model.PresenceState;
import live.elitecraft.gmate.core.model.ServerEntry;
import live.elitecraft.gmate.core.model.SquadInvite;
import live.elitecraft.gmate.core.model.SquadMember;
import live.elitecraft.gmate.core.model.VoiceChannel;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.voice.VoiceChatEngine;

public class LiveNetworkAdapter implements GmateService {
    public static final String API_BASE = "https://api.elitecraft.live";
    public static final String WS_BASE = "wss://api.elitecraft.live";
    private static final int MAX_GUILD_MEMBERS = 15;
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RNG = new SecureRandom();

    private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8))
        .build();
    private final ExecutorService pool = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "gmate-live-net");
        t.setDaemon(true);
        return t;
    });

    private volatile GmateSessionStore session;
    private volatile String authToken = "";
    private volatile String activePassword = "";
    private volatile List<ServerEntry> cachedServers = Collections.emptyList();
    private volatile WebSocket worldWs;
    private volatile WebSocket squadWs;
    private volatile WebSocket guildWs;

    @Override
    public void initSampleData(GmateSessionStore s) {
        this.session = s;
        if (s != null) {
            clearSessionState(s);
            ensureDefaultLiveServer(s);
            s.activeVoiceChannel = VoiceChannel.TEAM;
            s.statusBanner = s.canClaimDailyRewardToday() ? "Daily Reward ready to claim!" : "Connected to EliteCraft Live";
        }
        VoiceChatEngine.setAudioSender(this::sendVoiceAudioFrame);
        pool.execute(this::refreshServersRemote);
    }

    public void onUsernameUpdated(String newUsername) {
    this.authToken = "";
    closeSocket(this.worldWs); this.worldWs = null;
    closeSocket(this.squadWs); this.squadWs = null;
    closeSocket(this.guildWs); this.guildWs = null;
    GmateSessionStore s = this.session;
    if (s != null) s.authenticated = false;
  }

  public void authenticateWithPassword(String password) {
        if (password != null && !password.isBlank()) {
            this.activePassword = password.trim();
            this.authToken = "";
            pool.execute(() -> { authenticatePlayer(); hydrateAccountState(); });
        }
    }

    private void clearSessionState(GmateSessionStore s) {
        synchronized (s.friends) { s.friends.clear(); }
        synchronized (s.friendRequests) { s.friendRequests.clear(); }
        synchronized (s.squad) { s.squad.clear(); }
        synchronized (s.squadInvites) { s.squadInvites.clear(); }
        synchronized (s.guildDirectory) { s.guildDirectory.clear(); }
        synchronized (s.worldChat) { s.worldChat.clear(); }
        synchronized (s.teamChat) { s.teamChat.clear(); }
        synchronized (s.guildChat) { s.guildChat.clear(); }
        live.elitecraft.gmate.ui.theme.GmateSounds.playDmAlert();
        synchronized (s.dmChats) { s.dmChats.clear(); }
        s.myGuild = null;
        s.roomCode = "";
    }

    private void ensureDefaultLiveServer(GmateSessionStore s) {
        ServerEntry defaultSrv = new ServerEntry(
            "elitecraft",
            "EliteCraft SMP",
            "play.elitecraft.live:20047",
            24,
            0,
            100,
            false
        );
        synchronized (s.servers) {
            if (s.servers.isEmpty()) s.servers.add(defaultSrv);
            if (s.selectedServerId == null || s.selectedServerId.isBlank()) {
                s.selectedServerId = defaultSrv.id;
            }
        }
    }

    private synchronized void authenticatePlayer() {}

  private static String jStr(JsonObject o, String k) { return (o != null && o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsString() : ""; }
  private static int jInt(JsonObject o, String k, int d) { try { return (o != null && o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsInt() : d; } catch (Exception e) { return d; } }
  private static double jDbl(JsonObject o, String k, double d) { try { return (o != null && o.has(k) && !o.get(k).isJsonNull()) ? o.get(k).getAsDouble() : d; } catch (Exception e) { return d; } }
  private static boolean jBool(JsonObject o, String k) { try { return o != null && o.has(k) && !o.get(k).isJsonNull() && (o.get(k).getAsBoolean() || o.get(k).getAsInt() == 1); } catch (Exception e) { return false; } }

  private static List<SmpStatEntry> parseSmpStats(JsonObject o) {
    List<SmpStatEntry> out = new ArrayList<>();
    if (o == null || !o.has("smpStats") || !o.get("smpStats").isJsonArray()) return out;
    for (JsonElement el : o.getAsJsonArray("smpStats")) {
      if (!el.isJsonObject()) continue;
      JsonObject r = el.getAsJsonObject();
      out.add(new SmpStatEntry(jStr(r, "serverId"), jStr(r, "serverName"), jDbl(r, "playtimeMinutes", 0.0), jInt(r, "smpKills", 0), jStr(r, "balance")));
    }
    return out;
  }

  private void applySelfUserJson(GmateSessionStore s, JsonObject u) {
    if (s == null || u == null) return;
    GmateConfig c = GmateConfig.get();
    s.selfLoginStreak = jInt(u, "loginStreak", 0);
    s.selfVerified = jBool(u, "verified");
    s.menuPreference = jStr(u, "menuPreference").trim().toUpperCase();
    if ("VANILLA".equals(s.menuPreference)) c.useVanillaMenu = true;
    else if ("LOBBY".equals(s.menuPreference)) c.useVanillaMenu = false;
    c.dailyRewardStreak = s.selfLoginStreak;
    String ldc = jStr(u, "lastDailyClaim");
    if (!ldc.isEmpty()) c.lastDailyClaimDate = ldc;
    if (u.has("unlockedCosmetics") && u.get("unlockedCosmetics").isJsonArray()) {
      for (JsonElement e : u.getAsJsonArray("unlockedCosmetics")) {
        String id = e.getAsString();
        if (!c.unlockedCosmetics.contains(id)) c.unlockedCosmetics.add(id);
      }
    }
    String eq = jStr(u, "equippedCosmetic");
    if (!eq.isEmpty()) { c.equippedHatId = GmateConfig.parseHat(eq); c.equippedCapeId = GmateConfig.parseCape(eq); c.equippedCosmeticId = eq; }
    synchronized (s.selfSmpStats) { s.selfSmpStats.clear(); s.selfSmpStats.addAll(parseSmpStats(u)); }
    GmateConfig.save();
  }

  public void loginWithPasswordAsync(String password, java.util.function.BiConsumer<Boolean, String> cb) {
    pool.execute(() -> {
      GmateSessionStore s = this.session != null ? this.session : GmateSessionStore.get();
      this.session = s;
      try {
        String payload = "{\"username\":\"" + jsonEscape(s.username.trim()) + "\",\"password\":\"" + jsonEscape(password.trim()) + "\"}";
        HttpRequest req = HttpRequest.newBuilder().uri(URI.create(API_BASE + "/v1/auth/login")).timeout(Duration.ofSeconds(10))
          .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(payload)).build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
        String tok = jStr(root, "token");
        if (res.statusCode() == 200 && jBool(root, "ok") && !tok.isEmpty()) {
          this.authToken = tok;
          GmateConfig c = GmateConfig.get();
          c.savedAuthToken = tok; c.savedAuthUsername = s.username.trim();
          s.isNewRegistration = jBool(root, "isNewUser");
          if (root.has("user") && root.get("user").isJsonObject()) applySelfUserJson(s, root.getAsJsonObject("user"));
          s.authenticated = true;
          connectWorldSocket();
          pool.execute(this::hydrateAccountState);
          Minecraft.getInstance().execute(() -> cb.accept(true, ""));
        } else {
          this.authToken = ""; s.authenticated = false;
          String msg = jStr(root, "error");
          if (msg.isEmpty()) msg = res.statusCode() == 401 ? "Wrong password" : ("Login failed (" + res.statusCode() + ")");
          String fMsg = msg;
          Minecraft.getInstance().execute(() -> cb.accept(false, fMsg));
        }
      } catch (Exception e) {
        Minecraft.getInstance().execute(() -> cb.accept(false, "Network error. Try again."));
      }
    });
  }

  public void tryResumeSavedSessionAsync(java.util.function.Consumer<Boolean> cb) {
    pool.execute(() -> {
      GmateSessionStore s = this.session != null ? this.session : GmateSessionStore.get();
      this.session = s;
      GmateConfig c = GmateConfig.get();
      if (c.savedAuthToken == null || c.savedAuthToken.isBlank() || !s.username.equalsIgnoreCase(c.savedAuthUsername)) {
        Minecraft.getInstance().execute(() -> cb.accept(false)); return;
      }
      try {
        HttpRequest req = HttpRequest.newBuilder().uri(URI.create(API_BASE + "/v1/auth/me")).timeout(Duration.ofSeconds(8))
          .header("Authorization", "Bearer " + c.savedAuthToken).GET().build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 200) {
          JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
          this.authToken = c.savedAuthToken;
          s.isNewRegistration = false;
          if (root.has("user") && root.get("user").isJsonObject()) applySelfUserJson(s, root.getAsJsonObject("user"));
          s.authenticated = true;
          connectWorldSocket();
          pool.execute(this::hydrateAccountState);
          Minecraft.getInstance().execute(() -> cb.accept(true));
          return;
        }
      } catch (Exception ignored) {}
      c.savedAuthToken = ""; GmateConfig.save(); s.authenticated = false;
      Minecraft.getInstance().execute(() -> cb.accept(false));
    });
  }

  public void saveMenuPreference(boolean vanilla) {
    String pref = vanilla ? "VANILLA" : "LOBBY";
    GmateConfig c = GmateConfig.get(); c.useVanillaMenu = vanilla; GmateConfig.save();
    GmateSessionStore s = GmateSessionStore.get(); s.menuPreference = pref; s.isNewRegistration = false;
    postAuthedJson("/v1/auth/preferences", "{\"menuPreference\":\"" + pref + "\"}");
  }

  public void logout(String reason) {
    String oldTok = this.authToken;
    this.authToken = "";
    GmateConfig c = GmateConfig.get(); c.savedAuthToken = ""; GmateConfig.save();
    GmateSessionStore s = this.session != null ? this.session : GmateSessionStore.get();
    s.authenticated = false;
    closeSocket(this.worldWs); this.worldWs = null;
    closeSocket(this.squadWs); this.squadWs = null;
    closeSocket(this.guildWs); this.guildWs = null;
    if (reason == null && oldTok != null && !oldTok.isEmpty()) {
      pool.execute(() -> { try { http.send(HttpRequest.newBuilder().uri(URI.create(API_BASE + "/v1/auth/logout")).timeout(Duration.ofSeconds(5)).header("Authorization", "Bearer " + oldTok).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding()); } catch (Exception ignored) {} });
    }
    String msg = reason == null ? "" : reason;
    Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.setScreen(new live.elitecraft.gmate.ui.screen.AuthScreen(msg)));
  }

  public void refreshSelfProfile() {
    pool.execute(() -> {
      String body = getAuthedJson("/v1/auth/me");
      if (body.isEmpty()) return;
      try {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        if (root.has("user") && root.get("user").isJsonObject()) applySelfUserJson(GmateSessionStore.get(), root.getAsJsonObject("user"));
      } catch (Exception ignored) {}
    });
  }
  private void refreshServersRemote() {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(API_BASE + "/v1/servers"))
                .timeout(Duration.ofSeconds(8))
                .GET()
                .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return;
            List<ServerEntry> parsed = parseServersJson(res.body());
            if (!parsed.isEmpty()) {
                this.cachedServers = parsed;
                GmateSessionStore s = this.session;
                if (s != null) {
                    synchronized (s.servers) {
                        s.servers.clear();
                        s.servers.addAll(parsed);
                        boolean found = false;
                        for (ServerEntry srv : parsed) if (srv.id.equals(s.selectedServerId)) found = true;
                        if (!found) s.selectedServerId = parsed.get(0).id;
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("[gMate] /v1/servers error: " + e.getMessage());
        }
    }

    private void connectWorldSocket() {
        GmateSessionStore s = this.session;
        if (s == null || s.username == null || s.username.isBlank()) return;
        try {
            closeSocket(this.worldWs);
            String u = URLEncoder.encode(s.username.trim(), StandardCharsets.UTF_8);
            String g = URLEncoder.encode((s.myGuild != null && s.myGuild.tag != null) ? s.myGuild.tag : "", StandardCharsets.UTF_8);
            URI uri = URI.create(WS_BASE + "/v1/ws/world?u=" + u + "&g=" + g + "&t=" + URLEncoder.encode(this.authToken == null ? "" : this.authToken, StandardCharsets.UTF_8));
            http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(8)).buildAsync(uri, new WebSocket.Listener() {
                private final StringBuilder buf = new StringBuilder();
                @Override
                public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                    buf.append(data);
                    if (last) { handleWorldSocketMessage(buf.toString()); buf.setLength(0); }
                    ws.request(1);
                    return null;
                }
                @Override
                public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
                    if (worldWs == ws) worldWs = null;
                    return null;
                }
                @Override
                public void onError(WebSocket ws, Throwable error) {
                    if (worldWs == ws) worldWs = null;
                }
            }).whenComplete((ws, err) -> {
                if (err == null && ws != null) this.worldWs = ws;
            });
        } catch (Exception e) {
            System.out.println("[gMate] World WS init error: " + e.getMessage());
        }
    }

    private void connectSquadSocket(String squadCode) {
        GmateSessionStore s = this.session;
        if (s == null || squadCode == null || squadCode.isBlank()) return;
        try {
            closeSocket(this.squadWs);
            String u = URLEncoder.encode(s.username.trim(), StandardCharsets.UTF_8);
            String g = URLEncoder.encode((s.myGuild != null && s.myGuild.tag != null) ? s.myGuild.tag : "", StandardCharsets.UTF_8);
            String tok = URLEncoder.encode(this.authToken == null ? "" : this.authToken.trim(), StandardCharsets.UTF_8);
            URI uri = URI.create(WS_BASE + "/v1/ws/squad/" + URLEncoder.encode(squadCode.trim(), StandardCharsets.UTF_8) + "?u=" + u + "&g=" + g + "&t=" + tok);
            http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(8)).buildAsync(uri, new WebSocket.Listener() {
                private final StringBuilder buf = new StringBuilder();
                @Override
                public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                    buf.append(data);
                    if (last) { handleSquadSocketMessage(buf.toString()); buf.setLength(0); }
                    ws.request(1);
                    return null;
                }
                @Override
                public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
                    if (squadWs == ws) squadWs = null;
                    return null;
                }
                @Override
                public void onError(WebSocket ws, Throwable error) {
                    if (squadWs == ws) squadWs = null;
                }
            }).whenComplete((ws, err) -> {
                if (err == null && ws != null) {
                    this.squadWs = ws;
                    VoiceChatEngine.syncCaptureState();
                }
            });
        } catch (Exception e) {
            System.out.println("[gMate] Squad WS error: " + e.getMessage());
        }
    }

    private void connectGuildSocket(String guildId) {
        if (guildId == null || guildId.isBlank()) return;
        GmateSessionStore s = this.session;
        if (s == null || s.username == null || s.username.isBlank()) return;
        if (this.guildWs != null) return;
        try {
            String u = URLEncoder.encode(s.username.trim(), StandardCharsets.UTF_8);
            String tok = URLEncoder.encode(this.authToken == null ? "" : this.authToken.trim(), StandardCharsets.UTF_8);
            URI uri = URI.create(WS_BASE + "/v1/ws/guild/" + URLEncoder.encode(guildId.trim(), StandardCharsets.UTF_8) + "?u=" + u + "&username=" + u + "&t=" + tok);
            http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(8)).buildAsync(uri, new WebSocket.Listener() {
                private final StringBuilder buf = new StringBuilder();
                @Override
                public void onOpen(WebSocket ws) {
                    guildWs = ws;
                    VoiceChatEngine.syncCaptureState();
                    ws.request(1);
                }
                @Override
                public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                    buf.append(data);
                    if (last) {
                        handleGuildSocketMessage(buf.toString());
                        buf.setLength(0);
                    }
                    ws.request(1);
                    return null;
                }
                @Override
                public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
                    if (guildWs == ws) guildWs = null;
                    return null;
                }
                @Override
                public void onError(WebSocket ws, Throwable error) {
                    if (guildWs == ws) guildWs = null;
                }
            });
        } catch (Throwable ignored) {}
    }

    private void handleWorldSocketMessage(String rawJson) {
        GmateSessionStore s = this.session;
        if (s == null || rawJson == null) return;
        String type = extractJsonString(rawJson, "type");
        if ("SESSION_REPLACED".equals(type)) { logout("Logged in on another device"); return; } else if ("WORLD_INIT".equals(type)) {
            List<ChatMessage> loaded = new ArrayList<>();
            Matcher m = Pattern.compile("\\{[^{}]*\"sender\"\\s*:\\s*\"[^\"]+\"[^{}]*\\}").matcher(rawJson);
            while (m.find()) {
                String obj = m.group();
                String sender = extractJsonString(obj, "sender");
                String tag = extractJsonString(obj, "guildTag");
                String text = extractJsonString(obj, "text");
                long ts = extractJsonLong(obj, "ts", System.currentTimeMillis());
                if (!sender.isEmpty() && !text.isEmpty()) loaded.add(new ChatMessage(sender, tag, text, false, ts));
            }
            synchronized (s.worldChat) {
                s.worldChat.clear();
                for (ChatMessage cm : loaded) s.addWorldMessage(cm);
            }
        } else if ("WORLD_CHAT".equals(type)) {
            String sender = extractJsonString(rawJson, "sender");
            String tag = extractJsonString(rawJson, "guildTag");
            String text = extractJsonString(rawJson, "text");
            long ts = extractJsonLong(rawJson, "ts", System.currentTimeMillis());
            if (!sender.isEmpty() && !text.isEmpty()) {
                synchronized (s.worldChat) { s.addWorldMessage(new ChatMessage(sender, tag, text, false, ts)); }
            }
        }
    }

    private void handleSquadSocketMessage(String rawJson) {
        GmateSessionStore s = this.session;
        if (s == null || rawJson == null) return;
        String type = extractJsonString(rawJson, "type");
        if ("EMOTE".equals(type)) {
            String f = extractJsonString(rawJson, "from"), e = extractJsonString(rawJson, "emoteId");
            if (!f.isEmpty() && !f.equalsIgnoreCase(s.username)) live.elitecraft.gmate.ui.stage.SquadStageRenderer.onRemoteEmote(f, e);
        } else if ("VC_AUDIO".equals(type)) {
            VoiceChatEngine.playIncomingPcm(extractJsonString(rawJson, "from"), extractJsonString(rawJson, "pcm"));
        } else if ("TEAM_CHAT".equals(type)) {
            String sender = extractJsonString(rawJson, "sender");
            String tag = extractJsonString(rawJson, "guildTag");
            String text = extractJsonString(rawJson, "text");
            long ts = extractJsonLong(rawJson, "ts", System.currentTimeMillis());
            if (!sender.isEmpty() && !text.isEmpty()) {
                synchronized (s.teamChat) { s.addTeamMessage(new ChatMessage(sender, tag, text, false, ts)); } if (!sender.equalsIgnoreCase(s.username)) live.elitecraft.gmate.ui.theme.GmateSounds.playSquadAlert();
            }
        } else if ("SQUAD_STATE".equals(type)) {
            // VC_POPUP_SYNC
            java.util.List<String> prevN = new java.util.ArrayList<>();
            synchronized (s.squad) { for (SquadMember sm : s.squad) prevN.add(sm.username); }
            List<SquadMember> synced = new ArrayList<>();
            Matcher m = Pattern.compile("\\{[^{}]*\"username\"\\s*:\\s*\"[^\"]+\"[^{}]*\\}").matcher(rawJson);
            int idx = 0;
            while (m.find()) {
                String obj = m.group();
                String uname = extractJsonString(obj, "username");
                if (uname.isEmpty()) continue;
                String gtag = extractJsonString(obj, "guildTag");
                boolean rdy = obj.contains("\"ready\":true");
                boolean mut = obj.contains("\"muted\":true");
                boolean ldr = (idx == 0);
                String cos = uname.equalsIgnoreCase(s.username) ? GmateConfig.get().equippedCosmeticId : "";
                synced.add(new SquadMember(uname, "u-" + uname.toLowerCase(), gtag, cos, ldr, mut, rdy));
                idx++;
            }
            if (!synced.isEmpty()) {
                synchronized (s.squad) {
                    s.squad.clear();
                    s.squad.addAll(synced);
                }
            }
        } else if ("LAUNCH_SERVER".equals(type)) {
            String addr = extractJsonString(rawJson, "address");
            if (!addr.isEmpty()) s.statusBanner = "Squad launching " + addr;
        }
    }

    private void handleGuildSocketMessage(String rawJson) {
        GmateSessionStore s = this.session;
        if (s == null || rawJson == null) return;
        String type = extractJsonString(rawJson, "type");
        if ("VC_AUDIO".equals(type)) {
            VoiceChatEngine.playIncomingPcm(extractJsonString(rawJson, "from"), extractJsonString(rawJson, "pcm"));
        } else if ("GUILD_VC_STATE".equals(type) && s.myGuild != null) {
            for (GuildMember gm : s.myGuild.members) {
                gm.inGuildVc = rawJson.contains("\"" + gm.username + "\"");
            }
        } else if ("GUILD_CHAT".equals(type)) {
            String sender = extractJsonString(rawJson, "sender");
            String tag = extractJsonString(rawJson, "guildTag");
            String text = extractJsonString(rawJson, "text");
            long ts = extractJsonLong(rawJson, "ts", System.currentTimeMillis());
            if (!sender.isEmpty() && !text.isEmpty()) {
                synchronized (s.guildChat) { s.addGuildMessage(new ChatMessage(sender, tag, text, false, ts)); }
            }
        }
    }

    public void refreshGuildChatRemote() {
        pool.execute(() -> {
            GmateSessionStore s = this.session;
            if (s == null) return;
            try {
                if (authToken.isEmpty()) authenticatePlayer();
                if (authToken.isEmpty()) return;
                HttpRequest req = HttpRequest.newBuilder().uri(URI.create(API_BASE + "/v1/chat/guild"))
                    .timeout(Duration.ofSeconds(8)).header("Authorization", "Bearer " + authToken).GET().build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() != 200) return;
                List<ChatMessage> loaded = new ArrayList<>();
                Matcher m = Pattern.compile("\\{[^{}]*\"sender_name\"\\s*:\\s*\"[^\"]+\"[^{}]*\\}").matcher(res.body());
                while (m.find()) {
                    String obj = m.group();
                    String sender = extractJsonString(obj, "sender_name");
                    String tag = extractJsonString(obj, "guild_tag");
                    String text = extractJsonString(obj, "text");
                    boolean sys = extractJsonInt(obj, "is_system", 0) == 1;
                    long ts = extractJsonLong(obj, "created_at", System.currentTimeMillis());
                    if (!sender.isEmpty() && !text.isEmpty()) loaded.add(new ChatMessage(sender, tag, text, sys, ts));
                }
                synchronized (s.guildChat) {
                    s.guildChat.clear();
                    for (ChatMessage cm : loaded) s.addGuildMessage(cm);
                }
            } catch (Exception ignored) {}
        });
    }

    public void refreshDmChatRemote(String peer) {
        if (peer == null || peer.isBlank()) return;
        String cleanPeer = peer.trim();
        pool.execute(() -> {
            GmateSessionStore s = this.session;
            if (s == null) return;
            try {
                if (authToken.isEmpty()) authenticatePlayer();
                if (authToken.isEmpty()) return;
                String enc = URLEncoder.encode(cleanPeer, StandardCharsets.UTF_8);
                HttpRequest req = HttpRequest.newBuilder().uri(URI.create(API_BASE + "/v1/chat/dm?peer=" + enc))
                    .timeout(Duration.ofSeconds(8)).header("Authorization", "Bearer " + authToken).GET().build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() != 200) return;
                List<ChatMessage> loaded = new ArrayList<>();
                Matcher m = Pattern.compile("\\{[^{}]*\"sender_name\"\\s*:\\s*\"[^\"]+\"[^{}]*\\}").matcher(res.body());
                while (m.find()) {
                    String obj = m.group();
                    String sender = extractJsonString(obj, "sender_name");
                    String tag = extractJsonString(obj, "guild_tag");
                    String text = extractJsonString(obj, "text");
                    long ts = extractJsonLong(obj, "created_at", System.currentTimeMillis());
                    if (!sender.isEmpty() && !text.isEmpty()) loaded.add(new ChatMessage(sender, tag, text, false, ts));
                }
                synchronized (s.dmChats) {
                    List<ChatMessage> list = s.dmChats.computeIfAbsent(cleanPeer, k -> new ArrayList<>());
                    list.clear();
                    list.addAll(loaded);
                    s.purgeExpiredMessages();
                }
            } catch (Exception ignored) {}
        });
    }

    private void postAuthedJson(String path, String jsonBody) {
        pool.execute(() -> {
            try {
                if (authToken.isEmpty()) authenticatePlayer();
                HttpRequest.Builder b = HttpRequest.newBuilder().uri(URI.create(API_BASE + path)).timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(jsonBody));
                if (!authToken.isEmpty()) b.header("Authorization", "Bearer " + authToken);
                http.send(b.build(), HttpResponse.BodyHandlers.discarding());
            } catch (Exception e) {
                System.out.println("[gMate] POST " + path + " error: " + e.getMessage());
            }
        });
    }

    private static String generateRandomSquadCode() {
        StringBuilder sb = new StringBuilder("EC-");
        for (int i = 0; i < 4; i++) sb.append(CODE_CHARS.charAt(RNG.nextInt(CODE_CHARS.length())));
        return sb.toString();
    }

    private void syncSelfCosmetic(GmateSessionStore s) {
        SquadMember self = s.getSelfMember();
        if (self != null) self.equippedCosmeticId = GmateConfig.get().equippedCosmeticId;
    }

    private void syncSelfGuildTag(GmateSessionStore s) {
        SquadMember self = s.getSelfMember();
        if (self != null) self.guildTag = s.myGuildTag();
    }

    @Override
    public void createSquad() {
        GmateSessionStore s = GmateSessionStore.get();
        s.squad.clear();
        s.squad.add(new SquadMember(s.username, "u-self", s.myGuildTag(), GmateConfig.get().equippedCosmeticId, true, false, true));
        s.teamChat.clear();
        s.roomCode = generateRandomSquadCode();
        s.leaderCodeVisible = false;
        s.matchStarting = false;
        s.activeVoiceChannel = VoiceChannel.TEAM;
        s.addTeamMessage(new ChatMessage("System", "", "Squad " + s.roomCode + " live!", true, System.currentTimeMillis()));
        s.statusBanner = "Squad created (" + s.roomCode + ")";
        pool.execute(() -> connectSquadSocket(s.roomCode));
    }

    @Override
    public void toggleLeaderCodeVisibility() {
        GmateSessionStore s = GmateSessionStore.get();
        if (!s.isInSquad() || !s.isLeader()) return;
        s.leaderCodeVisible = !s.leaderCodeVisible;
        s.statusBanner = s.leaderCodeVisible ? ("Squad Code: " + s.roomCode) : "Squad Code hidden";
    }

    @Override
    public void inviteFriend(String username) {
        GmateSessionStore s = GmateSessionStore.get();
        if (username == null || username.isBlank()) return;
        if (!s.isInSquad()) createSquad();
        s.statusBanner = "Squad invite sent to " + username.trim();
        WebSocket ws = this.squadWs;
        if (ws != null) {
            try { ws.sendText("{\"type\":\"INVITE\",\"target\":\"" + jsonEscape(username.trim()) + "\",\"code\":\"" + jsonEscape(s.roomCode) + "\"}", true); } catch (Exception ignored) {}
        }
    }

    @Override
    public void acceptSquadInvite(String inviteId) {
        GmateSessionStore s = GmateSessionStore.get();
        SquadInvite target = null;
        for (SquadInvite i : s.squadInvites) if (i.id.equals(inviteId)) { target = i; break; }
        if (target == null) return;
        s.squadInvites.remove(target);
        s.squad.clear();
        FriendEntry f = s.findFriend(target.fromUsername);
        String leaderCos = f != null ? f.equippedCosmeticId : "";
        s.squad.add(new SquadMember(target.fromUsername, "u-" + target.fromUsername.toLowerCase(), target.fromGuildTag, leaderCos, true, false, true));
        s.squad.add(new SquadMember(s.username, "u-self", s.myGuildTag(), GmateConfig.get().equippedCosmeticId, false, false, false));
        s.teamChat.clear();
        s.roomCode = target.id.startsWith("EC-") ? target.id : generateRandomSquadCode();
        s.leaderCodeVisible = false;
        s.activeVoiceChannel = VoiceChannel.TEAM;
        s.statusBanner = "Joined " + target.fromUsername + "'s squad";
        pool.execute(() -> connectSquadSocket(s.roomCode));
    }

    @Override
    public void declineSquadInvite(String inviteId) {
        GmateSessionStore s = GmateSessionStore.get();
        s.squadInvites.removeIf(i -> i.id.equals(inviteId));
        s.statusBanner = "Squad invite declined";
    }

    @Override
    public void kickFromSquad(String username) {
        GmateSessionStore s = GmateSessionStore.get();
        if (!s.isLeader() || username == null || username.equalsIgnoreCase(s.username)) return;
        s.squad.removeIf(m -> m.username.equalsIgnoreCase(username));
        s.statusBanner = "Kicked " + username + " from squad";
    }

    @Override
    public void leaveSquad() {
        GmateSessionStore s = GmateSessionStore.get();
        s.squad.clear();
        s.teamChat.clear();
        s.roomCode = "";
        s.matchStarting = false;
        s.statusBanner = "Left squad";
        closeSocket(this.squadWs);
        this.squadWs = null;
    }

    @Override
    public void toggleReady() {
        GmateSessionStore s = GmateSessionStore.get();
        SquadMember self = s.getSelfMember();
        if (self == null) return;
        self.ready = !self.ready;
        s.statusBanner = self.ready ? "Marked READY" : "Not ready";
        WebSocket ws = this.squadWs;
        if (ws != null) {
            try { ws.sendText("{\"type\":\"READY\",\"ready\":" + self.ready + "}", true); } catch (Exception ignored) {}
        }
    }

    public void sendSquadEmote(String id) {
        WebSocket ws = this.squadWs; GmateSessionStore s = GmateSessionStore.get();
        if (ws != null && id != null && !id.isBlank()) { try { ws.sendText("{\"type\":\"EMOTE\",\"from\":\"" + jsonEscape(s.username) + "\",\"emoteId\":\"" + jsonEscape(id) + "\"}", true); } catch (Exception ignored) {} }
    }
    public void sendFriendRequest(String u) {
        if (u == null || u.isBlank()) return;
        GmateSessionStore.get().statusBanner = "Friend request sent to " + u.trim();
        postAuthedJson("/v1/friends/request", "{\"username\":\"" + jsonEscape(u.trim()) + "\"}");
    }

    @Override
    public void switchVoiceChannel(VoiceChannel channel) {
        GmateSessionStore s = GmateSessionStore.get();
        if (channel == VoiceChannel.GUILD && s.myGuild == null) {
            s.statusBanner = "Join a Guild to use Guild VC";
            return;
        }
        s.activeVoiceChannel = channel;
        if (s.myGuild != null) {
            GuildMember self = s.myGuild.findMember(s.username);
            if (self != null) self.inGuildVc = (channel == VoiceChannel.GUILD);
            if (channel == VoiceChannel.GUILD) connectGuildSocket(s.myGuild.id);
            WebSocket gws = this.guildWs;
            if (gws != null) {
                try { gws.sendText("{\"type\":\"GUILD_VC\",\"inVc\":" + (channel == VoiceChannel.GUILD) + "}", true); } catch (Exception ignored) {}
            }
        }
        s.statusBanner = "Switched to " + channel.label;
        VoiceChatEngine.syncCaptureState();
    }

    @Override
    public void cycleVoiceChannel() {
        GmateSessionStore s = GmateSessionStore.get();
        if (s.activeVoiceChannel == VoiceChannel.TEAM) switchVoiceChannel(s.myGuild != null ? VoiceChannel.GUILD : VoiceChannel.OFF);
        else if (s.activeVoiceChannel == VoiceChannel.GUILD) switchVoiceChannel(VoiceChannel.OFF);
        else switchVoiceChannel(VoiceChannel.TEAM);
    }

    @Override
    public void toggleSelfMute() {
        GmateSessionStore s = GmateSessionStore.get();
        s.selfMuted = !s.selfMuted;
        s.statusBanner = s.selfMuted ? "Mic MUTED (" + s.activeVoiceChannel.label + ")" : "Mic LIVE (" + s.activeVoiceChannel.label + ")";
        VoiceChatEngine.syncCaptureState();
        WebSocket ws = this.squadWs;
        if (ws != null) {
            try { ws.sendText("{\"type\":\"MUTE\",\"muted\":" + s.selfMuted + "}", true); } catch (Exception ignored) {}
        }
    }

    @Override
    public void toggleMemberMute(String targetName) {
        GmateSessionStore s = GmateSessionStore.get();
        if (targetName == null || targetName.equalsIgnoreCase(s.username)) { toggleSelfMute(); return; }
        boolean nowMuted = false;
        for (SquadMember m : s.squad) if (m.username.equalsIgnoreCase(targetName)) { m.voiceMuted = !m.voiceMuted; nowMuted = m.voiceMuted; }
        FriendEntry f = s.findFriend(targetName);
        if (f != null) { f.voiceMuted = !f.voiceMuted; nowMuted = f.voiceMuted; }
        if (s.myGuild != null) {
            GuildMember gm = s.myGuild.findMember(targetName);
            if (gm != null) { gm.voiceMuted = !gm.voiceMuted; nowMuted = gm.voiceMuted; }
        }
        s.statusBanner = targetName + (nowMuted ? " muted" : " unmuted");
    }

    @Override
    public void createGuild(String name, String tag, String slogan, boolean approvalRequired) {
        GmateSessionStore s = GmateSessionStore.get();
        if (s.myGuild != null) { s.statusBanner = "Leave current guild first"; return; }
        String gName = (name == null || name.isBlank()) ? (s.username + " Guild") : name.trim();
        String gTag = (tag == null || tag.isBlank()) ? "CLAN" : tag.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        if (gTag.length() > 5) gTag = gTag.substring(0, 5);
        if (gTag.isEmpty()) gTag = "CLAN";
        String gSlogan = (slogan == null || slogan.isBlank()) ? "Play & win together!" : slogan.trim();

        GuildEntry created = new GuildEntry("g-" + UUID.randomUUID().toString().substring(0, 6),
            gName, gTag, gSlogan, 1, 0, MAX_GUILD_MEMBERS, approvalRequired);
        created.members.add(new GuildMember(s.username, "u-self", GuildRole.LEADER, PresenceState.ONLINE_LOBBY, 0, false));
        s.guildDirectory.add(0, created);
        s.myGuild = created;
        s.guildChat.clear();
        syncSelfGuildTag(s);
        s.statusBanner = "Guild [" + gTag + "] created!";
        postAuthedJson("/v1/guilds/create", "{\"name\":\"" + jsonEscape(gName) + "\",\"tag\":\"" + jsonEscape(gTag)
            + "\",\"slogan\":\"" + jsonEscape(gSlogan) + "\",\"approvalRequired\":" + approvalRequired + "}");
        connectGuildSocket(created.id);
    }

    @Override
    public void leaveGuild() {
        GmateSessionStore s = GmateSessionStore.get();
        if (s.myGuild == null) return;
        String oldName = s.myGuild.name;
        s.myGuild = null;
        if (s.activeVoiceChannel == VoiceChannel.GUILD) s.activeVoiceChannel = VoiceChannel.TEAM;
        syncSelfGuildTag(s);
        s.statusBanner = "Left guild " + oldName;
        closeSocket(this.guildWs);
        this.guildWs = null;
        postAuthedJson("/v1/guilds/manage", "{\"action\":\"LEAVE\"}");
    }

    @Override
    public List<GuildEntry> searchGuilds(String query) {
        GmateSessionStore s = GmateSessionStore.get();
        String q = query == null ? "" : query.trim().toLowerCase();
        List<GuildEntry> out = new ArrayList<>();
        for (GuildEntry g : s.guildDirectory) {
            if (q.isEmpty() || g.name.toLowerCase().contains(q) || g.tag.toLowerCase().contains(q)) out.add(g);
        }
        return out;
    }

    @Override
    public void requestJoinGuild(String gid) {
        GmateSessionStore s = GmateSessionStore.get();
        if (s.myGuild != null) { s.statusBanner = "Leave current guild first"; return; }
        if (gid == null || gid.isBlank()) return;
        for (GuildEntry g : s.guildDirectory) {
            if (!g.id.equals(gid)) continue;
            if (g.members.size() >= MAX_GUILD_MEMBERS) {
                s.statusBanner = "Guild is full (Max 15 members)";
                return;
            }
            if (!g.approvalRequired) {
                g.members.add(new GuildMember(s.username, "u-self", GuildRole.MEMBER, PresenceState.ONLINE_LOBBY, 0, false));
                s.myGuild = g;
                syncSelfGuildTag(s);
                connectGuildSocket(g.id);
            } else {
                s.sentGuildJoinRequests.add(g.id);
            }
            break;
        }
        postAuthedJson("/v1/guilds/join", "{\"guildId\":\"" + jsonEscape(gid) + "\",\"note\":\"From gMate Lobby\"}");
    }

    @Override
    public void approveGuildJoinRequest(String id) {
        GmateSessionStore s = GmateSessionStore.get();
        if (s.myGuild != null) {
            if (s.myGuild.members.size() >= MAX_GUILD_MEMBERS) {
                s.statusBanner = "Guild is full (Max 15 members)";
                return;
            }
            GuildJoinRequest req = null;
            for (GuildJoinRequest r : s.myGuild.joinRequests) if (r.id.equals(id)) { req = r; break; }
            if (req != null) {
                s.myGuild.joinRequests.remove(req);
                s.myGuild.members.add(new GuildMember(req.username, "u-" + req.username.toLowerCase(), GuildRole.MEMBER, PresenceState.ONLINE_LOBBY, 0, false));
            }
        }
        postAuthedJson("/v1/guilds/manage", "{\"action\":\"APPROVE\",\"requestId\":\"" + jsonEscape(id) + "\"}");
    }

    @Override
    public void rejectGuildJoinRequest(String id) {
        GmateSessionStore s = GmateSessionStore.get();
        if (s.myGuild != null) s.myGuild.joinRequests.removeIf(r -> r.id.equals(id));
        postAuthedJson("/v1/guilds/manage", "{\"action\":\"REJECT\",\"requestId\":\"" + jsonEscape(id) + "\"}");
    }

    @Override public void promoteGuildMember(String u) { postAuthedJson("/v1/guilds/manage", "{\"action\":\"PROMOTE\",\"targetUsername\":\"" + jsonEscape(u) + "\"}"); }
    @Override public void demoteGuildMember(String u) { postAuthedJson("/v1/guilds/manage", "{\"action\":\"DEMOTE\",\"targetUsername\":\"" + jsonEscape(u) + "\"}"); }
    @Override public void kickGuildMember(String u) {
        GmateSessionStore s = GmateSessionStore.get();
        if (s.myGuild != null) s.myGuild.members.removeIf(m -> m.username.equalsIgnoreCase(u));
        postAuthedJson("/v1/guilds/manage", "{\"action\":\"KICK\",\"targetUsername\":\"" + jsonEscape(u) + "\"}");
    }
    @Override public void transferGuildLeadership(String u) { postAuthedJson("/v1/guilds/manage", "{\"action\":\"TRANSFER\",\"targetUsername\":\"" + jsonEscape(u) + "\"}"); }
    @Override public void toggleGuildApprovalMode() {
        GmateSessionStore s = GmateSessionStore.get();
        if (s.myGuild != null) s.myGuild.approvalRequired = !s.myGuild.approvalRequired;
        postAuthedJson("/v1/guilds/manage", "{\"action\":\"TOGGLE_APPROVAL\"}");
    }

    @Override
    public void claimDailyReward() {
        GmateSessionStore s = GmateSessionStore.get(); GmateConfig c = GmateConfig.get();
        String today = LocalDate.now().toString();
        if (today.equals(c.lastDailyClaimDate)) { s.statusBanner = "Already claimed today's reward!"; return; }
        int day = s.nextRewardDayNumber(); c.dailyRewardStreak++; c.lastDailyClaimDate = today;
        LobbyCosmetic latest = null;
        for (LobbyCosmetic item : LobbyCosmetic.CATALOG) {
            if (item.rewardDay == day) {
                if (!c.unlockedCosmetics.contains(item.id)) c.unlockedCosmetics.add(item.id);
                if (item.category == LobbyCosmetic.Category.HAT) c.equippedHatId = item.id;
                else if (item.category == LobbyCosmetic.Category.CAPE) c.equippedCapeId = item.id;
                latest = item;
            }
        }
        c.equippedCosmeticId = GmateConfig.encodePair(c.equippedHatId, c.equippedCapeId);
        syncSelfCosmetic(s); GmateHandshake.sendCosmeticSync(c.equippedHatId, c.equippedCapeId, "");
        if (latest != null) s.statusBanner = "Day " + day + " Claimed: " + latest.name;
        GmateConfig.save(); postAuthedJson("/v1/rewards/claim", "{}");
    }

    @Override
    public void equipCosmetic(String cosmeticId) {
        GmateSessionStore s = GmateSessionStore.get(); GmateConfig c = GmateConfig.get();
        if (cosmeticId == null || cosmeticId.isBlank()) { c.equippedHatId = ""; c.equippedCapeId = ""; s.statusBanner = "Cleared cosmetics"; }
        else if ("REMOVE_HAT".equalsIgnoreCase(cosmeticId)) { c.equippedHatId = ""; s.statusBanner = "Removed 3D Hat"; }
        else if ("REMOVE_CAPE".equalsIgnoreCase(cosmeticId)) { c.equippedCapeId = ""; s.statusBanner = "Removed 3D Cape"; }
        else {
            LobbyCosmetic item = LobbyCosmetic.byId(cosmeticId);
            if (item == null || (!item.isDefaultUnlocked() && !c.unlockedCosmetics.contains(item.id))) { s.statusBanner = "Unlock via Daily Rewards first!"; return; }
            if (item.category == LobbyCosmetic.Category.HAT) { c.equippedHatId = item.id; s.statusBanner = "Equipped Hat: " + item.name; }
            else if (item.category == LobbyCosmetic.Category.CAPE) { c.equippedCapeId = item.id; s.statusBanner = "Equipped Cape: " + item.name; }
            else { live.elitecraft.gmate.ui.stage.SquadStageRenderer.triggerEmote(item.id, s); return; }
        }
        c.equippedCosmeticId = GmateConfig.encodePair(c.equippedHatId, c.equippedCapeId);
        syncSelfCosmetic(s); GmateConfig.save(); GmateHandshake.sendCosmeticSync(c.equippedHatId, c.equippedCapeId, "");
        postAuthedJson("/v1/rewards/equip", "{\"cosmeticId\":\"" + jsonEscape(c.equippedCosmeticId) + "\"}");
    }

    private volatile long lastChatSendMs = 0L;
    private volatile String lastChatPayload = "";
    private boolean allowChatSend(String tag, String msg) {
        long now = System.currentTimeMillis();
        String key = tag + ":" + (msg == null ? "" : msg.trim());
        if (now - lastChatSendMs < 1000L) return false;
        if (key.equals(lastChatPayload) && now - lastChatSendMs < 2500L) return false;
        lastChatSendMs = now;
        lastChatPayload = key;
        return true;
    }

    @Override
    public void sendWorldChat(String raw) {
        if (!allowChatSend("W", raw)) return;
        if (raw == null || raw.isBlank()) return;
        String clean = raw.trim();
        WebSocket ws = this.worldWs;
        if (ws != null) {
            try { ws.sendText("{\"type\":\"WORLD_CHAT\",\"text\":\"" + jsonEscape(clean) + "\"}", true); }
            catch (Exception ignored) { connectWorldSocket(); }
        } else {
            GmateSessionStore.get().statusBanner = "Reconnecting World Chat...";
            connectWorldSocket();
        }
    }

    @Override
    public void sendTeamChat(String raw) {
        if (!allowChatSend("T", raw)) return;
        if (raw == null || raw.isBlank()) return;
        String clean = raw.trim();
        WebSocket ws = this.squadWs;
        if (ws != null) {
            try { ws.sendText("{\"type\":\"TEAM_CHAT\",\"text\":\"" + jsonEscape(clean) + "\"}", true); }
            catch (Exception ignored) {}
        } else {
            GmateSessionStore.get().statusBanner = "Create or join a Squad first";
        }
    }

    @Override
    public void sendGuildChat(String raw) {
        if (!allowChatSend("G", raw)) return;
        GmateSessionStore s = GmateSessionStore.get();
        if (raw == null || raw.isBlank() || s.myGuild == null) return;
        String clean = raw.trim();
        synchronized (s.guildChat) {
            s.addGuildMessage(new ChatMessage(s.username, s.myGuildTag(), clean, false, System.currentTimeMillis()));
        }
        postAuthedJson("/v1/chat/guild", "{\"text\":\"" + jsonEscape(clean) + "\"}");
        WebSocket gws = this.guildWs;
        if (gws != null) {
            try { gws.sendText("{\"type\":\"GUILD_CHAT\",\"text\":\"" + jsonEscape(clean) + "\"}", true); } catch (Exception ignored) {}
        }
    }
@Override
    public void sendDirectMessage(String peer, String raw) {
        GmateSessionStore s = GmateSessionStore.get();
        if (peer == null || peer.isBlank() || raw == null || raw.isBlank()) return;
        String clean = raw.trim();
        synchronized (s.dmChats) {
            s.addDmMessage(peer.trim(), new ChatMessage(s.username, s.myGuildTag(), clean, false, System.currentTimeMillis()));
        }
        postAuthedJson("/v1/chat/dm", "{\"peer\":\"" + jsonEscape(peer.trim()) + "\",\"text\":\"" + jsonEscape(clean) + "\"}");
    }

    @Override
    public void selectServer(String id) {
        GmateSessionStore s = GmateSessionStore.get();
        if (id != null && !id.isBlank()) s.selectedServerId = id;
    }

    @Override
    public void startMatch() {
        GmateSessionStore s = GmateSessionStore.get();
        s.matchStarting = true;
        s.statusBanner = "Launching server...";
        WebSocket ws = this.squadWs;
        if (ws != null) {
            String addr = "play.elitecraft.live:20047";
            for (ServerEntry srv : getServers()) {
                if (srv.id.equals(s.selectedServerId)) { addr = srv.address; break; }
            }
            try { ws.sendText("{\"type\":\"LAUNCH_SERVER\",\"address\":\"" + jsonEscape(addr) + "\"}", true); } catch (Exception ignored) {}
        }
    }

    @Override
    public void stopMatch() {
        GmateSessionStore s = GmateSessionStore.get();
        s.matchStarting = false;
        s.statusBanner = "Ready in Lobby";
    }

    @Override
    public List<ServerEntry> getServers() {
        GmateSessionStore s = this.session;
        if (s != null && !s.servers.isEmpty()) return s.servers;
        return this.cachedServers;
    }

    private void sendVoiceAudioFrame(String base64Pcm) {
        GmateSessionStore s = this.session;
        if (s == null || s.selfMuted || s.activeVoiceChannel == VoiceChannel.OFF || base64Pcm == null) return;
        String payload = "{\"type\":\"VC_AUDIO\",\"pcm\":\"" + jsonEscape(base64Pcm) + "\"}";
        if (s.activeVoiceChannel == VoiceChannel.TEAM && squadWs != null) {
            try { squadWs.sendText(payload, true); } catch (Throwable ignored) {}
        } else if (s.activeVoiceChannel == VoiceChannel.GUILD && guildWs != null) {
            try { guildWs.sendText(payload, true); } catch (Throwable ignored) {}
        }
    }

    private static void closeSocket(WebSocket ws) {
        if (ws != null) {
            try { ws.sendClose(WebSocket.NORMAL_CLOSURE, "close"); } catch (Throwable ignored) {}
        }
    }
private static List<ServerEntry> parseServersJson(String body) {
        List<ServerEntry> out = new ArrayList<>();
        if (body == null || body.isBlank()) return out;
        Matcher m = Pattern.compile("\\{[^{}]*\"id\"\\s*:\\s*\"[^\"]+\"[^{}]*\\}").matcher(body);
        while (m.find()) {
            String obj = m.group(), id = extractJsonString(obj, "id"), name = extractJsonString(obj, "display_name"), addr = extractJsonString(obj, "address");
            int online = extractJsonInt(obj, "online_players", 0), max = extractJsonInt(obj, "max_players", 100);
            int isDef = extractJsonInt(obj, "is_default", 0), isPart = extractJsonInt(obj, "is_partner", isDef == 1 ? 0 : 1);
            if (!id.isEmpty() && !addr.isEmpty()) out.add(new ServerEntry(id, name.isEmpty() ? addr : name, addr, 24, online, max, isPart == 1 && isDef == 0));
        }
        return out;
    }

    private static long extractJsonLong(String json, String key, long def) {
        if (json == null || key == null) return def;
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(\\d+)").matcher(json);
        if (m.find()) {
            try { return Long.parseLong(m.group(1)); } catch (Exception ignored) {}
        }
        return def;
    }

    private static String extractJsonString(String src, String key) {
        if (src == null || key == null) return "";
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(src);
        return m.find() ? m.group(1).replace("\\\"", "\"").replace("\\\\", "\\").replace("\\n", "\n") : "";
    }
private static int extractJsonInt(String src, String key, int defVal) {
        if (src == null || key == null) return defVal;
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?\\d+)").matcher(src);
        if (!m.find()) return defVal;
        try { return Integer.parseInt(m.group(1)); } catch (Exception e) { return defVal; }
    }

    private static String jsonEscape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }

    @Override
    public void removeFriend(String u) {
        if (u == null || u.isBlank()) return;
        GmateSessionStore s = GmateSessionStore.get();
        s.friends.removeIf(f -> f.username.equalsIgnoreCase(u));
        if (u.equalsIgnoreCase(s.selectedFriendForDetail)) s.selectedFriendForDetail = null;
        s.statusBanner = "Removed " + u;
        postAuthedJson("/v1/friends/remove", "{\"username\":\"" + jsonEscape(u.trim()) + "\"}");
    }

    @Override public void acceptFriendRequest(String id) { GmateSessionStore.get().friendRequests.removeIf(r -> r.id.equals(id)); live.elitecraft.gmate.ui.theme.GmateSounds.playFriendAlert(); if (id != null && !id.isBlank()) { postAuthedJson("/v1/friends/respond", "{\"requestId\":\"" + jsonEscape(id) + "\",\"accept\":true}"); pool.execute(() -> { try { Thread.sleep(450); } catch (Exception ignored) {} hydrateAccountState(); }); } }

    @Override public void declineFriendRequest(String id) { GmateSessionStore.get().friendRequests.removeIf(r -> r.id.equals(id)); if (id != null && !id.isBlank()) postAuthedJson("/v1/friends/respond", "{\"requestId\":\"" + jsonEscape(id) + "\",\"accept\":false}"); }

    @Override
    public void sendFeedback(String category, String message) {
        if (message == null || message.trim().length() < 4) return;
        GmateSessionStore s = GmateSessionStore.get();
        String cat = (category == null || category.isBlank()) ? "SUGGESTION" : category.trim().toUpperCase();
        String body = "{\"username\":\"" + jsonEscape(s.username) + "\",\"category\":\"" + jsonEscape(cat) +
            "\",\"source\":\"MOD\",\"message\":\"" + jsonEscape(message.trim()) + "\"}";
        postAuthedJson("/v1/feedback", body);
    }

    public void hydrateAccountState() {
        GmateSessionStore s = this.session;
        if (s == null || authToken == null || authToken.isEmpty()) return;
        refreshSelfProfile();
    hydrateFriendsRemote(s);
        hydrateMyGuildRemote(s);
        hydrateGuildDirectoryRemote(s);
    }

    private String getAuthedJson(String path) {
        try {
            if (authToken == null || authToken.isEmpty()) return "";
            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(API_BASE + path))
                .timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + authToken)
                .GET().build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 401) { logout("Session expired (logged in elsewhere)"); return ""; }
      return res.statusCode() == 200 ? res.body() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private String sliceJsonArray(String json, String key) {
        int k = json.indexOf("\"" + key + "\"");
        if (k < 0) return "";
        int start = json.indexOf('[', k);
        if (start < 0) return "";
        int depth = 0;
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '[') depth++;
            else if (c == ']') { depth--; if (depth == 0) return json.substring(start, i + 1); }
        }
        return "";
    }

    private void hydrateFriendsRemote(GmateSessionStore s) {
    String body = getAuthedJson("/v1/friends");
    if (body.isEmpty()) return;
    try {
      JsonObject root = JsonParser.parseString(body).getAsJsonObject();
      List<FriendEntry> lf = new ArrayList<>();
      if (root.has("friends") && root.get("friends").isJsonArray()) {
        for (JsonElement el : root.getAsJsonArray("friends")) {
          if (!el.isJsonObject()) continue;
          JsonObject o = el.getAsJsonObject();
          String uname = jStr(o, "username");
          if (uname.isEmpty()) continue;
          String uid = jStr(o, "id");
          FriendEntry fe = new FriendEntry(uname, uid.isEmpty() ? "u-" + uname.toLowerCase() : uid,
            PresenceState.ONLINE_LOBBY, jStr(o, "balance_display"), jInt(o, "playtime_hours", 0),
            jInt(o, "smp_kills", 0), jInt(o, "login_streak", 0), "", jStr(o, "guild_tag"),
            jStr(o, "equipped_cosmetic"), jBool(o, "account_verified"), jBool(o, "friend_verified"));
          fe.playtimeMinutes = jDbl(o, "playtime_minutes", fe.playtimeHours * 60.0);
          fe.smpStats.addAll(parseSmpStats(o));
          lf.add(fe);
        }
      }
      synchronized (s.friends) { s.friends.clear(); s.friends.addAll(lf); }
      List<FriendRequest> lr = new ArrayList<>();
      if (root.has("requests") && root.get("requests").isJsonArray()) {
        for (JsonElement el : root.getAsJsonArray("requests")) {
          if (!el.isJsonObject()) continue;
          JsonObject o = el.getAsJsonObject();
          String id = jStr(o, "id"), uname = jStr(o, "username");
          if (id.isEmpty() || uname.isEmpty()) continue;
          FriendRequest fr = new FriendRequest(id, uname, jStr(o, "guild_tag"),
            jInt(o, "playtime_hours", 0), jInt(o, "smp_kills", 0), jInt(o, "login_streak", 0), jBool(o, "incoming"));
          fr.playtimeMinutes = jDbl(o, "playtime_minutes", fr.playtimeHours * 60.0);
          fr.smpStats.addAll(parseSmpStats(o));
          lr.add(fr);
        }
      }
      synchronized (s.friendRequests) { s.friendRequests.clear(); s.friendRequests.addAll(lr); }
      for (int i = 0; i < Math.min(lf.size(), 8); i++) refreshDmChatRemote(lf.get(i).username);
    } catch (Exception ignored) {}
  }
  private void hydrateMyGuildRemote(GmateSessionStore s) {
        String body = getAuthedJson("/v1/guilds/me");
        if (body.isEmpty() || body.contains("\"guild\":null")) {
            s.myGuild = null;
            return;
        }
        String gid = extractJsonString(body, "id");
        String gname = extractJsonString(body, "name");
        String gtag = extractJsonString(body, "tag");
        if (gid.isEmpty() || gname.isEmpty()) return;
        String slogan = extractJsonString(body, "slogan");
        int level = extractJsonInt(body, "level", 1);
        int glory = extractJsonInt(body, "glory", 0);
        boolean approval = extractJsonInt(body, "approval_required", 0) == 1;

        GuildEntry g = new GuildEntry(gid, gname, gtag, slogan, level, glory, MAX_GUILD_MEMBERS, approval);
        String mArr = sliceJsonArray(body, "members");
        Matcher mm = Pattern.compile("\\{[^{}]*\"username\"\\s*:\\s*\"[^\"]+\"[^{}]*\\}").matcher(mArr);
        while (mm.find()) {
            String obj = mm.group();
            String uname = extractJsonString(obj, "username");
            String uid = extractJsonString(obj, "id");
            String roleStr = extractJsonString(obj, "role");
            int wg = extractJsonInt(obj, "weekly_glory", 0);
            GuildRole role = GuildRole.MEMBER;
            try { if (!roleStr.isEmpty()) role = GuildRole.valueOf(roleStr); } catch (Exception ignored) {}
            g.members.add(new GuildMember(uname, uid, role, PresenceState.ONLINE_LOBBY, wg, false));
        }
        String reqArr = sliceJsonArray(body, "requests");
        Matcher rqm = Pattern.compile("\\{[^{}]*\"username\"\\s*:\\s*\"[^\"]+\"[^{}]*\\}").matcher(reqArr);
        while (rqm.find()) {
            String obj = rqm.group();
            String rid = extractJsonString(obj, "id");
            String uname = extractJsonString(obj, "username");
            int pt = extractJsonInt(obj, "playtime_hours", 0);
            int kills = extractJsonInt(obj, "smp_kills", 0);
            String note = extractJsonString(obj, "note");
            if (!rid.isEmpty() && !uname.isEmpty()) {
                g.joinRequests.add(new GuildJoinRequest(rid, uname, pt, kills, note));
            }
        }
        s.myGuild = g;
        connectGuildSocket(g.id);
        refreshGuildChatRemote();
    }

    private void hydrateGuildDirectoryRemote(GmateSessionStore s) {
        String body = getAuthedJson("/v1/guilds/search?q=");
        if (body.isEmpty()) return;
        String arr = sliceJsonArray(body, "guilds");
        List<GuildEntry> dir = new ArrayList<>();
        Matcher gm = Pattern.compile("\\{[^{}]*\"tag\"\\s*:\\s*\"[^\"]+\"[^{}]*\\}").matcher(arr);
        while (gm.find()) {
            String obj = gm.group();
            String gid = extractJsonString(obj, "id");
            String gname = extractJsonString(obj, "name");
            String gtag = extractJsonString(obj, "tag");
            if (gid.isEmpty() || gname.isEmpty()) continue;
            String slogan = extractJsonString(obj, "slogan");
            int level = extractJsonInt(obj, "level", 1);
            int glory = extractJsonInt(obj, "glory", 0);
            boolean approval = extractJsonInt(obj, "approval_required", 0) == 1;
            dir.add(new GuildEntry(gid, gname, gtag, slogan, level, glory, MAX_GUILD_MEMBERS, approval));
        }
        synchronized (s.guildDirectory) {
            s.guildDirectory.clear();
            s.guildDirectory.addAll(dir);
        }
    }
}
