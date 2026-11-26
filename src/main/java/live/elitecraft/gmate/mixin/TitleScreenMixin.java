package live.elitecraft.gmate.mixin;

import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.ui.screen.AuthScreen;
import live.elitecraft.gmate.ui.screen.GmateLobbyScreen;
import live.elitecraft.gmate.ui.screen.MenuChoiceScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public class TitleScreenMixin {
  @Inject(method = "init", at = @At("HEAD"), cancellable = true)
  private void gmate$redirectLobby(CallbackInfo ci) {
    Minecraft mc = Minecraft.getInstance();
    GmateClient.ensureConnected(mc.getUser().getName());
    GmateSessionStore s = GmateSessionStore.get();
    if (!s.authenticated) {
      mc.gui.setScreen(new AuthScreen());
      ci.cancel();
    } else if (s.isNewRegistration || s.menuPreference == null || s.menuPreference.isBlank()) {
      mc.gui.setScreen(new MenuChoiceScreen());
      ci.cancel();
    } else if (!GmateConfig.get().useVanillaMenu) {
      mc.gui.setScreen(new GmateLobbyScreen());
      ci.cancel();
    }
  }
}
