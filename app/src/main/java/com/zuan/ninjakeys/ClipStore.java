package com.zuan.ninjakeys;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;

/** Riwayat clipboard sederhana (maks 25 item), disimpan di SharedPreferences. */
public final class ClipStore {
    private static final int MAX_ITEMS = 25;
    private static final int MAX_LEN = 2000;

    private final SharedPreferences sp;
    private final ArrayList<String> items = new ArrayList<>();

    public ClipStore(Context c) {
        sp = Prefs.get(c);
        load();
    }

    private void load() {
        items.clear();
        try {
            JSONArray a = new JSONArray(sp.getString(Prefs.CLIPS, "[]"));
            for (int i = 0; i < a.length(); i++) items.add(a.getString(i));
        } catch (JSONException e) {
            items.clear();
        }
    }

    private void save() {
        JSONArray a = new JSONArray();
        for (String s : items) a.put(s);
        sp.edit().putString(Prefs.CLIPS, a.toString()).apply();
    }

    public synchronized void add(String s) {
        if (s == null || s.trim().isEmpty() || s.length() > MAX_LEN) return;
        load();
        items.remove(s);
        items.add(0, s);
        while (items.size() > MAX_ITEMS) items.remove(items.size() - 1);
        save();
    }

    public synchronized ArrayList<String> list() {
        load(); // baca ulang supaya "hapus riwayat" dari layar pengaturan ikut terlihat
        return new ArrayList<>(items);
    }

    public synchronized void removeAt(int index) {
        load();
        if (index >= 0 && index < items.size()) {
            items.remove(index);
            save();
        }
    }

    public synchronized void clear() {
        items.clear();
        save();
    }
}
