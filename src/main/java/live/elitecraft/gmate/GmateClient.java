package live.elitecraft.gmate;

import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.GuildMember;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.network.GmateHandshake;
import live.elitecraft.gmate.network.GmateService;
import live.elitecraft.gmate.network.LiveNetworkAdapter;
import live.elitecraft.gmate.voice.InGameVcHud;
import live.elitecraft.gmate.voice.VoiceChatEngine;
import live.elitecraft.gmate.ui.screen.GmateQuickOverlayScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;

public class GmateClient implements ClientModInitializer {
    private static GmateService SERVICE = new LiveNetworkAdapter();
    private static boolean initialized = false;

    @Override
    public void onInitializeClient() {
        GmateConfig.load();
        GmateHandshake.register();
        ClientCommandRegistrationCallback.EVENT.register((d, r) -> d.register(ClientCommands.literal("gmate").executes(ctx -> { Minecraft mc = Minecraft.getInstance(); if (mc != null) mc.execute(() -> mc.gui.setScreen(new GmateQuickOverlayScreen())); return 1; })));
        ClientTickEvents.END_CLIENT_TICK.register(c -> { InGameVcHud.handleInGameHotkeys(c); VoiceChatEngine.tickPlayback(); });
        HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath("gmate", "vc_hud"),
            (gg, tickCounter) -> InGameVcHud.render(gg)
        );
    }

    public static synchronized void ensureConnected(String playerName) {
        GmateSessionStore session = GmateSessionStore.get();
        String prevName = session.username;
        boolean nameChanged = false;
        if (playerName != null && !playerName.isBlank() && !playerName.equals(session.username)) {
            session.username = playerName.trim();
            nameChanged = true;
        }
        if (!initialized) {
            SERVICE.initSampleData(session);
            initialized = true;
        } else if (nameChanged) {
            if (session.myGuild != null) {
                GuildMember old = session.myGuild.findMember(prevName);
                if (old != null && session.myGuild.findMember(session.username) == null) {
                    session.myGuild.members.remove(old);
                    session.myGuild.members.add(0, new GuildMember(session.username, "u-self",
                        old.role, old.presence, old.weeklyGlory, old.inGuildVc));
                }
            }
            if (SERVICE instanceof LiveNetworkAdapter live) {
                live.onUsernameUpdated(session.username);
            }
        }
        session.purgeExpiredMessages();
    }

    public static GmateService net() {
        return SERVICE;
    }

    public static void setService(GmateService customService) {
        if (customService != null) SERVICE = customService;
    }
}
