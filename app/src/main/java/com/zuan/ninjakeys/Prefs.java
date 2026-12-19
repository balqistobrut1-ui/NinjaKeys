package com.zuan.ninjakeys;

import android.content.Context;
import android.content.SharedPreferences;

/** Nama-nama kunci pengaturan + akses SharedPreferences. */
public final class Prefs {
    private Prefs() {}

    public static final String NAME = "ninjakeys_prefs";

    public static final String THEME = "theme";             // int index Themes.ALL
    public static final String HAPTIC = "haptic";           // boolean
    public static final String SOUND = "sound";             // boolean
    public static final String SUGGEST = "suggest";         // boolean
    public static final String AUTOCAP = "autocap";         // boolean
    public static final String DOUBLE_SPACE = "double_space"; // boolean
    public static final String NUMBER_ROW = "number_row";   // boolean
    public static final String POPUP = "popup";             // boolean
    public static final String LEARN = "learn";             // boolean
    public static final String CLIP_HISTORY = "clip_history"; // boolean
    public static final String HEIGHT = "height";           // int persen 70..140
    public static final String ONE_HAND = "one_hand";       // 0 mati, 1 kiri, 2 kanan
    public static final String NINJA_OUT = "ninja_out";     // 0 = rune Unicode, 1 = huruf Latin
    public static final String NINJA_ON = "ninja_on";       // boolean, mode terakhir
    public static final String USER_DICT = "userdict";      // string "kata\tjumlah\n"
    public static final String CLIPS = "clips";             // JSON array
    public static final String RECENT_EMOJI = "recent_emoji";
    public static final String DICT_RESET = "dict_reset";   // long, penanda "hapus kata dipelajari"

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }
}
