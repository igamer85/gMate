package live.elitecraft.gmate.ui.theme;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

public final class GmateFonts {
    private static final Identifier HEADING_ID = Identifier.fromNamespaceAndPath("gmate", "heading");
    private static final Identifier BODY_ID = Identifier.fromNamespaceAndPath("gmate", "body");

    private static final Style HEADING_STYLE = buildStyle(HEADING_ID);
    private static final Style BODY_STYLE = buildStyle(BODY_ID);

    private GmateFonts() {}

    public static Component heading(String text) {
        return Component.literal(text == null ? "" : text).withStyle(HEADING_STYLE);
    }

    public static Component body(String text) {
        return Component.literal(text == null ? "" : text).withStyle(BODY_STYLE);
    }

    public static int headingWidth(Font f, String text) {
        return f.width(heading(text));
    }

    public static int bodyWidth(Font f, String text) {
        return f.width(body(text));
    }

    public static void drawHeading(GuiGraphicsExtractor g, Font f, String text, int x, int y, int color) {
        g.text(f, heading(text), x, y, color);
    }

    public static void drawHeadingCentered(GuiGraphicsExtractor g, Font f, String text, int cx, int y, int color) {
        Component c = heading(text);
        g.text(f, c, cx - f.width(c) / 2, y, color);
    }

    public static void drawHeadingClipped(GuiGraphicsExtractor g, Font f, String text, int x, int y, int maxW, int color) {
        Component c = heading(clip(f, text, maxW, true));
        g.text(f, c, x, y, color);
    }

    public static void drawBody(GuiGraphicsExtractor g, Font f, String text, int x, int y, int color) {
        g.text(f, body(text), x, y, color);
    }

    public static void drawBodyCentered(GuiGraphicsExtractor g, Font f, String text, int cx, int y, int color) {
        Component c = body(text);
        g.text(f, c, cx - f.width(c) / 2, y, color);
    }

    public static void drawBodyClipped(GuiGraphicsExtractor g, Font f, String text, int x, int y, int maxW, int color) {
        Component c = body(clip(f, text, maxW, false));
        g.text(f, c, x, y, color);
    }

    public static String clip(Font f, String text, int maxW, boolean isHeading) {
        if (text == null || text.isEmpty()) return "";
        if (text.length() <= 2 || maxW <= 6) return text;
        int full = isHeading ? headingWidth(f, text) : bodyWidth(f, text);
        if (full <= maxW) return text;
        String dots = "..";
        int end = text.length();
        while (end > 1) {
            String sub = text.substring(0, end) + dots;
            int w = isHeading ? headingWidth(f, sub) : bodyWidth(f, sub);
            if (w <= maxW) return sub;
            end--;
        }
        return text.substring(0, 1);
    }

    private static Style buildStyle(Identifier id) {
        try {
            for (Method m : Style.class.getMethods()) {
                if (!m.getName().equals("withFont") || m.getParameterCount() != 1) continue;
                Class<?> pt = m.getParameterTypes()[0];
                if (pt.isAssignableFrom(Identifier.class)) {
                    return (Style) m.invoke(Style.EMPTY, id);
                }
                for (Class<?> nested : pt.getDeclaredClasses()) {
                    try {
                        Constructor<?> c = nested.getDeclaredConstructor(Identifier.class);
                        c.setAccessible(true);
                        return (Style) m.invoke(Style.EMPTY, c.newInstance(id));
                    } catch (Throwable ignored) {}
                }
                for (Method fm : pt.getMethods()) {
                    if (Modifier.isStatic(fm.getModifiers()) && fm.getParameterCount() == 1
                        && fm.getParameterTypes()[0].isAssignableFrom(Identifier.class)
                        && pt.isAssignableFrom(fm.getReturnType())) {
                        return (Style) m.invoke(Style.EMPTY, fm.invoke(null, id));
                    }
                }
            }
        } catch (Throwable ignored) {}
        return Style.EMPTY;
    }
}
