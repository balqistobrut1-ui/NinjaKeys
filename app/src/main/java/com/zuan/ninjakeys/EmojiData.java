package com.zuan.ninjakeys;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Memuat daftar emoji dari assets/emoji.txt. Format tiap baris: ikon|nama|emoji emoji emoji ... */
public final class EmojiData {
    private EmojiData() {}

    public static final class Category {
        public final String icon;
        public final String name;
        public final List<String> items;

        Category(String icon, String name, List<String> items) {
            this.icon = icon;
            this.name = name;
            this.items = items;
        }
    }

    public static List<Category> load(Context ctx) {
        ArrayList<Category> out = new ArrayList<>();
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(ctx.getAssets().open("emoji.txt"), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("\\|", 3);
                if (parts.length < 3) continue;
                List<String> items = new ArrayList<>(Arrays.asList(parts[2].trim().split("\\s+")));
                out.add(new Category(parts[0].trim(), parts[1].trim(), items));
            }
        } catch (Exception ignored) {
            // tanpa emoji.txt panel emoji kosong, keyboard tetap jalan
        } finally {
            if (br != null) {
                try {
                    br.close();
                } catch (Exception ignored) {
                    // abaikan
                }
            }
        }
        return out;
    }
}
