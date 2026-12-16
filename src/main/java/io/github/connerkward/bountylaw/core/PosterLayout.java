package io.github.connerkward.bountylaw.core;

/** Poster drawing maths without Minecraft: a 12 x 16 design sheet, text fitted to a width. */
public final class PosterLayout {
    private PosterLayout() {}

    public static final float W = 12f, H = 16f;

    /** Scale (design units per font pixel) that fits a text of {@code textWidth} font pixels into {@code maxWidth}, capped at {@code maxScale}. */
    public static float fitScale(float textWidth, float maxWidth, float maxScale) {
        if (textWidth <= 0) return maxScale;
        return Math.min(maxScale, maxWidth / textWidth);
    }

    /** Shortens a name that cannot fit even at {@code minScale}, ending in a dot. */
    public static String clip(String s, int maxChars) {
        if (s == null) return "";
        return s.length() <= maxChars ? s : s.substring(0, Math.max(1, maxChars - 1)) + ".";
    }

    /** Top-left of mini poster {@code i} (0..3) on a 16 px board face, in pixels from the face centre (x right, y up) of the poster centre. */
    public static float[] boardCell(int i) {
        float cx = (i % 2 == 0) ? -4f : 4f;
        float cy = (i / 2 == 0) ? 4f : -4f;
        return new float[]{cx, cy};
    }
}
