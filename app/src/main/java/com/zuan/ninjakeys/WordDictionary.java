package com.zuan.ninjakeys;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Kamus saran kata: daftar kata ID + EN (urut frekuensi) dari assets, ditambah kata yang
 * dipelajari dari ketikan pengguna. Pencarian prefix pakai binary search di array terurut.
 */
public final class WordDictionary {
    private static final int MAX_USER_WORDS = 2000;

    private volatile String[] words = new String[0]; // terurut alfabet
    private volatile int[] ranks = new int[0];       // makin kecil makin sering dipakai
    private volatile boolean ready = false;

    private final HashMap<String, Integer> user = new HashMap<>();
    private final SharedPreferences prefs;
    private boolean dirty = false;
    private long lastSave = 0;

    public WordDictionary(Context ctx) {
        prefs = Prefs.get(ctx);
        loadUser();
    }

    public boolean isReady() {
        return ready;
    }

    public void loadAsync(final Context ctx) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    HashMap<String, Integer> merged = new HashMap<>();
                    readList(ctx, "words_id.txt", merged);
                    readList(ctx, "words_en.txt", merged);
                    String[] w = merged.keySet().toArray(new String[0]);
                    Arrays.sort(w);
                    int[] r = new int[w.length];
                    for (int i = 0; i < w.length; i++) r[i] = merged.get(w[i]);
                    words = w;
                    ranks = r;
                    ready = true;
                } catch (Exception ignored) {
                    // kamus gagal dimuat: keyboard tetap jalan tanpa saran
                }
            }
        }, "ninjakeys-dict");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static void readList(Context ctx, String name, Map<String, Integer> out) throws IOException {
        InputStream in = ctx.getAssets().open(name);
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        try {
            String line;
            int rank = 0;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                Integer old = out.get(line);
                if (old == null || rank < old) out.put(line, rank);
                rank++;
            }
        } finally {
            br.close();
        }
    }

    private int lowerBound(String[] arr, String prefix) {
        int lo = 0, hi = arr.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (arr[mid].compareTo(prefix) < 0) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    public boolean contains(String word) {
        String w = word.toLowerCase(Locale.ROOT);
        if (user.containsKey(w)) return true;
        String[] arr = words;
        int i = lowerBound(arr, w);
        return i < arr.length && arr[i].equals(w);
    }

    /** Hingga n kata (huruf kecil) yang diawali prefix, paling umum dulu. */
    public String[] suggest(String prefix, int n) {
        String p = prefix.toLowerCase(Locale.ROOT);
        if (p.isEmpty()) return new String[0];

        String[] best = new String[n];
        long[] score = new long[n]; // makin kecil makin bagus
        int count = 0;

        // kata buatan pengguna didahulukan
        for (Map.Entry<String, Integer> e : user.entrySet()) {
            String w = e.getKey();
            if (w.length() > p.length() && w.startsWith(p)) {
                count = insert(best, score, count, w, -1000000L - e.getValue());
            }
        }

        if (ready) {
            String[] arr = words;
            int[] rk = ranks;
            int i = lowerBound(arr, p);
            while (i < arr.length && arr[i].startsWith(p)) {
                if (arr[i].length() > p.length()) {
                    count = insert(best, score, count, arr[i], rk[i]);
                }
                i++;
            }
        }

        String[] out = new String[count];
        System.arraycopy(best, 0, out, 0, count);
        return out;
    }

    /** Sisipkan ke daftar n-terbaik (terurut menaik berdasarkan score). */
    private static int insert(String[] best, long[] score, int count, String w, long s) {
        int n = best.length;
        for (int i = 0; i < count; i++) {
            if (best[i].equals(w)) return count;
        }
        int pos = count;
        while (pos > 0 && score[pos - 1] > s) pos--;
        if (pos >= n) return count;
        int last = Math.min(count, n - 1);
        for (int j = last; j > pos; j--) {
            best[j] = best[j - 1];
            score[j] = score[j - 1];
        }
        best[pos] = w;
        score[pos] = s;
        return Math.min(count + 1, n);
    }

    // ---- kata yang dipelajari ----

    private void loadUser() {
        String raw = prefs.getString(Prefs.USER_DICT, "");
        if (raw == null || raw.isEmpty()) return;
        for (String line : raw.split("\n")) {
            int tab = line.indexOf('\t');
            if (tab <= 0) continue;
            try {
                user.put(line.substring(0, tab), Integer.parseInt(line.substring(tab + 1).trim()));
            } catch (NumberFormatException ignored) {
                // baris rusak, lewati
            }
        }
    }

    private void saveUser() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : user.entrySet()) {
            sb.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        }
        prefs.edit().putString(Prefs.USER_DICT, sb.toString()).apply();
        dirty = false;
        lastSave = System.currentTimeMillis();
    }

    /** Pelajari kata yang belum ada di kamus (minimal 3 huruf). */
    public void learn(String word) {
        if (word == null) return;
        String w = word.toLowerCase(Locale.ROOT);
        if (w.length() < 3 || w.length() > 24) return;
        for (int i = 0; i < w.length(); i++) {
            char ch = w.charAt(i);
            if (!Character.isLetter(ch) && ch != '\'') return;
        }
        if (!ready) return; // tunggu kamus siap supaya kata bawaan tidak ikut "dipelajari"
        if (!user.containsKey(w)) {
            String[] arr = words;
            int i = lowerBound(arr, w);
            if (i < arr.length && arr[i].equals(w)) return; // sudah ada di kamus bawaan
        }
        Integer old = user.get(w);
        if (old == null && user.size() >= MAX_USER_WORDS) return;
        user.put(w, old == null ? 1 : old + 1);
        dirty = true;
        if (System.currentTimeMillis() - lastSave > 15000) saveUser();
    }

    public void flush() {
        if (dirty) saveUser();
    }

    public void clearUser() {
        user.clear();
        prefs.edit().remove(Prefs.USER_DICT).apply();
        dirty = false;
    }
}
