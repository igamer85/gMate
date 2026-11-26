package live.elitecraft.gmate.bridge;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import live.elitecraft.gmate.ui.theme.GmateAssets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class GmateTextureLoader {
    private static final Map<String, Identifier> LOADED = new HashMap<>();
    private static final Map<String, int[]> DIMS = new HashMap<>();
    private static final Set<String> MISSING = new HashSet<>();

    private GmateTextureLoader() {}

    public static Identifier get(String assetKey, int maxDim) {
        if (LOADED.containsKey(assetKey)) return LOADED.get(assetKey);
        if (MISSING.contains(assetKey)) return null;

        NativeImage img = readImage(assetKey);
        if (img == null) { MISSING.add(assetKey); return null; }

        NativeImage scaled = downscaleIfNeeded(img, maxDim);
        if (scaled != img) img.close();

        String cleanPath = "dyn_" + assetKey.toLowerCase().replaceAll("[^a-z0-9/_.-]", "_");
        Identifier id = Identifier.fromNamespaceAndPath("gmate", cleanPath);
        DynamicTexture tex = new DynamicTexture(() -> "gmate_" + cleanPath, scaled);
        Minecraft.getInstance().getTextureManager().register(id, tex);

        LOADED.put(assetKey, id);
        DIMS.put(assetKey, new int[]{scaled.getWidth(), scaled.getHeight()});
        return id;
    }

    public static boolean draw(GuiGraphicsExtractor g, String assetKey, int x, int y, int w, int h, int maxDim) {
        Identifier id = get(assetKey, maxDim);
        if (id == null || w <= 0 || h <= 0) return false;
        g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0.0f, 0.0f, w, h, w, h);
        return true;
    }

    public static boolean drawCover(GuiGraphicsExtractor g, String assetKey, int screenW, int screenH) {
        Identifier id = get(assetKey, 1600);
        if (id == null) return false;
        int[] d = DIMS.getOrDefault(assetKey, new int[]{16, 9});
        float scale = Math.max(screenW / (float) d[0], screenH / (float) d[1]);
        int dw = Math.max(screenW, Math.round(d[0] * scale));
        int dh = Math.max(screenH, Math.round(d[1] * scale));
        g.blit(RenderPipelines.GUI_TEXTURED, id, (screenW - dw) / 2, (screenH - dh) / 2, 0.0f, 0.0f, dw, dh, dw, dh);
        return true;
    }

    public static void clearCache() { LOADED.clear(); DIMS.clear(); MISSING.clear(); }

    private static NativeImage readImage(String assetKey) {
        // Load directly from inside the mod .jar first
        try (InputStream in = GmateTextureLoader.class.getResourceAsStream("/assets/gmate/textures/gui/" + assetKey)) {
            if (in != null) return NativeImage.read(in);
        } catch (Throwable ignored) {}
        // Optional local override fallback
        Path p = GmateAssets.resolveAsset(assetKey);
        if (Files.exists(p)) {
            try (InputStream in = Files.newInputStream(p)) { return NativeImage.read(in); }
            catch (Throwable ignored) {}
        }
        return null;
    }

    private static NativeImage downscaleIfNeeded(NativeImage src, int maxDim) {
        int sw = src.getWidth(), sh = src.getHeight();
        if (sw <= maxDim && sh <= maxDim) return src;
        float ratio = Math.min(maxDim / (float) sw, maxDim / (float) sh);
        int nw = Math.max(1, Math.round(sw * ratio)), nh = Math.max(1, Math.round(sh * ratio));
        NativeImage dst = new NativeImage(nw, nh, false);
        for (int y = 0; y < nh; y++) {
            int sy = Math.min(sh - 1, (y * sh) / nh);
            for (int x = 0; x < nw; x++) dst.setPixel(x, y, src.getPixel(Math.min(sw - 1, (x * sw) / nw), sy));
        }
        return dst;
    }
}
