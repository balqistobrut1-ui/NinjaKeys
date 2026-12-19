package com.zuan.ninjakeys;

import java.util.ArrayList;

/** Definisi tombol dan halaman keyboard. */
public final class Layouts {
    private Layouts() {}

    public static final int T_CHAR = 0;
    public static final int T_SHIFT = 1;
    public static final int T_DEL = 2;
    public static final int T_ENTER = 3;
    public static final int T_SPACE = 4;
    public static final int T_TO_SYM1 = 5;
    public static final int T_TO_ABC = 6;
    public static final int T_EMOJI = 7;
    public static final int T_NINJA = 8;
    public static final int T_TO_SYM2 = 9;
    public static final int T_PAD = 10;
    public static final int T_SETTINGS = 11;
    public static final int T_PICKER = 12;
    public static final int T_EXPAND = 13;

    public static final class Key {
        public final int type;
        public final String label;     // untuk T_CHAR: keluaran huruf kecil
        public final String alt;       // keluaran tekan-lama (boleh null)
        public final float weight;
        public final int longSpecial;  // aksi spesial tekan-lama (0 = tidak ada)

        Key(int type, String label, String alt, float weight, int longSpecial) {
            this.type = type;
            this.label = label;
            this.alt = alt;
            this.weight = weight;
            this.longSpecial = longSpecial;
        }
    }

    public static final class Page {
        public final Key[][] rows;
        public final boolean letters;

        Page(Key[][] rows, boolean letters) {
            this.rows = rows;
            this.letters = letters;
        }
    }

    public static final Key EXPAND_KEY = new Key(T_EXPAND, null, null, 1f, 0);

    private static Key c(String label, String alt) {
        return new Key(T_CHAR, label, alt, 1f, 0);
    }

    private static Key f(int type, float weight) {
        return new Key(type, null, null, weight, 0);
    }

    private static Key[] chars(String s, String alts) {
        Key[] out = new Key[s.length()];
        for (int i = 0; i < s.length(); i++) {
            String a = alts == null ? null : String.valueOf(alts.charAt(i));
            out[i] = c(String.valueOf(s.charAt(i)), a);
        }
        return out;
    }

    private static Key[] cat(Key[]... parts) {
        int n = 0;
        for (Key[] p : parts) n += p.length;
        Key[] out = new Key[n];
        int i = 0;
        for (Key[] p : parts) {
            for (Key k : p) out[i++] = k;
        }
        return out;
    }

    private static Key[] one(Key k) {
        return new Key[] { k };
    }

    private static Key[] bottom(int leftType) {
        return new Key[] {
            f(leftType, 1.3f),
            new Key(T_NINJA, null, null, 1f, T_PICKER),
            new Key(T_CHAR, ",", "?", 0.9f, 0),
            f(T_SPACE, 3.4f),
            new Key(T_CHAR, ".", "!", 0.9f, 0),
            f(T_EMOJI, 1f),
            f(T_ENTER, 1.4f)
        };
    }

    public static Page letters(boolean numberRow) {
        ArrayList<Key[]> rows = new ArrayList<>();
        if (numberRow) rows.add(chars("1234567890", null));
        rows.add(chars("qwertyuiop", numberRow ? null : "1234567890"));
        rows.add(cat(one(f(T_PAD, 0.5f)), chars("asdfghjkl", null), one(f(T_PAD, 0.5f))));
        rows.add(cat(one(f(T_SHIFT, 1.5f)), chars("zxcvbnm", null), one(f(T_DEL, 1.5f))));
        rows.add(bottom(T_TO_SYM1));
        return new Page(rows.toArray(new Key[0][]), true);
    }

    public static Page symbols1() {
        ArrayList<Key[]> rows = new ArrayList<>();
        rows.add(chars("1234567890", null));
        rows.add(chars("@#$_&-+()/", null));
        rows.add(cat(one(f(T_TO_SYM2, 1.5f)), chars("*\"':;!?", null), one(f(T_DEL, 1.5f))));
        rows.add(bottom(T_TO_ABC));
        return new Page(rows.toArray(new Key[0][]), false);
    }

    public static Page symbols2() {
        ArrayList<Key[]> rows = new ArrayList<>();
        rows.add(chars("~`|\u2022\u221A\u03C0\u00F7\u00D7{}", null));
        rows.add(chars("\u00A3\u00A2\u20AC\u00A5^\u00B0=[]\\", null));
        rows.add(cat(one(f(T_TO_SYM1, 1.5f)), chars("%\u00A9\u00AE\u2122<>\u00A1", null), one(f(T_DEL, 1.5f))));
        rows.add(bottom(T_TO_ABC));
        return new Page(rows.toArray(new Key[0][]), false);
    }
}
