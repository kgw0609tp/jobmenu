package com.jobmenu;

/**
 * 클라이언트가 지금 보여 주고 있는 화면 연출 상태 (흔들림, 시야각, 번쩍임).
 * 클라이언트 전용 클래스를 쓰지 않으므로 패킷 처리에서 안전하게 부를 수 있다.
 * scale: 1 = 켜기, 0.4 = 약하게, 0 = 끄기 (/직업연출 으로 바꾼다).
 */
public final class ScreenFxState {
    private ScreenFxState() {}

    public static float scale = 1f;

    private static float shake;
    private static int shakeTicks, shakeTotal;
    private static float fov;
    private static int fovTicks, fovTotal;
    private static int flashRgb;
    private static float flashAlpha;
    private static int flashTicks, flashTotal;

    public static void add(int kind, float strength, int ticks, int rgb) {
        if (scale <= 0f || ticks <= 0) return;
        float s = strength * scale;
        switch (kind) {
            case 0:
                if (s >= shakeNow()) {
                    shake = s;
                    shakeTicks = ticks;
                    shakeTotal = ticks;
                }
                break;
            case 1:
                fov = strength * scale;
                fovTicks = ticks;
                fovTotal = ticks;
                break;
            case 2:
                if (s >= flashAlphaNow()) {
                    flashRgb = rgb;
                    flashAlpha = Math.min(1f, s);
                    flashTicks = ticks;
                    flashTotal = ticks;
                }
                break;
            default:
                break;
        }
    }

    public static float shakeNow() {
        return shakeTicks > 0 ? shake * shakeTicks / (float) shakeTotal : 0f;
    }

    /** 시야각에 더할 값(도). 양수면 넓어지고 음수면 좁아진다. */
    public static float fovNow() {
        if (fovTicks <= 0) return 0f;
        float f = fovTicks / (float) fovTotal;
        return fov * f * f;
    }

    public static float flashAlphaNow() {
        return flashTicks > 0 ? flashAlpha * flashTicks / (float) flashTotal : 0f;
    }

    public static int flashRgb() {
        return flashRgb;
    }

    public static void tick() {
        if (shakeTicks > 0) shakeTicks--;
        if (fovTicks > 0) fovTicks--;
        if (flashTicks > 0) flashTicks--;
    }

    public static void reset() {
        shakeTicks = 0;
        fovTicks = 0;
        flashTicks = 0;
    }
}
