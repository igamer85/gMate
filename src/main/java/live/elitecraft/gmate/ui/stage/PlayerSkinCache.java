package live.elitecraft.gmate.ui.stage;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class PlayerSkinCache {
    private static final Path SKIN_DIR = Path.of("config", "gmate", "skins");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> { Thread t = new Thread(r, "gmate-skin-3d"); t.setDaemon(true); return t; });
    private static final int CW = 144, CH = 192;
    private static final float CAM_Z = 48f, FOCAL = 228f;

    private static final Map<String, byte[]> PENDING = new ConcurrentHashMap<>();
    private static final Set<String> REQUESTED = ConcurrentHashMap.newKeySet();
    private static final Map<String, Identifier> FACE = new ConcurrentHashMap<>();
    private static final Map<String, NativeImage> RAW_SKINS = new ConcurrentHashMap<>();

    private static final class LiveSlot {
        final Identifier id;
        final DynamicTexture tex;
        final float[] zBuf = new float[CW * CH];
        long lastUploadNs = 0L;
        String lastKey = "", lastHat = "", lastCape = "", lastEmote = "";
        float lastYaw = Float.NaN, lastStand = Float.NaN;
        LiveSlot(int idx) {
            this.id = Identifier.fromNamespaceAndPath("gmate", "live_3d_slot_" + idx);
            this.tex = new DynamicTexture(() -> "gmate_live_3d_" + idx, CW, CH, false);
            Minecraft.getInstance().getTextureManager().register(this.id, this.tex);
        }
    }
    private static final Map<Integer, LiveSlot> LIVE_SLOTS = new ConcurrentHashMap<>();
    private PlayerSkinCache() {}

    public static Identifier getFace(String username) { String k = norm(username); ensureBuilt(k, username); return FACE.get(k); }
    public static Identifier getCharacter(String u, int p) { return renderLiveSlot(p, u, p, (p == 2 || p == 4) ? 1f : 0f, 0f, "", "", "", 0f, (float)(System.nanoTime() * 1e-9), false); }
    public static Identifier getCharacter(String u, int p, int bf) { return getCharacter(u, p); }

    public static Identifier renderLiveSlot(int slotIdx, String username, int basePose, float standProgress, float yawOffsetDeg,
                                            String hatId, String capeId, String emoteId, float emoteSec, float timeSec, boolean activeMotion) {
        String key = norm(username); ensureBuilt(key, username);
        NativeImage skin = RAW_SKINS.get(key);
        if (skin == null) return null;
        LiveSlot slot = LIVE_SLOTS.computeIfAbsent(slotIdx, LiveSlot::new);
        long nowNs = System.nanoTime();
        String hId = hatId == null ? "" : hatId, cId = capeId == null ? "" : capeId, eId = emoteId == null ? "" : emoteId;
        boolean changed = !key.equals(slot.lastKey) || !hId.equals(slot.lastHat) || !cId.equals(slot.lastCape)
            || !eId.equals(slot.lastEmote) || Math.abs(yawOffsetDeg - slot.lastYaw) > 0.15f || Math.abs(standProgress - slot.lastStand) > 0.005f;
        long minNs = (activeMotion || !eId.isEmpty() || changed) ? 15_000_000L : 50_000_000L;
        if (!changed && slot.lastUploadNs != 0L && (nowNs - slot.lastUploadNs) < minNs) return slot.id;
        NativeImage out = slot.tex.getPixels();
        if (out == null) return slot.id;
        render3DInto(out, slot.zBuf, skin, basePose, standProgress, yawOffsetDeg, hId, cId, eId, emoteSec, timeSec);
        slot.tex.upload();
        slot.lastUploadNs = nowNs; slot.lastKey = key; slot.lastYaw = yawOffsetDeg; slot.lastStand = standProgress;
        slot.lastHat = hId; slot.lastCape = cId; slot.lastEmote = eId;
        return slot.id;
    }

    private static void ensureBuilt(String key, String rawName) {
        byte[] data = PENDING.remove(key);
        if (data != null) { try { registerAll(key, NativeImage.read(new ByteArrayInputStream(data))); return; } catch (Throwable ignored) {} }
        if (!FACE.containsKey(key)) registerAll(key, buildFallbackSkin(key));
        if (REQUESTED.add(key)) POOL.submit(() -> fetchSkinAsync(key, rawName));
    }

    private static void fetchSkinAsync(String key, String rawName) {
        try {
            Path local = SKIN_DIR.resolve(key + ".png");
            if (Files.exists(local)) { PENDING.put(key, Files.readAllBytes(local)); return; }
            String enc = URLEncoder.encode(rawName.trim(), StandardCharsets.UTF_8);
            for (String url : new String[]{"https://mc-heads.net/skin/" + enc, "https://minotar.net/skin/" + enc}) {
                try {
                    HttpResponse<byte[]> res = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(6)).header("User-Agent", "gMate/1.0").GET().build(), HttpResponse.BodyHandlers.ofByteArray());
                    if (res.statusCode() == 200 && res.body() != null && res.body().length > 128) {
                        Files.createDirectories(SKIN_DIR); Files.write(local, res.body()); PENDING.put(key, res.body()); return;
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    private static void registerAll(String key, NativeImage skin) {
        NativeImage prev = RAW_SKINS.put(key, skin);
        if (prev != null && prev != skin) prev.close();
        FACE.put(key, reg("skin_face_" + key, composeFace(skin)));
        for (LiveSlot s : LIVE_SLOTS.values()) if (key.equals(s.lastKey)) s.lastKey = "";
    }

    private static Identifier reg(String path, NativeImage img) {
        Identifier id = Identifier.fromNamespaceAndPath("gmate", path);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "gmate_" + path, img));
        return id;
    }

    private static NativeImage composeFace(NativeImage skin) {
        NativeImage out = blank(16, 16);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
            int base = skin.getPixel(8 + x, 8 + y), hat = skin.getPixel(40 + x, 8 + y);
            int c = ((hat >>> 24) & 255) > 24 ? hat : base;
            out.setPixel(x * 2, y * 2, c); out.setPixel(x * 2 + 1, y * 2, c);
            out.setPixel(x * 2, y * 2 + 1, c); out.setPixel(x * 2 + 1, y * 2 + 1, c);
        }
        return out;
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private static float smoothstep(float x) { float c = Math.clamp(x, 0f, 1f); return c * c * (3f - 2f * c); }

    private static void render3DInto(NativeImage out, float[] zBuf, NativeImage skin, int pose, float standRaw,
                                     float yawOffsetDeg, String hatId, String capeId, String emoteId, float emoteSec, float timeSec) {
        for (int y = 0; y < CH; y++) for (int x = 0; x < CW; x++) out.setPixel(x, y, 0);
        Arrays.fill(zBuf, -1e9f);
        float st = smoothstep(standRaw), br = (float) Math.sin(timeSec * 2.15f);
        boolean modern = skin.getHeight() >= 64;
        float baseYaw = switch (pose) { case 1 -> 16f; case 2 -> 18f; case 3 -> -16f; case 4 -> 6f; default -> 2f; };
        float bodyYaw = baseYaw + yawOffsetDeg * st, camY = lerp(4.8f, 4.2f, st);

        float torsoRx = lerp(7f, 0f, st), torsoRz = 0f, bodyLift = 0f;
        float headRx = lerp(5f, 2f, st) - br * 1.6f, headRy = (Math.abs(yawOffsetDeg) > 1f ? 0f : -bodyYaw * 0.45f), headRz = 0f;
        float rArmRx = lerp(-42f, -6f, st), rArmRy = 0f, rArmRz = lerp(-10f, -5f, st) - br * 1.8f, rArmX = -6f;
        float lArmRx = lerp(-42f, 6f, st), lArmRy = 0f, lArmRz = lerp(10f, 5f, st) + br * 1.8f, lArmX = 6f;
        float rLegRx = lerp(-82f, 3f, st), rLegRy = lerp(-13f, 0f, st), lLegRx = lerp(-82f, -3f, st), lLegRy = lerp(13f, 0f, st);

        if (emoteId != null && !emoteId.isEmpty() && st > 0.2f && emoteSec >= 0f && emoteSec < 2.8f) {
            float eEnv = Math.min(smoothstep(emoteSec / 0.25f), smoothstep((2.8f - emoteSec) / 0.35f)) * st, t = emoteSec;
            switch (emoteId) {
                case "emote_hiii" -> { float w = (float) Math.sin(t * 11f); rArmRx = lerp(rArmRx, -148f, eEnv); rArmRz = lerp(rArmRz, -22f + w * 24f, eEnv); lArmRx = lerp(lArmRx, 8f, eEnv); lArmRz = lerp(lArmRz, 10f, eEnv); headRz = lerp(headRz, 9f + w * 3f, eEnv); torsoRz = lerp(torsoRz, -5f, eEnv); }
                case "emote_namaste" -> { float b = (float) Math.sin(Math.min(1f, t / 2.2f) * Math.PI); rArmRx = lerp(rArmRx, -74f, eEnv); rArmRy = lerp(rArmRy, 34f, eEnv); rArmRz = lerp(rArmRz, 26f, eEnv); lArmRx = lerp(lArmRx, -74f, eEnv); lArmRy = lerp(lArmRy, -34f, eEnv); lArmRz = lerp(lArmRz, -26f, eEnv); rArmX = lerp(-6f, -4.4f, eEnv); lArmX = lerp(6f, 4.4f, eEnv); torsoRx = lerp(torsoRx, 14f * b, eEnv); headRx = lerp(headRx, 22f * b, eEnv); headRy = lerp(headRy, 0f, eEnv); }
                case "emote_salute" -> { rArmRx = lerp(rArmRx, -132f, eEnv); rArmRy = lerp(rArmRy, 26f, eEnv); rArmRz = lerp(rArmRz, 18f, eEnv); lArmRx = lerp(lArmRx, 0f, eEnv); lArmRz = lerp(lArmRz, 3f, eEnv); headRx = lerp(headRx, -4f, eEnv); headRy = lerp(headRy, 0f, eEnv); }
                case "emote_clap" -> { float cl = (float) Math.abs(Math.sin(t * 9.5f)); rArmRx = lerp(rArmRx, -66f, eEnv); rArmRy = lerp(rArmRy, 10f + (1f - cl) * 28f, eEnv); rArmRz = lerp(rArmRz, 16f, eEnv); lArmRx = lerp(lArmRx, -66f, eEnv); lArmRy = lerp(lArmRy, -(10f + (1f - cl) * 28f), eEnv); lArmRz = lerp(lArmRz, -16f, eEnv); rArmX = lerp(-6f, -4.8f, eEnv); lArmX = lerp(6f, 4.8f, eEnv); bodyLift = 0f; }
                case "emote_victory" -> { float j = (float) Math.abs(Math.sin(t * 5.2f)); bodyLift = 0f; rArmRx = lerp(rArmRx, -158f, eEnv); rArmRz = lerp(rArmRz, -22f - j * 10f, eEnv); lArmRx = lerp(lArmRx, -158f, eEnv); lArmRz = lerp(lArmRz, 22f + j * 10f, eEnv); rLegRx = lerp(rLegRx, 18f * j, eEnv); lLegRx = lerp(lLegRx, -18f * j, eEnv); headRx = lerp(headRx, -10f * j, eEnv); }
                default -> {}
            }
        }

        drawShadow(out, CW / 2, Math.round(lerp(CH - 15, CH - 10, st)), Math.max(18, Math.round(lerp(36f, 33f, st) - bodyLift * 2.2f)), 8);
        float torsoY = br * 0.22f + bodyLift, headY = lerp(12.1f, 12.0f, st) + br * 0.28f + bodyLift;
        float headZ = lerp(1.1f, 0f, st) + (float) Math.sin(Math.toRadians(torsoRx)) * 2.0f;
        if (capeId != null && !capeId.isEmpty()) draw3DCape(out, zBuf, capeId, bodyYaw, camY, torsoY, torsoRx, timeSec, bodyLift);

        for (int pass = 0; pass < 2; pass++) {
            boolean ov = (pass == 1);
            if (ov && !modern) { drawHead(out, zBuf, skin, camY, bodyYaw, headY, headZ, headRx, headRy, headRz, true); continue; }
            float pad = ov ? 0.55f : 0f;
            box(out, zBuf, skin, 0, torsoY, 0, 0, 6, 0, 8 + pad, 12 + pad, 4 + pad + br * 0.18f, 8, 12, 4, 16, ov ? 32 : 16, torsoRx, 0, torsoRz, bodyYaw, camY, ov);
            drawHead(out, zBuf, skin, camY, bodyYaw, headY, headZ, headRx, headRy, headRz, ov);
            float armY = lerp(10.6f, 10.5f, st) + br * 0.22f + bodyLift, armZ = lerp(0.7f, 0f, st);
            box(out, zBuf, skin, rArmX, armY, armZ, 0, -4.5f, 0, 4 + pad, 12 + pad, 4 + pad, 4, 12, 4, 40, ov ? 32 : 16, rArmRx, rArmRy, rArmRz, bodyYaw, camY, ov);
            box(out, zBuf, skin, lArmX, armY, armZ, 0, -4.5f, 0, 4 + pad, 12 + pad, 4 + pad, 4, 12, 4, ov ? 48 : 32, 48, lArmRx, lArmRy, lArmRz, bodyYaw, camY, ov);
            if (st < 0.5f) {
                box(out, zBuf, skin, -2.3f, 0.6f + bodyLift, 0.4f, 0, -3f, 0, 4 + pad, 6 + pad, 4 + pad, 4, 6, 4, 0, ov ? 32 : 16, rLegRx, rLegRy, 0, bodyYaw, camY, ov);
                box(out, zBuf, skin, 2.3f, 0.6f + bodyLift, 0.4f, 0, -3f, 0, 4 + pad, 6 + pad, 4 + pad, 4, 6, 4, ov ? 0 : 16, 48, lLegRx, lLegRy, 0, bodyYaw, camY, ov);
                box(out, zBuf, skin, -3.5f, -0.2f + bodyLift, 5.9f * (1f - st * 0.5f), 0, -3f, 0, 4 + pad, 6 + pad, 4 + pad, 4, 6, 4, 0, (ov ? 32 : 16) + 6, -12f, -10f, 0, bodyYaw, camY, ov);
                box(out, zBuf, skin, 3.5f, -0.2f + bodyLift, 5.9f * (1f - st * 0.5f), 0, -3f, 0, 4 + pad, 6 + pad, 4 + pad, 4, 6, 4, ov ? 0 : 16, 48 + 6, -12f, 10f, 0, bodyYaw, camY, ov);
            } else {
                box(out, zBuf, skin, -2.1f, bodyLift, 0, 0, -6f, 0, 4 + pad, 12 + pad, 4 + pad, 4, 12, 4, 0, ov ? 32 : 16, rLegRx, 0, -2f, bodyYaw, camY, ov);
                box(out, zBuf, skin, 2.1f, bodyLift, 0, 0, -6f, 0, 4 + pad, 12 + pad, 4 + pad, 4, 12, 4, ov ? 0 : 16, 48, lLegRx, 0, 2f, bodyYaw, camY, ov);
            }
        }
        if (hatId != null && !hatId.isEmpty()) draw3DHat(out, zBuf, hatId, bodyYaw, camY, headY, headZ, headRx, headRy, headRz, timeSec);
    }

    private static void drawHead(NativeImage out, float[] zBuf, NativeImage skin, float camY, float bodyYaw, float hy, float hz, float rx, float ry, float rz, boolean ov) {
        float pad = ov ? 0.65f : 0f;
        box(out, zBuf, skin, 0, hy, hz, 0, 4, 0, 8 + pad, 8 + pad, 8 + pad, 8, 8, 8, ov ? 32 : 0, 0, rx, ry, rz, bodyYaw, camY, ov);
    }

    private static void draw3DHat(NativeImage out, float[] zBuf, String hatId, float bodyYaw, float camY, float hy, float hz, float rx, float ry, float rz, float timeSec) {
        switch (hatId) {
            case "hat_crown" -> {
                solidBox(out, zBuf, 0, hy, hz, 0, 8.6f, 0, 9.2f, 2f, 9.2f, rx, ry, rz, bodyYaw, camY, 0xFFFFC83B);
                solidBox(out, zBuf, 0, hy, hz, -3.4f, 10.2f, 3.4f, 1.8f, 1.8f, 1.8f, rx, ry, rz, bodyYaw, camY, 0xFFFFD859);
                solidBox(out, zBuf, 0, hy, hz,  3.4f, 10.2f, 3.4f, 1.8f, 1.8f, 1.8f, rx, ry, rz, bodyYaw, camY, 0xFFFFD859);
                solidBox(out, zBuf, 0, hy, hz,  0f, 10.7f, 3.6f, 2f, 2.6f, 1.6f, rx, ry, rz, bodyYaw, camY, 0xFFFFD859);
                solidBox(out, zBuf, 0, hy, hz, -3.4f, 10.2f,-3.4f, 1.8f, 1.8f, 1.8f, rx, ry, rz, bodyYaw, camY, 0xFFFFD859);
                solidBox(out, zBuf, 0, hy, hz,  3.4f, 10.2f,-3.4f, 1.8f, 1.8f, 1.8f, rx, ry, rz, bodyYaw, camY, 0xFFFFD859);
                solidBox(out, zBuf, 0, hy, hz,  0f, 8.8f, 4.7f, 1.6f, 1.4f, 0.6f, rx, ry, rz, bodyYaw, camY, 0xFFEF4444);
            }
            case "hat_wizard" -> {
                solidBox(out, zBuf, 0, hy, hz, 0, 8.2f, 0, 13f, 1.1f, 13f, rx, ry, rz, bodyYaw, camY, 0xFF3B1D6E);
                solidBox(out, zBuf, 0, hy, hz, 0, 9.4f, 0, 8.6f, 1.4f, 8.6f, rx, ry, rz, bodyYaw, camY, 0xFFF59E0B);
                solidBox(out, zBuf, 0, hy, hz, 0, 11.4f, -0.3f, 6.8f, 3f, 6.8f, rx, ry, rz, bodyYaw, camY, 0xFF4C1D95);
                solidBox(out, zBuf, 0, hy, hz, 0, 13.8f, -1f, 4.4f, 2.6f, 4.4f, rx, ry, rz, bodyYaw, camY, 0xFF5B21B6);
                solidBox(out, zBuf, 0, hy, hz, 0, 15.6f, -1.8f, 2.2f, 2f, 2.2f, rx, ry, rz, bodyYaw, camY, 0xFF7C3AED);
            }
            case "hat_halo" -> {
                float cy = 11.2f + (float) Math.sin(timeSec * 3.4f) * 0.6f;
                int g = 0xFFFFE066;
                solidBox(out, zBuf, 0, hy, hz, 0f, cy, 4.2f, 8.6f, 1f, 1.2f, rx, ry, rz, bodyYaw, camY, g);
                solidBox(out, zBuf, 0, hy, hz, 0f, cy, -4.2f, 8.6f, 1f, 1.2f, rx, ry, rz, bodyYaw, camY, g);
                solidBox(out, zBuf, 0, hy, hz, -4.2f, cy, 0f, 1.2f, 1f, 7.6f, rx, ry, rz, bodyYaw, camY, g);
                solidBox(out, zBuf, 0, hy, hz,  4.2f, cy, 0f, 1.2f, 1f, 7.6f, rx, ry, rz, bodyYaw, camY, g);
            }
            default -> {}
        }
    }

    private static void draw3DCape(NativeImage out, float[] zBuf, String capeId, float bodyYaw, float camY, float torsoY, float torsoRx, float timeSec, float bodyLift) {
        float sway = 14f + (float) Math.sin(timeSec * 2.7f) * 4.5f + bodyLift * 2.5f + torsoRx * 0.5f, py = torsoY + 11.2f;
        boolean sol = "cape_solar".equals(capeId);
        solidBox(out, zBuf, 0, py, -2.5f, 0, -7.8f, -0.5f, 9.6f, 15.6f, 0.9f, sway, 0, 0, bodyYaw, camY, sol ? 0xFFEA580C : 0xFF1E1B3A);
        solidBox(out, zBuf, 0, py, -2.5f, 0, -15.3f, -0.55f, 9.8f, 1.3f, 1f, sway, 0, 0, bodyYaw, camY, sol ? 0xFFFFD166 : 0xFFA855F7);
        solidBox(out, zBuf, 0, py, -2.5f, 0, -7.2f, -0.8f, 3.4f, 4.6f, 0.6f, sway, 0, 0, bodyYaw, camY, sol ? 0xFFFDE047 : 0xFF38BDF8);
    }

    private static void solidBox(NativeImage out, float[] zBuf, float px, float py, float pz, float cx, float cy, float cz,
                                 float w, float h, float d, float rxDeg, float ryDeg, float rzDeg, float bodyYawDeg, float camY, int argb) {
        float hx = w * 0.5f, hy = h * 0.5f, hz = d * 0.5f;
        float[][] lc = {{-hx,hy,hz},{hx,hy,hz},{hx,-hy,hz},{-hx,-hy,hz},{-hx,hy,-hz},{hx,hy,-hz},{hx,-hy,-hz},{-hx,-hy,-hz}};
        float[][] wc = new float[8][3];
        for (int i = 0; i < 8; i++) { float[] p = rot(lc[i][0] + cx, lc[i][1] + cy, lc[i][2] + cz, rxDeg, ryDeg, rzDeg); wc[i] = rot(p[0] + px, p[1] + py, p[2] + pz, 0, bodyYawDeg, 0); }
        int[][] faces = {{0,1,2,3},{5,4,7,6},{4,0,3,7},{1,5,6,2},{4,5,1,0},{3,2,6,7}};
        float[][] norms = {{0,0,1},{0,0,-1},{-1,0,0},{1,0,0},{0,1,0},{0,-1,0}};
        for (int f = 0; f < 6; f++) {
            float[] n = rot(norms[f][0], norms[f][1], norms[f][2], rxDeg, ryDeg, rzDeg); n = rot(n[0], n[1], n[2], 0, bodyYawDeg, 0);
            float[] a = wc[faces[f][0]], b = wc[faces[f][1]], c = wc[faces[f][2]], e = wc[faces[f][3]];
            if (n[0]*(-(a[0]+b[0]+c[0]+e[0])*0.25f) + n[1]*(camY-(a[1]+b[1]+c[1]+e[1])*0.25f) + n[2]*(CAM_Z-(a[2]+b[2]+c[2]+e[2])*0.25f) <= 0) continue;
            int sh = tintSunset(argb, Math.clamp(0.62f + 0.44f * (n[0]*0.42f + n[1]*0.62f + n[2]*0.66f), 0.50f, 1.16f));
            solidTri(out, zBuf, a, b, c, camY, sh); solidTri(out, zBuf, a, c, e, camY, sh);
        }
    }

    private static void solidTri(NativeImage out, float[] zBuf, float[] p0, float[] p1, float[] p2, float camY, int col) {
        float d0 = CAM_Z - p0[2], d1 = CAM_Z - p1[2], d2 = CAM_Z - p2[2];
        if (d0 <= 1f || d1 <= 1f || d2 <= 1f) return;
        float x0 = CW*0.5f + (p0[0]*FOCAL)/d0, y0 = CH*0.58f - ((p0[1]-camY)*FOCAL)/d0;
        float x1 = CW*0.5f + (p1[0]*FOCAL)/d1, y1 = CH*0.58f - ((p1[1]-camY)*FOCAL)/d1;
        float x2 = CW*0.5f + (p2[0]*FOCAL)/d2, y2 = CH*0.58f - ((p2[1]-camY)*FOCAL)/d2;
        float area = (x1 - x0)*(y2 - y0) - (y1 - y0)*(x2 - x0);
        if (Math.abs(area) < 0.01f) return;
        float inv = 1f / area;
        int minX = Math.max(0, (int)Math.floor(Math.min(x0, Math.min(x1, x2)))), maxX = Math.min(CW - 1, (int)Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int minY = Math.max(0, (int)Math.floor(Math.min(y0, Math.min(y1, y2)))), maxY = Math.min(CH - 1, (int)Math.ceil(Math.max(y0, Math.max(y1, y2))));
        for (int y = minY; y <= maxY; y++) { float py = y + 0.5f; for (int x = minX; x <= maxX; x++) {
            float px = x + 0.5f, w0 = ((x1-px)*(y2-py) - (y1-py)*(x2-px))*inv, w1 = ((x2-px)*(y0-py) - (y2-py)*(x0-px))*inv, w2 = 1f - w0 - w1;
            if (w0 < -0.001f || w1 < -0.001f || w2 < -0.001f) continue;
            float z = w0*p0[2] + w1*p1[2] + w2*p2[2]; int idx = y*CW + x;
            if (z <= zBuf[idx]) continue; zBuf[idx] = z; out.setPixel(x, y, col);
        }}
    }

    private static void box(NativeImage out, float[] zBuf, NativeImage skin, float px, float py, float pz, float cx, float cy, float cz,
                            float w, float h, float d, int uw, int uh, int ud, int u0, int v0, float rxDeg, float ryDeg, float rzDeg, float bodyYawDeg, float camY, boolean ov) {
        float hx = w * 0.5f, hy = h * 0.5f, hz = d * 0.5f;
        float[][] lc = {{-hx,hy,hz},{hx,hy,hz},{hx,-hy,hz},{-hx,-hy,hz},{-hx,hy,-hz},{hx,hy,-hz},{hx,-hy,-hz},{-hx,-hy,-hz}};
        float[][] wc = new float[8][3];
        for (int i = 0; i < 8; i++) { float[] p = rot(lc[i][0] + cx, lc[i][1] + cy, lc[i][2] + cz, rxDeg, ryDeg, rzDeg); wc[i] = rot(p[0] + px, p[1] + py, p[2] + pz, 0, bodyYawDeg, 0); }
        int[][] faces = {{0,1,2,3},{5,4,7,6},{4,0,3,7},{1,5,6,2},{4,5,1,0},{3,2,6,7}};
        float[][] norms = {{0,0,1},{0,0,-1},{-1,0,0},{1,0,0},{0,1,0},{0,-1,0}};
        float[][] uvs = {{u0+ud,v0+ud,uw,uh},{u0+ud*2+uw,v0+ud,uw,uh},{u0,v0+ud,ud,uh},{u0+ud+uw,v0+ud,ud,uh},{u0+ud,v0,uw,ud},{u0+ud+uw,v0,uw,ud}};
        for (int f = 0; f < 6; f++) {
            float[] n = rot(norms[f][0], norms[f][1], norms[f][2], rxDeg, ryDeg, rzDeg); n = rot(n[0], n[1], n[2], 0, bodyYawDeg, 0);
            float[] a = wc[faces[f][0]], b = wc[faces[f][1]], c = wc[faces[f][2]], e = wc[faces[f][3]];
            if (!ov && n[0]*(-(a[0]+b[0]+c[0]+e[0])*0.25f) + n[1]*(camY-(a[1]+b[1]+c[1]+e[1])*0.25f) + n[2]*(CAM_Z-(a[2]+b[2]+c[2]+e[2])*0.25f) <= 0) continue;
            float light = Math.clamp(0.60f + 0.44f*(n[0]*0.42f + n[1]*0.62f + n[2]*0.66f), 0.48f, 1.14f);
            float ua = uvs[f][0], va = uvs[f][1], ub = ua + uvs[f][2], vb = va + uvs[f][3];
            tri(out, zBuf, skin, a, b, c, ua, va, ub, va, ub, vb, ua, va, ub, vb, camY, light, ov);
            tri(out, zBuf, skin, a, c, e, ua, va, ub, vb, ua, vb, ua, va, ub, vb, camY, light, ov);
        }
    }

    private static void tri(NativeImage out, float[] zBuf, NativeImage skin, float[] p0, float[] p1, float[] p2,
                            float u0, float v0, float u1, float v1, float u2, float v2, float uMin, float vMin, float uMax, float vMax, float camY, float light, boolean ov) {
        float d0 = CAM_Z - p0[2], d1 = CAM_Z - p1[2], d2 = CAM_Z - p2[2];
        if (d0 <= 1f || d1 <= 1f || d2 <= 1f) return;
        float x0 = CW*0.5f + (p0[0]*FOCAL)/d0, y0 = CH*0.58f - ((p0[1]-camY)*FOCAL)/d0;
        float x1 = CW*0.5f + (p1[0]*FOCAL)/d1, y1 = CH*0.58f - ((p1[1]-camY)*FOCAL)/d1;
        float x2 = CW*0.5f + (p2[0]*FOCAL)/d2, y2 = CH*0.58f - ((p2[1]-camY)*FOCAL)/d2;
        float area = (x1 - x0)*(y2 - y0) - (y1 - y0)*(x2 - x0);
        if (Math.abs(area) < 0.01f) return;
        float inv = 1f / area;
        int minX = Math.max(0, (int)Math.floor(Math.min(x0, Math.min(x1, x2)))), maxX = Math.min(CW - 1, (int)Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int minY = Math.max(0, (int)Math.floor(Math.min(y0, Math.min(y1, y2)))), maxY = Math.min(CH - 1, (int)Math.ceil(Math.max(y0, Math.max(y1, y2))));
        int sw = skin.getWidth() - 1, sh = skin.getHeight() - 1;
        for (int y = minY; y <= maxY; y++) { float py = y + 0.5f; for (int x = minX; x <= maxX; x++) {
            float px = x + 0.5f, w0 = ((x1-px)*(y2-py) - (y1-py)*(x2-px))*inv, w1 = ((x2-px)*(y0-py) - (y2-py)*(x0-px))*inv, w2 = 1f - w0 - w1;
            if (w0 < -0.001f || w1 < -0.001f || w2 < -0.001f) continue;
            float z = w0*p0[2] + w1*p1[2] + w2*p2[2]; int idx = y*CW + x;
            if (z <= zBuf[idx]) continue;
            float invZ = w0/d0 + w1/d1 + w2/d2;
            int tx = Math.clamp((int)Math.floor(Math.clamp((w0*u0/d0 + w1*u1/d1 + w2*u2/d2)/invZ, uMin, uMax - 0.001f)), 0, sw);
            int ty = Math.clamp((int)Math.floor(Math.clamp((w0*v0/d0 + w1*v1/d1 + w2*v2/d2)/invZ, vMin, vMax - 0.001f)), 0, sh);
            int col = skin.getPixel(tx, ty), a = (col >>> 24) & 255;
            if (ov ? (a < 28) : (a == 0)) continue;
            zBuf[idx] = z; out.setPixel(x, y, tintSunset(col, light));
        }}
    }

    private static float[] rot(float x, float y, float z, float rx, float ry, float rz) {
        if (rx != 0) { double r = Math.toRadians(rx), c = Math.cos(r), s = Math.sin(r); float ny = (float)(y*c - z*s); z = (float)(y*s + z*c); y = ny; }
        if (ry != 0) { double r = Math.toRadians(ry), c = Math.cos(r), s = Math.sin(r); float nx = (float)(x*c + z*s); z = (float)(-x*s + z*c); x = nx; }
        if (rz != 0) { double r = Math.toRadians(rz), c = Math.cos(r), s = Math.sin(r); float nx = (float)(x*c - y*s); y = (float)(x*s + y*c); x = nx; }
        return new float[]{x, y, z};
    }

    private static void drawShadow(NativeImage img, int cx, int cy, int rx, int ry) {
        for (int y = cy - ry; y <= cy + ry; y++) for (int x = cx - rx; x <= cx + rx; x++) {
            if (x < 0 || y < 0 || x >= CW || y >= CH) continue;
            double d = Math.hypot((x - cx) / (double) rx, (y - cy) / (double) ry);
            if (d < 1.0) img.setPixel(x, y, (((int) Math.round((1.0 - d * d) * 145)) << 24) | 0x06030C);
        }
    }

    private static int tintSunset(int argb, float light) {
        int r = Math.min(255, Math.round(((argb >>> 16) & 255) * light * 1.05f));
        int g = Math.min(255, Math.round(((argb >>> 8) & 255) * light * 0.99f));
        int b = Math.min(255, Math.round((argb & 255) * light * 0.96f));
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }

    private static NativeImage buildFallbackSkin(String key) {
        NativeImage img = blank(64, 64);
        int shirt = (new int[]{0xFFDC2626, 0xFF0284C7, 0xFF7C3AED, 0xFF059669, 0xFFD97706})[Math.abs(key.hashCode()) % 5];
        fill(img, 0, 0, 32, 16, 0xFFF1C27D); fill(img, 0, 8, 32, 3, 0xFF1A1625); fill(img, 8, 0, 8, 8, 0xFF1A1625);
        fill(img, 9, 12, 2, 1, 0xFF0F172A); fill(img, 13, 12, 2, 1, 0xFF0F172A);
        fill(img, 16, 16, 24, 16, shirt); fill(img, 40, 16, 16, 16, shirt); fill(img, 32, 48, 16, 16, shirt);
        fill(img, 0, 16, 16, 16, 0xFF1F2937); fill(img, 16, 48, 16, 16, 0xFF1F2937);
        fill(img, 4, 30, 4, 2, 0xFFE2E8F0); fill(img, 20, 62, 4, 2, 0xFFE2E8F0);
        return img;
    }

    private static NativeImage blank(int w, int h) { NativeImage i = new NativeImage(w, h, false); for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) i.setPixel(x, y, 0); return i; }
    private static void fill(NativeImage i, int x, int y, int w, int h, int c) { for (int yy = y; yy < y + h; yy++) for (int xx = x; xx < x + w; xx++) if (xx >= 0 && yy >= 0 && xx < i.getWidth() && yy < i.getHeight()) i.setPixel(xx, yy, c); }
    private static String norm(String n) { return (n == null || n.isBlank()) ? "player" : n.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_"); }
}
