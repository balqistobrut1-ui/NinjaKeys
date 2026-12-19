package com.zuan.ninjakeys;

/**
 * Ninjargon = tulisan substitusi 1:1 (A-Z) di dunia Ninjago. Glyph aslinya bukan bagian dari
 * Unicode dan tidak ada font resminya, jadi di sini ada dua jalur:
 *
 * 1) Output "Rune": tiap huruf diganti karakter Runic Unicode (U+16A0..U+16EA) supaya tampil
 *    di semua aplikasi tanpa font tambahan. Ini pengganti bergaya rune, bukan glyph asli.
 * 2) Output "Latin": huruf Latin biasa. Cocok kalau kamu punya font Ninjargon (taruh sebagai
 *    app/src/main/assets/fonts/ninjargon.ttf) dan aplikasi tujuan memakai font itu.
 */
public final class Ninjargon {
    private Ninjargon() {}

    // Urutan A..Z, semuanya berbeda.
    private static final char[] RUNES = {
        '\u16A8', // A
        '\u16D2', // B
        '\u16CD', // C
        '\u16DE', // D
        '\u16D6', // E
        '\u16A0', // F
        '\u16B7', // G
        '\u16BA', // H
        '\u16C1', // I
        '\u16C3', // J
        '\u16B4', // K
        '\u16DA', // L
        '\u16D7', // M
        '\u16BE', // N
        '\u16DF', // O
        '\u16C8', // P
        '\u16E9', // Q
        '\u16B1', // R
        '\u16CA', // S
        '\u16CF', // T
        '\u16A2', // U
        '\u16A1', // V
        '\u16B9', // W
        '\u16EA', // X
        '\u16A4', // Y
        '\u16CE'  // Z
    };

    public static char toRune(char c) {
        if (c >= 'a' && c <= 'z') return RUNES[c - 'a'];
        if (c >= 'A' && c <= 'Z') return RUNES[c - 'A'];
        return c;
    }

    /** Rune -> huruf Latin kecil; karakter lain dibiarkan. */
    public static char toLatin(char c) {
        for (int i = 0; i < RUNES.length; i++) {
            if (RUNES[i] == c) return (char) ('a' + i);
        }
        return c;
    }

    public static String toRunes(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) sb.append(toRune(s.charAt(i)));
        return sb.toString();
    }

    public static String toLatin(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) sb.append(toLatin(s.charAt(i)));
        return sb.toString();
    }
}
