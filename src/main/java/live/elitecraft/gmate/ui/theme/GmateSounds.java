package live.elitecraft.gmate.ui.theme;

import java.lang.reflect.Method;
import live.elitecraft.gmate.config.GmateConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

public final class GmateSounds {
    private GmateSounds() {}
    public static void playUiClick() { if (GmateConfig.get().soundUiClick) play("UI_BUTTON_CLICK", 1.0f, 0.35f); }
    public static void playFriendAlert() { if (GmateConfig.get().soundFriendAlert) play("EXPERIENCE_ORB_PICKUP", 1.15f, 0.45f); }
    public static void playDmAlert() { if (GmateConfig.get().soundDmAlert) play("NOTE_BLOCK_PLING", 1.25f, 0.45f); }
    public static void playSquadAlert() { if (GmateConfig.get().soundSquadAlert) play("PLAYER_LEVELUP", 1.1f, 0.45f); }

    private static void play(String soundField, float pitch, float volume) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getSoundManager() == null) return;
            Object ev = SoundEvents.class.getField(soundField).get(null);
            for (Method m : SimpleSoundInstance.class.getMethods()) {
                if (!m.getName().equals("forUI")) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 3 && p[0].isInstance(ev) && p[1] == float.class && p[2] == float.class) {
                    mc.getSoundManager().play((SimpleSoundInstance) m.invoke(null, ev, pitch, volume)); return;
                }
                if (p.length == 2 && p[0].isInstance(ev) && p[1] == float.class) {
                    mc.getSoundManager().play((SimpleSoundInstance) m.invoke(null, ev, pitch)); return;
                }
            }
        } catch (Throwable ignored) {}
    }
}
