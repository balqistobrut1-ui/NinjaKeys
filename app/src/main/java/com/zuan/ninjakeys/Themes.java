package com.zuan.ninjakeys;

/** Tema warna keyboard. Nama tema mengikuti elemen (api, petir, es, bumi, energi). */
public final class Themes {
    private Themes() {}

    public static final class Theme {
        public final String name;
        public final int bg, key, keyFn, keyPressed, text, textFn, accent, accentText, hint, popup;

        Theme(String name, int bg, int key, int keyFn, int keyPressed, int text, int textFn,
              int accent, int accentText, int hint, int popup) {
            this.name = name;
            this.bg = bg;
            this.key = key;
            this.keyFn = keyFn;
            this.keyPressed = keyPressed;
            this.text = text;
            this.textFn = textFn;
            this.accent = accent;
            this.accentText = accentText;
            this.hint = hint;
            this.popup = popup;
        }
    }

    public static final Theme[] ALL = {
        new Theme("Gelap", 0xFF202124, 0xFF3C4043, 0xFF2D2F31, 0xFF5F6368,
                0xFFE8EAED, 0xFFE8EAED, 0xFF8AB4F8, 0xFF202124, 0xFF9AA0A6, 0xFF4A4E52),
        new Theme("Terang", 0xFFECEFF1, 0xFFFFFFFF, 0xFFCFD8DC, 0xFFB0BEC5,
                0xFF202124, 0xFF202124, 0xFF1A73E8, 0xFFFFFFFF, 0xFF78909C, 0xFFFFFFFF),
        new Theme("Api", 0xFF1A0A08, 0xFF3A1511, 0xFF2A0F0C, 0xFF6B2A20,
                0xFFFFE0D6, 0xFFFFE0D6, 0xFFFF4A1C, 0xFFFFFFFF, 0xFFC98B7C, 0xFF5A2018),
        new Theme("Petir", 0xFF08121F, 0xFF12304F, 0xFF0C2038, 0xFF1F4F7E,
                0xFFD6ECFF, 0xFFD6ECFF, 0xFF2FA8FF, 0xFF04121F, 0xFF7FA6C9, 0xFF1B4268),
        new Theme("Es", 0xFFE6F4FA, 0xFFFFFFFF, 0xFFC5E3F0, 0xFFA8D4E6,
                0xFF0D3B52, 0xFF0D3B52, 0xFF4FC3F7, 0xFF032A3D, 0xFF5F8CA3, 0xFFFFFFFF),
        new Theme("Bumi", 0xFF121212, 0xFF2B2B2B, 0xFF1E1E1E, 0xFF4A4A4A,
                0xFFEDEDED, 0xFFEDEDED, 0xFFC9A227, 0xFF141414, 0xFF9C9C9C, 0xFF3C3C3C),
        new Theme("Energi", 0xFF07140A, 0xFF12351B, 0xFF0C2412, 0xFF1E5A2D,
                0xFFD9FFE0, 0xFFD9FFE0, 0xFF2EDB5B, 0xFF04170A, 0xFF7DB88A, 0xFF1A4A26),
    };

    public static Theme get(int i) {
        if (i < 0 || i >= ALL.length) return ALL[0];
        return ALL[i];
    }

    public static String[] names() {
        String[] n = new String[ALL.length];
        for (int i = 0; i < ALL.length; i++) n[i] = ALL[i].name;
        return n;
    }

    /** Gelapkan warna sedikit (untuk efek ditekan). */
    public static int darker(int color) {
        int a = (color >>> 24) & 0xFF;
        int r = (int) (((color >> 16) & 0xFF) * 0.8f);
        int g = (int) (((color >> 8) & 0xFF) * 0.8f);
        int b = (int) ((color & 0xFF) * 0.8f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
