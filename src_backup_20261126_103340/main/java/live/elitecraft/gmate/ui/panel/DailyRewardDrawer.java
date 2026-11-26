package live.elitecraft.gmate.ui.panel;

import java.util.List;
import java.util.function.Consumer;
import live.elitecraft.gmate.GmateClient;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.config.GmateConfig;
import live.elitecraft.gmate.core.model.LobbyCosmetic;
import live.elitecraft.gmate.core.state.GmateSessionStore;
import live.elitecraft.gmate.ui.stage.SquadStageRenderer;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class DailyRewardDrawer {
    public enum RewardTab { DAILY, WARDROBE }
    private DailyRewardDrawer() {}

    public static void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                            GmateSessionStore s, RewardTab tab, Consumer<RewardTab> onSwitchTab,
                            List<GlassHitbox> hits, Runnable onClose) {
        McUiBridge.drawPanel(g, "panels/panel_popup.png", x, y, w, h, true);
        GmateFonts.drawHeading(g, f, "REWARDS & STYLE", x + 10, y + 7, SunsetGlassTheme.ACCENT_GOLD);
        hits.add(new GlassHitbox(x + w - 21, y + 5, 15, 14, "X", GlassHitbox.Style.DANGER, true, onClose));
        int ty = y + 22, tw = (w - 20) / 2;
        hits.add(new GlassHitbox(x + 8, ty, tw, 15, "Daily Rewards", null,
            tab == RewardTab.DAILY ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false,
            s.canClaimDailyRewardToday() ? 1 : 0, () -> onSwitchTab.accept(RewardTab.DAILY)));
        hits.add(new GlassHitbox(x + 12 + tw, ty, tw, 15, "Emotes & Style", null,
            tab == RewardTab.WARDROBE ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, true, false, 0,
            () -> onSwitchTab.accept(RewardTab.WARDROBE)));
        if (tab == RewardTab.DAILY) drawDailyTab(g, f, x, ty + 20, w, h - 46, s, hits);
        else drawWardrobeTab(g, f, x, ty + 20, w, h - 46, s, hits);
    }

    private static void drawBadge(GuiGraphicsExtractor g, Font f, int bx, int by, LobbyCosmetic item) {
        g.fill(bx, by, bx + 16, by + 16, 0xFF131826);
        g.fill(bx, by, bx + 16, by + 1, item.tier.color);
        g.fill(bx, by + 15, bx + 16, by + 16, item.tier.color);
        GmateFonts.drawBodyCentered(g, f, item.badge, bx + 8, by + 4, item.tier.color);
    }

    private static void drawDailyTab(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                     GmateSessionStore s, List<GlassHitbox> hits) {
        GmateConfig c = GmateConfig.get();
        int nextDay = s.nextRewardDayNumber();
        boolean canClaim = s.canClaimDailyRewardToday();
        GmateFonts.drawBody(g, f, "Streak: " + c.dailyRewardStreak + "d • Next: Day " + nextDay, x + 10, y, SunsetGlassTheme.ACCENT_GOLD_BRIGHT);
        int ry = y + 13, shown = 0;
        for (LobbyCosmetic item : LobbyCosmetic.CATALOG) {
            if (item.rewardDay <= 0 || item.id.equals("hat_halo")) continue;
            if (ry + 21 > y + h - 22 || (shown >= 5 && item.rewardDay < nextDay - 1)) continue;
            boolean owned = c.unlockedCosmetics.contains(item.id), isToday = (item.rewardDay == nextDay);
            g.fill(x + 8, ry, x + w - 8, ry + 19, isToday ? SunsetGlassTheme.GLASS_ROW_SEL : SunsetGlassTheme.GLASS_ROW);
            g.fill(x + 8, ry, x + 10, ry + 19, item.tier.color);
            drawBadge(g, f, x + 13, ry + 1, item);
            GmateFonts.drawBodyClipped(g, f, "D" + item.rewardDay + ": " + item.name, x + 33, ry + 2, Math.max(30, w - 88), item.tier.color);
            GmateFonts.drawBody(g, f, item.category.label + " • " + item.tier.label, x + 33, ry + 10, SunsetGlassTheme.TEXT_MUTED);
            String tag = owned ? "OWNED" : (isToday && canClaim ? "READY" : "LOCKED");
            int col = owned ? SunsetGlassTheme.STATUS_OK : (isToday && canClaim ? SunsetGlassTheme.ACCENT_GOLD : SunsetGlassTheme.TEXT_MUTED);
            GmateFonts.drawBody(g, f, tag, x + w - 42, ry + 6, col);
            ry += 21; shown++;
        }
        hits.add(new GlassHitbox(x + 8, y + h - 20, w - 16, 18, canClaim ? ("CLAIM DAY " + nextDay + " REWARD") : "CLAIMED TODAY",
            null, canClaim ? GlassHitbox.Style.PRIMARY : GlassHitbox.Style.TAB, canClaim, true, 0, () -> GmateClient.net().claimDailyReward()));
    }

    private static void drawWardrobeTab(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h,
                                        GmateSessionStore s, List<GlassHitbox> hits) {
        GmateConfig c = GmateConfig.get();
        int ry = y;
        for (LobbyCosmetic item : LobbyCosmetic.CATALOG) {
            if (ry + 20 > y + h) break;
            boolean owned = item.isDefaultUnlocked() || c.unlockedCosmetics.contains(item.id);
            boolean eq = (item.category == LobbyCosmetic.Category.HAT && item.id.equalsIgnoreCase(c.equippedHatId))
                || (item.category == LobbyCosmetic.Category.CAPE && item.id.equalsIgnoreCase(c.equippedCapeId));
            g.fill(x + 8, ry, x + w - 8, ry + 18, eq ? SunsetGlassTheme.GLASS_ROW_SEL : SunsetGlassTheme.GLASS_ROW);
            g.fill(x + 8, ry, x + 10, ry + 18, item.tier.color);
            drawBadge(g, f, x + 13, ry + 1, item);
            GmateFonts.drawBodyClipped(g, f, item.name, x + 33, ry + 1, Math.max(30, w - 92), owned ? item.tier.color : SunsetGlassTheme.TEXT_MUTED);
            GmateFonts.drawBody(g, f, item.category.label + (item.isDefaultUnlocked() ? " • Free" : " • D" + item.rewardDay), x + 33, ry + 9, SunsetGlassTheme.TEXT_MUTED);
            String cid = item.id;
            if (item.category == LobbyCosmetic.Category.EMOTE) {
                if (owned) hits.add(new GlassHitbox(x + w - 50, ry + 2, 40, 14, "Play", GlassHitbox.Style.ACCENT_CYAN, true, () -> SquadStageRenderer.triggerEmote(cid, s)));
                else GmateFonts.drawBody(g, f, "Day " + item.rewardDay, x + w - 40, ry + 5, SunsetGlassTheme.TEXT_MUTED);
            } else if (eq) {
                String rem = item.category == LobbyCosmetic.Category.HAT ? "REMOVE_HAT" : "REMOVE_CAPE";
                hits.add(new GlassHitbox(x + w - 54, ry + 2, 44, 14, "Remove", GlassHitbox.Style.DANGER, true, () -> GmateClient.net().equipCosmetic(rem)));
            } else if (owned) {
                hits.add(new GlassHitbox(x + w - 50, ry + 2, 40, 14, "Equip", GlassHitbox.Style.SUCCESS, true, () -> GmateClient.net().equipCosmetic(cid)));
            } else GmateFonts.drawBody(g, f, "Day " + item.rewardDay, x + w - 40, ry + 5, SunsetGlassTheme.TEXT_MUTED);
            ry += 20;
        }
    }
}
