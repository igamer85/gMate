package live.elitecraft.gmate.ui.stage;

import java.util.List;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.LobbyCosmetic;
import live.elitecraft.gmate.core.model.SquadMember;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.network.GmateHandshake;
import live.elitecraft.gmate.ui.layout.UiScale;
import live.elitecraft.gmate.ui.theme.GmateAssets;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class SquadStageRenderer {
    public record StageHit(int x, int y, int w, int h, String username, boolean empty) {
        public boolean contains(double mx, double my) { return mx >= x && mx <= x + w && my >= y && my <= y + h; }
    }

    private static final float[] SOLO_SLOT = {960f, 958f, 1.08f};
    private static final float[][] SQUAD_SLOTS = {
        {960f, 922f, 1.04f}, {718f, 896f, 0.97f}, {835f, 836f, 0.90f}, {1202f, 898f, 0.97f}
    };

    private static float selfYaw = 0f, selfTargetYaw = 0f, selfStandProgress = 1f;
    private static boolean selfStandingInSquad = false;
    private static String activeEmoteId = "";
    private static long emoteStartNs = 0L, lastRenderNs = 0L;
    private static final java.util.Map<String, String> REMOTE_EMOTES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, Long> REMOTE_EMOTE_NS = new java.util.concurrent.ConcurrentHashMap<>();
    public static void onRemoteEmote(String u, String e) { if (u!=null && !u.isBlank() && e!=null && !e.isBlank()) { String k=u.trim().toLowerCase(); REMOTE_EMOTES.put(k,e); REMOTE_EMOTE_NS.put(k,System.nanoTime()); } }
    private static String getRemoteEmote(String u, long n) { if (u==null) return ""; String k=u.trim().toLowerCase(); String e=REMOTE_EMOTES.getOrDefault(k,""); if (!e.isEmpty() && (n-REMOTE_EMOTE_NS.getOrDefault(k,0L))*1e-9f>=2.85f) { REMOTE_EMOTES.remove(k); return ""; } return e; }
    private static float getRemoteEmoteSec(String u, long n) { if (u==null) return 0f; String k=u.trim().toLowerCase(); return REMOTE_EMOTES.containsKey(k) ? Math.max(0f,(n-REMOTE_EMOTE_NS.getOrDefault(k,n))*1e-9f) : 0f; }

    private SquadStageRenderer() {}

    public static boolean isSelfInSeatedSlot(GmateSessionStore s) {
        if (!s.isInSquad()) return false;
        for (int i = 0; i < s.squad.size(); i++)
            if (s.squad.get(i).username.equalsIgnoreCase(s.username)) return i == 0 || i == 1 || i == 3;
        return false;
    }

    public static boolean isSelfStanding(GmateSessionStore s) { return !isSelfInSeatedSlot(s) || selfStandingInSquad; }

    public static void toggleSelfStand(GmateSessionStore s) {
        if (!isSelfInSeatedSlot(s)) return;
        selfStandingInSquad = !selfStandingInSquad;
        if (!selfStandingInSquad) { selfTargetYaw = 0f; activeEmoteId = ""; s.statusBanner = ""; }
        else s.statusBanner = "";
    }

    public static void dragRotate(double dx, GmateSessionStore s) {
        if (!isSelfStanding(s)) { return; }
        selfTargetYaw += (float) (dx * 1.45);
    }

    public static void triggerEmote(String emoteId, GmateSessionStore s) {
        LobbyCosmetic em = LobbyCosmetic.byId(emoteId);
        if (em == null || em.category != LobbyCosmetic.Category.EMOTE) return;
        if (!GmateConfig.get().unlockedCosmetics.contains(em.id) && !em.isDefaultUnlocked()) { s.statusBanner = "Unlock " + em.name + " in Daily Rewards!"; return; }
        if (isSelfInSeatedSlot(s) && !selfStandingInSquad) selfStandingInSquad = true;
        activeEmoteId = em.id; emoteStartNs = System.nanoTime(); s.statusBanner = ""; live.elitecraft.gmate.ui.theme.GmateSounds.playUiClick(); if (live.elitecraft.gmate.GmateClient.net() instanceof live.elitecraft.gmate.network.LiveNetworkAdapter lna) lna.sendSquadEmote(em.id);
        GmateConfig c = GmateConfig.get();
        GmateHandshake.sendCosmeticSync(c.equippedHatId, c.equippedCapeId, em.id);
    }

    public static String getActiveEmoteId() { return activeEmoteId; }

    public static void render(GuiGraphicsExtractor g, Font font, UiScale ui, GmateSessionStore s, int mx, int my, List<StageHit> outHits) {
        long nowNs = System.nanoTime();
        float dt = lastRenderNs == 0L ? 0.016f : Math.min(0.05f, (nowNs - lastRenderNs) * 1e-9f);
        lastRenderNs = nowNs;
        float timeSec = (float) (nowNs * 1e-9);

        selfStandProgress += ((isSelfStanding(s) ? 1f : 0f) - selfStandProgress) * Math.min(1f, dt * 8.5f);
        if (!isSelfStanding(s)) selfTargetYaw = 0f;
        selfYaw += (selfTargetYaw - selfYaw) * Math.min(1f, dt * 12f);

        float emoteSec = 0f;
        if (!activeEmoteId.isEmpty()) {
            emoteSec = (nowNs - emoteStartNs) * 1e-9f;
            if (emoteSec >= 2.85f) { activeEmoteId = ""; emoteSec = 0f; }
        }

        if (!s.isInSquad()) {
            GmateConfig c = GmateConfig.get();
            drawSlot(g, font, ui, 4, SOLO_SLOT, s.username, s.myGuildTag(), c.equippedHatId, c.equippedCapeId,
                true, true, s.selfMuted, true, 1f, selfYaw, activeEmoteId, emoteSec, timeSec, mx, my, outHits);
            return;
        }
        int[] order = {2, 1, 3, 0};
        for (int idx : order) {
            float[] pt = SQUAD_SLOTS[idx];
            if (idx < s.squad.size()) {
                SquadMember m = s.squad.get(idx);
                boolean self = m.username.equalsIgnoreCase(s.username);
                String hat = self ? GmateConfig.get().equippedHatId : GmateConfig.parseHat(m.equippedCosmeticId);
                String cape = self ? GmateConfig.get().equippedCapeId : GmateConfig.parseCape(m.equippedCosmeticId);
                drawSlot(g, font, ui, idx, pt, m.username, m.guildTag, hat, cape, m.leader, m.ready, self ? s.selfMuted : m.voiceMuted,
                    self, self ? selfStandProgress : (idx == 2 ? 1f : 0f), self ? selfYaw : 0f,
                    self ? activeEmoteId : getRemoteEmote(m.username, nowNs), self ? emoteSec : getRemoteEmoteSec(m.username, nowNs), timeSec, mx, my, outHits);
            } else {
                int sh = Math.max(92, Math.round(ui.s(385f * pt[2]))), cx = ui.x(pt[0]), by = ui.y(pt[1]);
                drawGroundShadow(g, cx, by - 4, Math.round(sh * 0.24f), 0.55f);
                int iw = Math.max(54, ui.w(122f)), ih = Math.max(18, ui.h(34f));
                int ix = cx - iw / 2, iy = by - Math.round(sh * 0.24f) - ih / 2;
                boolean hov = mx >= ix && mx <= ix + iw && my >= iy && my <= iy + ih;
                g.fill(ix, iy, ix + iw, iy + ih, hov ? 0xEE2B1E42 : 0xB8110B1E);
                int bd = hov ? SunsetGlassTheme.ACCENT_GOLD : SunsetGlassTheme.BORDER_SUBTLE;
                g.fill(ix, iy, ix + iw, iy + 1, bd); g.fill(ix, iy + ih - 1, ix + iw, iy + ih, bd);
                g.fill(ix, iy, ix + 1, iy + ih, bd); g.fill(ix + iw - 1, iy, ix + iw, iy + ih, bd);
                GmateFonts.drawBodyCentered(g, font, "+ Invite", cx, iy + (ih - 8) / 2, hov ? SunsetGlassTheme.ACCENT_GOLD_BRIGHT : SunsetGlassTheme.TEXT_PRIMARY);
                outHits.add(new StageHit(ix, iy, iw, ih, "", true));
            }
        }
    }

    private static void drawSlot(GuiGraphicsExtractor g, Font font, UiScale ui, int poseIdx, float[] pt,
                                 String name, String guildTag, String hatId, String capeId, boolean leader, boolean ready,
                                 boolean muted, boolean isSelf, float standP, float yawOff, String emoteId, float emoteSec,
                                 float timeSec, int mx, int my, List<StageHit> outHits) {
        int baseH = Math.max(94, Math.round(ui.s(390f * pt[2]))), sw = Math.round(baseH * 0.75f);
        int cx = ui.x(pt[0]), by = ui.y(pt[1]), dx = cx - sw / 2, dy = by - baseH;
        drawGroundShadow(g, cx, by - Math.max(3, Math.round(baseH * 0.025f)), Math.round(sw * 0.34f), 1.0f);
        boolean active = isSelf && (Math.abs(selfTargetYaw - selfYaw) > 0.2f || Math.abs(standP - (standP > 0.5f ? 1f : 0f)) > 0.01f || !emoteId.isEmpty());
        Identifier tex = PlayerSkinCache.renderLiveSlot(poseIdx, name, poseIdx, standP, yawOff, hatId, capeId, emoteId, emoteSec, timeSec, active);
        if (tex != null) g.blit(RenderPipelines.GUI_TEXTURED, tex, dx, dy, 0.0f, 0.0f, sw, baseH, sw, baseH);

        String tag = (guildTag != null && !guildTag.isBlank()) ? ("[" + guildTag + "] ") : "";
        int tagW = tag.isEmpty() ? 0 : GmateFonts.bodyWidth(font, tag);
        int pw = Math.max(60, tagW + GmateFonts.bodyWidth(font, name) + 26), px = cx - pw / 2;
        int py = dy + Math.round(baseH * (standP > 0.5f ? 0.05f : 0.13f)) - 12;
        boolean hov = mx >= dx && mx <= dx + sw && my >= py && my <= by;
        if (leader && !McUiBridge.drawIcon(g, GmateAssets.iconCrown(), cx - 6, py - 13, 12))
            GmateFonts.drawBodyCentered(g, font, "★", cx, py - 10, SunsetGlassTheme.ACCENT_GOLD);
        g.fill(px, py, px + pw, py + 14, hov ? SunsetGlassTheme.GLASS_ROW_SEL : SunsetGlassTheme.GLASS_TOP);
        g.fill(px, py, px + pw, py + 1, 0x44FFFFFF);
        g.fill(px, py + 13, px + pw, py + 14, leader ? SunsetGlassTheme.ACCENT_GOLD : (ready ? SunsetGlassTheme.STATUS_OK : SunsetGlassTheme.BORDER_SUBTLE));
        g.fill(px + 4, py + 5, px + 7, py + 8, ready ? SunsetGlassTheme.STATUS_OK : SunsetGlassTheme.STATUS_WARN);
        int tx = px + 10;
        if (!tag.isEmpty()) { GmateFonts.drawBody(g, font, tag, tx, py + 3, SunsetGlassTheme.ACCENT_GOLD); tx += tagW; }
        GmateFonts.drawBody(g, font, name, tx, py + 3, SunsetGlassTheme.TEXT_PRIMARY);
        if (!McUiBridge.drawIcon(g, muted ? "icons/icon_mic_off.png" : "icons/icon_mic_on.png", px + pw - 13, py + 2, 10))
            GmateFonts.drawBody(g, font, muted ? "x" : "o", px + pw - 8, py + 3, muted ? SunsetGlassTheme.STATUS_DANGER : SunsetGlassTheme.STATUS_OK);
        outHits.add(new StageHit(dx, py, sw, by - py + 6, name, false));
    }

    private static void drawGroundShadow(GuiGraphicsExtractor g, int cx, int cy, int rx, float alphaMul) {
        int ry = Math.max(4, Math.round(rx * 0.26f));
        for (int y = -ry; y <= ry; y++) {
            double ny = (double) y / ry, span = Math.sqrt(Math.max(0.0, 1.0 - ny * ny));
            int hw = Math.max(1, (int) Math.round(rx * span));
            g.fill(cx - hw, cy + y, cx + hw, cy + y + 1, ((int) Math.round(52 * (1.0 - ny * ny) * alphaMul)) << 24);
            int iw = Math.max(1, (int) Math.round(hw * 0.62));
            g.fill(cx - iw, cy + y, cx + iw, cy + y + 1, ((int) Math.round(68 * (1.0 - ny * ny) * alphaMul)) << 24);
        }
    }
}
