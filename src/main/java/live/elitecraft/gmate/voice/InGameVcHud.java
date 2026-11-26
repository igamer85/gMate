package live.elitecraft.gmate.voice;

import java.util.*;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.*;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.ui.screen.GmateQuickOverlayScreen;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

public class InGameVcHud {
    private static boolean prevG = false, prevM = false, prevK = false;

    private static Screen getActiveScreen(Minecraft mc) {
    if (mc == null || mc.gui == null) return null;
    try { if (mc.getClass().getField("screen").get(mc) instanceof Screen sc) return sc; } catch (Throwable ignored) {}
    try { if (mc.gui.getClass().getField("screen").get(mc.gui) instanceof Screen sc) return sc; } catch (Throwable ignored) {}
    try { if (mc.gui.getClass().getMethod("screen").invoke(mc.gui) instanceof Screen sc) return sc; } catch (Throwable ignored) {}
    return null;
  }
  private static boolean hasActiveScreen(Minecraft mc) { return getActiveScreen(mc) != null; }

  public static void handleInGameHotkeys(Minecraft mc) {
    if (mc == null) return;
    Screen active = getActiveScreen(mc);
    if (mc.level == null && active instanceof net.minecraft.client.gui.screens.TitleScreen) {
      boolean kDown = GLFW.glfwGetKey(mc.getWindow().handle(), GLFW.GLFW_KEY_K) == GLFW.GLFW_PRESS;
      if (kDown && !prevK) mc.gui.setScreen(new live.elitecraft.gmate.ui.screen.GmateLobbyScreen());
      prevK = kDown; prevG = prevM = false; return;
    }
    if (mc.level == null || active != null) { prevG = prevM = prevK = false; return; }
    long win = mc.getWindow().handle();
        boolean gDown = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_G) == GLFW.GLFW_PRESS;
        boolean mDown = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_M) == GLFW.GLFW_PRESS;
        boolean kDown = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_K) == GLFW.GLFW_PRESS;

        if (gDown && !prevG) { GmateClient.net().cycleVoiceChannel(); VoiceChatEngine.syncCaptureState(); }
        if (mDown && !prevM) { GmateClient.net().toggleSelfMute(); VoiceChatEngine.syncCaptureState(); }
        if (kDown && !prevK) { mc.gui.setScreen(new GmateQuickOverlayScreen()); }
        prevG = gDown; prevM = mDown; prevK = kDown;
    }

    public static void render(GuiGraphicsExtractor gg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || hasActiveScreen(mc)) return;

        GmateSessionStore s = GmateSessionStore.get();
        GmateConfig c = GmateConfig.get();
        List<String> speakers = VoiceChatEngine.getActiveSpeakers();

        // 1. Compact VC Pill (Top-Left)
        int x = 8, y = 8, w = 148, h = 22;
        gg.fill(x, y, x + w, y + h, 0xCC0B0E16);
        gg.fill(x, y, x + w, y + 1, s.activeVoiceChannel.color);
        String micLabel = s.selfMuted ? "MUTE [M]" : (!VoiceChatEngine.isAudioAvailable() ? "NO-MIC" : "MIC [M]");
        int micCol = s.selfMuted ? 0xFFF87171 : (!VoiceChatEngine.isAudioAvailable() ? 0xFFFBBF24 : 0xFF4ADE80);
        GmateFonts.drawBody(gg, mc.font, s.activeVoiceChannel.label + " [K]", x + 6, y + 7, s.activeVoiceChannel.color);
        GmateFonts.drawBody(gg, mc.font, micLabel, x + w - GmateFonts.bodyWidth(mc.font, micLabel) - 6, y + 7, micCol);

        // 2. Mini Team HUD (No extra title — Mic icon + Name + Live HP Bar)
        if (c.showTeamHud && s.isInSquad() && !s.squad.isEmpty()) {
            renderTeamHud(gg, mc, s, c, speakers);
        }

        // 3. Colorful Side Mini-Chat HUD
        if (c.showSideChatHud) {
            renderSideChatHud(gg, mc, s, c);
        }
    }

    private static void renderTeamHud(GuiGraphicsExtractor gg, Minecraft mc, GmateSessionStore s,
                                      GmateConfig c, List<String> speakers) {
        int tx = c.teamHudX, ty = c.teamHudY;
        int tw = Math.max(96, Math.round(122 * c.teamHudScale));
        int rowH = Math.max(18, Math.round(20 * c.teamHudScale));
        int count = Math.min(4, s.squad.size());
        int totalH = count * rowH + 4;
        int bg = (((int)(Math.max(0.15f, Math.min(1f, c.teamHudOpacity)) * 255)) << 24) | 0x0B0E16;

        gg.fill(tx, ty, tx + tw, ty + totalH, bg);
        int ry = ty + 3;
        for (int i = 0; i < count; i++) {
            SquadMember m = s.squad.get(i);
            boolean isSelf = m.username.equalsIgnoreCase(s.username);
            boolean muted = isSelf ? s.selfMuted : m.voiceMuted;
            boolean speaking = !muted && isSpeaking(speakers, m.username);

            // Mic icon + active speaking ring
            int ix = tx + 4, iy = ry + 1;
            if (speaking) {
                gg.fill(ix - 1, iy - 1, ix + 11, iy + 11, 0xCC22C55E);
            }
            if (!McUiBridge.drawIcon(gg, muted ? "icons/icon_mic_off.png" : "icons/icon_mic_on.png", ix, iy, 10)) {
                gg.fill(ix + 2, iy + 2, ix + 8, iy + 8, muted ? 0xFFF87171 : (speaking ? 0xFF4ADE80 : 0xFF94A3B8));
            }

            // Player name
            int nameCol = speaking ? 0xFF86EFAC : (muted ? 0xFF94A3B8 : 0xFFF8FAFC);
            GmateFonts.drawBodyClipped(gg, mc.font, m.username, tx + 17, ry + 1, tw - 22, nameCol);

            // Live HP Bar
            float hpRatio = resolveHpRatio(mc, m.username);
            int bx = tx + 17, by = ry + 12, bw = tw - 23, bh = 4;
            gg.fill(bx, by, bx + bw, by + bh, 0xCC1E293B);
            if (hpRatio >= 0f) {
                int fillW = Math.max(1, Math.round(bw * Math.max(0f, Math.min(1f, hpRatio))));
                int hpCol = hpRatio > 0.5f ? 0xFF22C55E : (hpRatio > 0.25f ? 0xFFFACC15 : 0xFFEF4444);
                gg.fill(bx, by, bx + fillW, by + bh, hpCol);
            } else {
                gg.fill(bx, by, bx + bw, by + bh, 0x88475569);
            }
            ry += rowH;
        }
    }

    private static void renderSideChatHud(GuiGraphicsExtractor gg, Minecraft mc, GmateSessionStore s, GmateConfig c) {
        record Line(String tag, int col, String text, long ts) {}
        List<Line> lines = new ArrayList<>();
        synchronized (s.worldChat) {
            for (ChatMessage m : s.worldChat) lines.add(new Line("[WC] ", 0xFFFBBF24, fmt(m), m.timestampMs));
        }
        synchronized (s.teamChat) {
            for (ChatMessage m : s.teamChat) lines.add(new Line("[TC] ", 0xFF4ADE80, fmt(m), m.timestampMs));
        }
        synchronized (s.guildChat) {
            for (ChatMessage m : s.guildChat) lines.add(new Line("[GC] ", 0xFF38BDF8, fmt(m), m.timestampMs));
        }
        if (lines.isEmpty()) return;
        lines.sort(Comparator.comparingLong(l -> l.ts));

        int show = Math.min(4, lines.size());
        int cw = Math.max(120, Math.round(162 * c.chatHudScale));
        int lineH = Math.max(10, Math.round(11 * c.chatHudScale));
        int ch = show * lineH + 6;
        int cx = c.chatHudX, cy = c.chatHudY;
        int bg = (((int)(Math.max(0.15f, Math.min(1f, c.chatHudOpacity)) * 255)) << 24) | 0x0B0E16;

        gg.fill(cx, cy, cx + cw, cy + ch, bg);
        int ly = cy + 3;
        for (int i = lines.size() - show; i < lines.size(); i++) {
            Line l = lines.get(i);
            int tw = GmateFonts.bodyWidth(mc.font, l.tag);
            GmateFonts.drawBody(gg, mc.font, l.tag, cx + 4, ly, l.col);
            GmateFonts.drawBodyClipped(gg, mc.font, l.text, cx + 4 + tw, ly, cw - tw - 8, 0xFFF1F5F9);
            ly += lineH;
        }
    }

    private static String fmt(ChatMessage m) {
        return m.system ? m.text : (m.sender + ": " + m.text);
    }

    private static boolean isSpeaking(List<String> speakers, String name) {
        for (String sp : speakers) if (sp.equalsIgnoreCase(name)) return true;
        return false;
    }

    private static float resolveHpRatio(Minecraft mc, String username) {
        if (mc.player != null && mc.player.getName().getString().equalsIgnoreCase(username)) {
            return mc.player.getMaxHealth() > 0 ? mc.player.getHealth() / mc.player.getMaxHealth() : 1f;
        }
        if (mc.level != null) {
            for (Player p : mc.level.players()) {
                if (p.getName().getString().equalsIgnoreCase(username)) {
                    return p.getMaxHealth() > 0 ? p.getHealth() / p.getMaxHealth() : 1f;
                }
            }
        }
        return -1f; // Out of render distance
    }
}
