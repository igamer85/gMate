package live.elitecraft.gmate.ui.layout;

public final class UiScale {
    public static final float VIRTUAL_W = 1920f;
    public static final float VIRTUAL_H = 1080f;

    private final float scale;
    private final float offsetX;
    private final float offsetY;
    private final int screenW;
    private final int screenH;

    public UiScale(int scaledGuiWidth, int scaledGuiHeight) {
        this.screenW = Math.max(1, scaledGuiWidth);
        this.screenH = Math.max(1, scaledGuiHeight);
        this.scale = Math.min(screenW / VIRTUAL_W, screenH / VIRTUAL_H);
        this.offsetX = (screenW - VIRTUAL_W * scale) / 2f;
        this.offsetY = (screenH - VIRTUAL_H * scale) / 2f;
    }

    public float s(float virtualValue) { return virtualValue * scale; }
    public int x(float virtualX) { return Math.round(offsetX + virtualX * scale); }
    public int y(float virtualY) { return Math.round(offsetY + virtualY * scale); }
    public int w(float virtualWidth) { return Math.round(virtualWidth * scale); }
    public int h(float virtualHeight) { return Math.round(virtualHeight * scale); }

    public int right(float virtualRight, float virtualWidth) { return x(virtualRight - virtualWidth); }
    public int bottom(float virtualBottom, float virtualHeight) { return y(virtualBottom - virtualHeight); }
    public int centerX(float virtualCenter, float virtualWidth) { return x(virtualCenter - virtualWidth / 2f); }
    public int centerY(float virtualCenter, float virtualHeight) { return y(virtualCenter - virtualHeight / 2f); }

    public int screenW() { return screenW; }
    public int screenH() { return screenH; }
    public float scale() { return scale; }
}
