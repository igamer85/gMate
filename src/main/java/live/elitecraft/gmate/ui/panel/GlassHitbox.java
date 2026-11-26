package live.elitecraft.gmate.ui.panel;

import live.elitecraft.gmate.bridge.GmateTextureLoader;
import live.elitecraft.gmate.bridge.McUiBridge;
import live.elitecraft.gmate.ui.theme.GmateFonts;
import live.elitecraft.gmate.ui.theme.SunsetGlassTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class GlassHitbox {
    public enum Style { PRIMARY, SECONDARY, SUCCESS, DANGER, ACCENT_CYAN, TAB, GHOST }

    public final int x, y, w, h;
    public final String label;
    public final String iconAsset;
    public final Style style;
    public final boolean enabled;
    public final boolean headingFont;
    public final int badgeCount;
    public final Runnable onClick;

    public GlassHitbox(int x, int y, int w, int h, String label, Style style, boolean enabled, Runnable onClick) {
        this(x, y, w, h, label, null, style, enabled, false, 0, onClick);
    }

    public GlassHitbox(int x, int y, int w, int h, String label, String iconAsset, Style style,
                       boolean enabled, Runnable onClick) {
        this(x, y, w, h, label, iconAsset, style, enabled, false, 0, onClick);
    }

    public GlassHitbox(int x, int y, int w, int h, String label, String iconAsset, Style style,
                       boolean enabled, boolean headingFont, int badgeCount, Runnable onClick) {
        this.x = x; this.y = y; this.w = w; this.h = h;
        this.label = label; this.iconAsset = iconAsset;
        this.style = style; this.enabled = enabled;
        this.headingFont = headingFont; this.badgeCount = badgeCount;
        this.onClick = onClick == null ? null : () -> { live.elitecraft.gmate.ui.theme.GmateSounds.playUiClick(); onClick.run(); };
    }

    public boolean hit(double mx, double my) {
        return enabled && mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    public void draw(GuiGraphicsExtractor g, Font f, int mx, int my) {
        boolean hov = enabled && mx >= x && mx <= x + w && my >= y && my <= y + h;

        if (style != Style.GHOST) {
            // Soft drop shadow
            g.fill(x + 1, y + 2, x + w + 2, y + h + 2, 0x55030208);

            int top = fillTop(hov);
            int bot = fillBottom(hov);
            g.fillGradient(x, y, x + w, y + h, top, bot);

            // Subtle texture overlay from bundled pack if available
            String tex = assetForStyle(hov);
            if (tex != null && GmateTextureLoader.draw(g, tex, x, y, w, h, 256)) {
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, style == Style.PRIMARY ? 0x26000000 : 0x52090614);
            }

            // Crisp border + top sheen + active corner ticks
            int border = borderCol(hov);
            g.fill(x, y, x + w, y + 1, border);
            g.fill(x, y + h - 1, x + w, y + h, border);
            g.fill(x, y, x + 1, y + h, border);
            g.fill(x + w - 1, y, x + w, y + h, border);
            g.fill(x + 1, y + 1, x + w - 1, y + 2, hov ? 0x55FFFFFF : 0x28FFFFFF);

            if (style == Style.PRIMARY || hov) {
                McUiBridge.drawCornerTicks(g, x, y, w, h,
                    style == Style.PRIMARY ? SunsetGlassTheme.ACCENT_GOLD_BRIGHT : border);
            }
        }

        int textCol = textCol(hov);
        int iconSize = Math.min(11, Math.max(8, h - 6));
        boolean hasIcon = iconAsset != null && !iconAsset.isEmpty();
        boolean hasText = label != null && !label.isEmpty();
        int textY = y + (h - 8) / 2;

        if (hasIcon && !hasText) {
            if (!McUiBridge.drawIcon(g, iconAsset, x + (w - iconSize) / 2, y + (h - iconSize) / 2, iconSize)) {
                GmateFonts.drawBodyCentered(g, f, "•", x + w / 2, textY, textCol);
            }
        } else if (hasIcon) {
            int ix = x + 5;
            int iy = y + (h - iconSize) / 2;
            boolean ok = McUiBridge.drawIcon(g, iconAsset, ix, iy, iconSize);
            int tx = ok ? (ix + iconSize + 4) : (x + 5);
            int maxW = Math.max(8, w - (tx - x) - 4);
            if (headingFont) GmateFonts.drawHeadingClipped(g, f, label, tx, textY, maxW, textCol);
            else GmateFonts.drawBodyClipped(g, f, label, tx, textY, maxW, textCol);
        } else if (hasText) {
            int pad = w <= 24 ? 2 : 6;
            String clipped = GmateFonts.clip(f, label, Math.max(6, w - pad), headingFont);
            if (headingFont) GmateFonts.drawHeadingCentered(g, f, clipped, x + w / 2, textY, textCol);
            else GmateFonts.drawBodyCentered(g, f, clipped, x + w / 2, textY, textCol);
        }

        if (badgeCount > 0) {
            McUiBridge.drawNotifyDot(g, f, badgeCount, x + w - 10, y - 4);
        }
    }

    private String assetForStyle(boolean hov) {
        if (!enabled) return "buttons/button_disabled.png";
        return switch (style) {
            case PRIMARY -> "buttons/button_primary.png";
            case SUCCESS -> "buttons/button_success.png";
            case DANGER -> "buttons/button_danger.png";
            case TAB -> hov ? "buttons/button_selected.png" : "buttons/button_tab.png";
            case SECONDARY -> hov ? "buttons/button_selected.png" : "buttons/button_secondary.png";
            default -> null;
        };
    }

    private int fillTop(boolean hov) {
        if (!enabled) return 0x88151220;
        return switch (style) {
            case PRIMARY -> hov ? 0xFFFFCA3A : 0xFFEA8C12;
            case SUCCESS -> hov ? 0xFF22C55E : 0xFF168A42;
            case DANGER -> hov ? 0xFFEF4444 : 0xFFAE1E2A;
            case ACCENT_CYAN -> hov ? 0xFF0EA5E9 : 0xFF0369A1;
            case TAB -> hov ? 0xEC291D3D : 0xCC120D20;
            default -> hov ? 0xEE2B1E42 : 0xD8130E22;
        };
    }

    private int fillBottom(boolean hov) {
        if (!enabled) return 0x880C0A14;
        return switch (style) {
            case PRIMARY -> hov ? 0xFFE58208 : 0xFFC45B08;
            case SUCCESS -> hov ? 0xFF15803D : 0xFF0E5E2D;
            case DANGER -> hov ? 0xFFB91C1C : 0xFF7F121B;
            case ACCENT_CYAN -> hov ? 0xFF0369A1 : 0xFF0C4A6E;
            case TAB -> hov ? 0xEC1B132B : 0xCC0A0714;
            default -> hov ? 0xEE1C132E : 0xD80A0714;
        };
    }

    private int borderCol(boolean hov) {
        if (!enabled) return 0x4464748B;
        return switch (style) {
            case PRIMARY -> SunsetGlassTheme.ACCENT_GOLD_BRIGHT;
            case SUCCESS -> 0xFF86EFAC;
            case DANGER -> 0xFFFCA5A5;
            case ACCENT_CYAN -> 0xFF7DD3FC;
            default -> hov ? SunsetGlassTheme.ACCENT_GOLD : SunsetGlassTheme.BORDER_SUBTLE;
        };
    }

    private int textCol(boolean hov) {
        if (!enabled) return 0xFF64748B;
        if (style == Style.PRIMARY) return 0xFFFFFAF0;
        return hov ? SunsetGlassTheme.ACCENT_GOLD_BRIGHT : SunsetGlassTheme.TEXT_PRIMARY;
    }
}
