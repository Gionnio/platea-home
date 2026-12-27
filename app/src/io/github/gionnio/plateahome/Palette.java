package io.github.gionnio.plateahome;

/**
 * The launcher's colours, all taken from one: ground, containers, text and the accent that marks what is selected.
 * Every colour has a dark and a light version. A palette can be copied over another (set) or be a step between two
 * (mix), for when the colour follows the app in focus.
 */
final class Palette {
    /** ground: the screen. surface: a panel or the dock. tile: what stands on a surface. line: hairlines and empty tracks. */
    int ground, surface, tile, line, text, sec, ter;
    /** The accent and what is written on it; the accent's quiet container and its text; the label chip. */
    int focus, onFocus, accent, onAccent, chip, onChip;

    static final String[] COLORS = {"Salvia", "Oceano", "Corallo", "Ametista", "Grafite"};
    /** The hue each colour stands for, in degrees; Grafite is for apps with no colour of their own. */
    private static final float[] HUES = {150, 215, 14, 268};

    private Palette(int... c) {
        ground = c[0]; surface = c[1]; tile = c[2]; line = c[3]; text = c[4]; sec = c[5]; ter = c[6];
        focus = c[7]; onFocus = c[8]; accent = c[9]; onAccent = c[10]; chip = c[11]; onChip = c[12];
    }

    private int[] all() {
        return new int[]{ground, surface, tile, line, text, sec, ter, focus, onFocus, accent, onAccent, chip, onChip};
    }

    /** "Salvia", "Oceano chiaro"… and the names from before 0.9: Grafite, Notte blu, Giorno, Nero. */
    static Palette of(String name) {
        switch (name == null ? "" : name) {
            case "Salvia":
                return new Palette(0xFF0F1412, 0xFF1A211E, 0xFF28322E, 0xFF3B4843, 0xFFDFE6E2, 0xFFB5C3BD, 0xFF9BAAA3,
                        0xFF9AD5C3, 0xFF0B382D, 0xFF1F4D40, 0xFFBDEEDD, 0xFF2D465A, 0xFFCFE5FB);
            case "Salvia chiaro":
                return new Palette(0xFFF4FBF7, 0xFFE4EEE9, 0xFFD3E0DA, 0xFFB9C8C1, 0xFF161D1A, 0xFF3F4945, 0xFF52605A,
                        0xFF1F6654, 0xFFFFFFFF, 0xFFADEEDB, 0xFF00382B, 0xFFCCE5FF, 0xFF0D2F47);
            case "Notte blu":
            case "Oceano":
                return new Palette(0xFF101319, 0xFF1B2028, 0xFF29303C, 0xFF3D4656, 0xFFE1E5EE, 0xFFB8C0CF, 0xFF9CA6B7,
                        0xFFAAC7FF, 0xFF0A305F, 0xFF284777, 0xFFD6E3FF, 0xFF44395F, 0xFFEADDFF);
            case "Oceano chiaro":
                return new Palette(0xFFF8F9FF, 0xFFE8ECF6, 0xFFD8DFED, 0xFFBDC6D7, 0xFF191C20, 0xFF43474E, 0xFF565C67,
                        0xFF355C95, 0xFFFFFFFF, 0xFFD5E3FF, 0xFF0B2F5E, 0xFFEADDFF, 0xFF36264F);
            case "Corallo":
                return new Palette(0xFF1A110E, 0xFF261C18, 0xFF372925, 0xFF4E3D37, 0xFFF0E0DA, 0xFFD3BFB8, 0xFFB7A19A,
                        0xFFFFB59E, 0xFF5B1B08, 0xFF73341F, 0xFFFFDBCF, 0xFF4F462A, 0xFFF5E2A7);
            case "Corallo chiaro":
                return new Palette(0xFFFFF8F6, 0xFFFAE8E1, 0xFFF1D8CE, 0xFFD9BCB1, 0xFF231917, 0xFF53433E, 0xFF69564F,
                        0xFF8F4C33, 0xFFFFFFFF, 0xFFFFDBCF, 0xFF5B1B08, 0xFFF5E2A7, 0xFF3B2F05);
            case "Ametista":
                return new Palette(0xFF141218, 0xFF201D25, 0xFF2F2A37, 0xFF453F50, 0xFFE6E0E9, 0xFFC4BCCB, 0xFFA79FB0,
                        0xFFD2BCFF, 0xFF38215F, 0xFF4F3A77, 0xFFEADDFF, 0xFF5A3A48, 0xFFFFD9E3);
            case "Ametista chiaro":
                return new Palette(0xFFFDF7FF, 0xFFF0E8F7, 0xFFE2D8ED, 0xFFC8BCD5, 0xFF1D1B20, 0xFF49454E, 0xFF5E5966,
                        0xFF66509C, 0xFFFFFFFF, 0xFFEADDFF, 0xFF38215F, 0xFFFFD9E3, 0xFF4A2532);
            case "Giorno":
            case "Grafite chiaro":
                return new Palette(0xFFF3F4F6, 0xFFE5E7EB, 0xFFD6D9DF, 0xFFBCC0C8, 0xFF15171B, 0xFF454A54, 0xFF5A606B,
                        0xFF2C2F34, 0xFFFFFFFF, 0xFFCDD1D9, 0xFF1F2226, 0xFFD3E2F2, 0xFF1B2F42);
            case "Nero":
                return new Palette(0xFF000000, 0xFF101114, 0xFF1A1C20, 0xFF3A3D44, 0xFFE6E7EA, 0xFFA2A6AF, 0xFF8A8F99,
                        0xFFE3E4E8, 0xFF2C2F34, 0xFF2C2F34, 0xFFE3E4E8, 0xFF2C2F34, 0xFFE3E4E8);
            default:   // Grafite
                return new Palette(0xFF0F1013, 0xFF1A1C20, 0xFF282B31, 0xFF3D4149, 0xFFF3F4F6, 0xFFB8BCC4, 0xFF979CA6,
                        0xFFE3E4E8, 0xFF2C2F34, 0xFF44474F, 0xFFF3F4F6, 0xFF32404F, 0xFFD3E2F2);
        }
    }

    /** The same colour on black, for the screen saver. */
    static Palette onBlack(String color) {
        Palette p = of(color);
        p.ground = 0xFF000000;
        return p;
    }

    /** Takes another palette's colours; whoever draws with this one has to redraw. */
    void set(Palette o) { mix(o, o, 1); }

    /** Becomes the step t (0 to 1) between two palettes. */
    void mix(Palette a, Palette b, float t) {
        int[] x = a.all(), y = b.all(), m = new int[x.length];
        for (int i = 0; i < m.length; i++) m[i] = blend(x[i], y[i], t);
        ground = m[0]; surface = m[1]; tile = m[2]; line = m[3]; text = m[4]; sec = m[5]; ter = m[6];
        focus = m[7]; onFocus = m[8]; accent = m[9]; onAccent = m[10]; chip = m[11]; onChip = m[12];
    }

    static int blend(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s <= 24; s += 8) {
            int x = a >>> s & 255, y = b >>> s & 255;
            out |= (Math.round(x + (y - x) * t) & 255) << s;
        }
        return out;
    }

    /** The colour closest to a hue in degrees, going round the circle. */
    static String nearest(float hue) {
        int best = 0;
        float near = 361;
        for (int i = 0; i < HUES.length; i++) {
            float d = Math.abs(hue - HUES[i]) % 360;
            if (d > 180) d = 360 - d;
            if (d < near) { near = d; best = i; }
        }
        return COLORS[best];
    }
}
