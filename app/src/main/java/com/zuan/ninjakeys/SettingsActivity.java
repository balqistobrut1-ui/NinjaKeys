package com.zuan.ninjakeys;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Layar pengaturan + panduan aktivasi keyboard. */
public class SettingsActivity extends Activity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private SharedPreferences sp;
    private float density;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = Prefs.get(this);
        density = getResources().getDisplayMetrics().density;

        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(px(16), px(12), px(16), px(40));
        sv.addView(root, new ViewGroup.LayoutParams(MATCH, WRAP));
        setContentView(sv);

        heading("Mulai");
        body("Dua langkah: aktifkan dulu, lalu pilih sebagai keyboard yang dipakai. Setelah itu coba ketik di kolom bawah.");
        button("1. Aktifkan NinjaKeys", v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        button("2. Pilih NinjaKeys sebagai keyboard", v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        });
        EditText test = new EditText(this);
        test.setHint("Coba ketik di sini");
        test.setMinLines(2);
        root.addView(test, new LinearLayout.LayoutParams(MATCH, WRAP));

        heading("Tampilan");
        addChoice("Tema", Prefs.THEME, Themes.names(), 0);
        addSeek("Tinggi keyboard", Prefs.HEIGHT, 70, 140, 100);
        addChoice("Mode satu tangan", Prefs.ONE_HAND, new String[] {"Mati", "Kiri", "Kanan"}, 0);
        addSwitch("Baris angka di atas", Prefs.NUMBER_ROW, false);
        addSwitch("Popup huruf saat ditekan", Prefs.POPUP, true);

        heading("Ninjargon");
        body("Tombol bintang ninja di sebelah kiri spasi mengaktifkan mode Ninjargon (tekan lama = ganti keyboard). "
                + "Glyph asli Ninjargon bukan bagian Unicode, jadi ada dua pilihan keluaran. "
                + "Rune: huruf diganti karakter Runic Unicode supaya tampil di semua aplikasi. "
                + "Latin: tetap huruf biasa; cocok kalau kamu punya font Ninjargon (taruh sebagai "
                + "app/src/main/assets/fonts/ninjargon.ttf sebelum build, nanti ikut tampil di tombol).");
        addChoice("Keluaran Ninjargon", Prefs.NINJA_OUT,
                new String[] {"Rune Unicode (tampil di semua app)", "Huruf Latin (untuk font Ninjargon)"}, 0);

        heading("Mengetik");
        addSwitch("Saran kata (Indonesia + English)", Prefs.SUGGEST, true);
        addSwitch("Pelajari kata baru", Prefs.LEARN, true);
        addSwitch("Huruf besar otomatis", Prefs.AUTOCAP, true);
        addSwitch("Spasi dua kali jadi titik", Prefs.DOUBLE_SPACE, true);
        addSwitch("Getar saat menekan tombol", Prefs.HAPTIC, true);
        addSwitch("Suara tombol", Prefs.SOUND, false);
        addSwitch("Riwayat clipboard", Prefs.CLIP_HISTORY, true);

        heading("Data");
        button("Hapus kata yang dipelajari", v -> {
            sp.edit().remove(Prefs.USER_DICT).putLong(Prefs.DICT_RESET, System.currentTimeMillis()).apply();
            Toast.makeText(this, "Kata yang dipelajari dihapus", Toast.LENGTH_SHORT).show();
        });
        button("Hapus riwayat clipboard", v -> {
            new ClipStore(this).clear();
            Toast.makeText(this, "Riwayat clipboard dihapus", Toast.LENGTH_SHORT).show();
        });

        body("Pengaturan tema, tinggi, dan satu tangan berlaku saat keyboard dibuka lagi.");
    }

    private int px(float dp) {
        return (int) (dp * density + 0.5f);
    }

    private void heading(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setPadding(0, px(22), 0, px(6));
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        root.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void body(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setPadding(0, px(4), 0, px(8));
        root.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void button(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setTransformationMethod(null); // matikan huruf kapital otomatis (setAllCaps butuh API 28)
        b.setOnClickListener(l);
        root.addView(b, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void addSwitch(String label, final String key, boolean def) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        s.setPadding(0, px(8), 0, px(8));
        s.setChecked(sp.getBoolean(key, def));
        s.setOnCheckedChangeListener((view, on) -> sp.edit().putBoolean(key, on).apply());
        root.addView(s, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void addChoice(String label, final String key, String[] options, int def) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setPadding(0, px(10), 0, 0);
        root.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));

        Spinner spin = new Spinner(this);
        spin.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, options));
        spin.setSelection(Math.min(Math.max(sp.getInt(key, def), 0), options.length - 1));
        spin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                sp.edit().putInt(key, position).apply();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // tidak ada perubahan
            }
        });
        root.addView(spin, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void addSeek(String label, final String key, final int min, int max, int def) {
        final TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setPadding(0, px(10), 0, 0);
        int cur = Math.min(Math.max(sp.getInt(key, def), min), max);
        final String name = label;
        t.setText(name + ": " + cur + "%");
        root.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(cur - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int value = progress + min;
                t.setText(name + ": " + value + "%");
                sp.edit().putInt(key, value).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                // tidak dipakai
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                // tidak dipakai
            }
        });
        root.addView(sb, new LinearLayout.LayoutParams(MATCH, WRAP));
    }
}
