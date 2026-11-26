package live.elitecraft.gmate.ui.screen;

import java.util.*;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.*;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.network.GmateHandshake;
import live.elitecraft.gmate.ui.panel.GlassHitbox;
import live.elitecraft.gmate.ui.theme.*;
import live.elitecraft.gmate.voice.VoiceChatEngine;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class GmateQuickOverlayScreen extends Screen {
    private final List<GlassHitbox> hits = new ArrayList<>();
    private EditBox inputBox;
    private int tab = 0;

    public GmateQuickOverlayScreen() { super(Component.literal("gMate Quick")); }

    @Override protected void init() {
        int pw = Math.min(292, width - 16), ph = Math.min(212, height - 20);
        int px = (width - pw) / 2, py = (height - ph) / 2;
        inputBox = addRenderableWidget(new EditBox(font, px + 8, py + ph - 24, pw - 58, 16, Component.literal("Chat")));
        inputBox.setMaxLength(160);
        inputBox.setHint(Component.literal("Type message..."));
    }

    private void sendMsg() {
        String txt = inputBox == null ? "" : inputBox.getValue().trim();
        if (txt.isEmpty()) return;
        if (tab == 0) GmateClient.net().sendWorldChat(txt);
        else if (tab == 1) GmateClient.net().sendTeamChat(txt);
        else if (tab == 2) GmateClient.net().sendGuildChat(txt);
        inputBox.setValue("");
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).hit(e.x(), e.y())) { hits.get(i).onClick.run(); return true; }
        return super.mouseClicked(e, dbl);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float dt) {}

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        GmateSessionStore s = GmateSessionStore.get(); GmateConfig c = GmateConfig.get();
        int pw = Math.min(292, width - 16), ph = Math.min(212, height - 20);
        int px = (width - pw) / 2, py = (height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xFF0B0E16);
        g.fill(px, py, px + pw, py + 22, 0xFF131826);
        g.fill(px, py, px + pw, py + 1, SunsetGlassTheme.ACCENT_GOLD);
        GmateFonts.drawBody(g, font, "gMate", px + 8, py + 7, SunsetGlassTheme.ACCENT_GOLD);
        hits.clear();

        hits.add(new GlassHitbox(px + 52, py + 4, 68, 14, "VC: " + s.activeVoiceChannel.label, GlassHitbox.Style.ACCENT_CYAN, true,
            () -> { GmateClient.net().cycleVoiceChannel(); VoiceChatEngine.syncCaptureState(); }));
        hits.add(new GlassHitbox(px + 124, py + 4, 48, 14, s.selfMuted ? "Muted" : "Mic On",
            s.selfMuted ? GlassHitbox.Style.DANGER : GlassHitbox.Style.SUCCESS, true,
            () -> { GmateClient.net().toggleSelfMute(); VoiceChatEngine.syncCaptureState(); }));
        hits.add(new GlassHitbox(px + 176, py + 4, 44, 14, "HUDs", GlassHitbox.Style.SECONDARY, true, () -> minecraft.gui.setScreen(new GmateHudLayoutScreen(this))));
        hits.add(new GlassHitbox(px + 224, py + 4, 42, 14, "Lobby", GlassHitbox.Style.SECONDARY, true, () -> minecraft.gui.setScreen(new GmateLobbyScreen())));
        hits.add(new GlassHitbox(px + pw - 20, py + 4, 15, 14, "X", GlassHitbox.Style.DANGER, true, () -> minecraft.gui.setScreen(null)));

        String[] labels = {"World", "Team", "Guild", "Friends", "Style"};
        int tw = (pw - 24) / 5;
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            hits.add(new GlassHitbox(px + 8 + i * (tw + 2), py + 26, tw, 15, labels[i], tab == i ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, () -> tab = idx));
        }

        int cy = py + 46, bodyH = ph - (tab < 3 ? 76 : 54);
        g.fill(px + 8, cy, px + pw - 8, cy + bodyH, 0xFF0F131F);
        if (inputBox != null) inputBox.visible = (tab < 3);

        if (tab < 3) {
            List<ChatMessage> list = tab == 0 ? s.worldChat : (tab == 1 ? s.teamChat : s.guildChat);
            int max = Math.max(2, (bodyH - 6) / 11), ly = cy + 4;
            if (list.isEmpty()) GmateFonts.drawBody(g, font, "No messages yet.", px + 14, ly, SunsetGlassTheme.TEXT_MUTED);
            else for (int i = Math.max(0, list.size() - max); i < list.size(); i++) {
                ChatMessage m = list.get(i);
                int col = tab == 1 ? 0xFF4ADE80 : (tab == 2 ? 0xFF38BDF8 : 0xFFF8FAFC);
                String line = (m.system ? "" : (m.guildTag.isEmpty() ? "" : "[" + m.guildTag + "] ") + m.sender + ": ") + m.text;
                GmateFonts.drawBodyClipped(g, font, line, px + 12, ly, pw - 24, m.system ? 0xFFFBBF24 : col);
                ly += 11;
            }
            hits.add(new GlassHitbox(px + pw - 46, py + ph - 24, 38, 16, "Send", GlassHitbox.Style.PRIMARY, true, this::sendMsg));
        } else if (tab == 3) {
            int ly = cy + 4, shown = 0;
            for (FriendEntry fr : s.friends) {
                if (ly + 16 > cy + bodyH) break;
                g.fill(px + 12, ly + 4, px + 16, ly + 8, fr.presence != PresenceState.OFFLINE ? 0xFF4ADE80 : 0xFF64748B);
                GmateFonts.drawBodyClipped(g, font, fr.username, px + 20, ly + 2, pw - 92, SunsetGlassTheme.TEXT_PRIMARY);
                hits.add(new GlassHitbox(px + pw - 62, ly, 48, 13, "Invite", GlassHitbox.Style.SUCCESS, true, () -> GmateClient.net().inviteFriend(fr.username)));
                ly += 16; shown++;
            }
            if (shown == 0) GmateFonts.drawBody(g, font, "No friends online.", px + 14, cy + 6, SunsetGlassTheme.TEXT_MUTED);
        } else {
            int ly = cy + 4;
            for (LobbyCosmetic item : LobbyCosmetic.CATALOG) {
                if (ly + 15 > cy + bodyH) break;
                if (!item.isDefaultUnlocked() && !c.unlockedCosmetics.contains(item.id)) continue;
                boolean eq = item.id.equalsIgnoreCase(c.equippedHatId) || item.id.equalsIgnoreCase(c.equippedCapeId);
                GmateFonts.drawBodyClipped(g, font, "[" + item.category.label + "] " + item.name, px + 14, ly + 3, pw - 92, item.tier.color);
                String cid = item.id;
                if (item.category == LobbyCosmetic.Category.EMOTE) {
                    hits.add(new GlassHitbox(px + pw - 64, ly + 1, 50, 13, "Emote", GlassHitbox.Style.ACCENT_CYAN, true, () -> {
                        GmateHandshake.sendCosmeticSync(c.equippedHatId, c.equippedCapeId, cid);
                        s.statusBanner = "Played " + item.name + "!";
                        minecraft.gui.setScreen(null);
                    }));
                } else if (eq) {
                    String rem = item.category == LobbyCosmetic.Category.HAT ? "REMOVE_HAT" : "REMOVE_CAPE";
                    hits.add(new GlassHitbox(px + pw - 64, ly + 1, 50, 13, "Remove", GlassHitbox.Style.DANGER, true, () -> GmateClient.net().equipCosmetic(rem)));
                } else {
                    hits.add(new GlassHitbox(px + pw - 64, ly + 1, 50, 13, "Equip", GlassHitbox.Style.SUCCESS, true, () -> GmateClient.net().equipCosmetic(cid)));
                }
                ly += 16;
            }
        }
        for (GlassHitbox h : hits) h.draw(g, font, mx, my);
        super.extractRenderState(g, mx, my, dt);
    }
}
