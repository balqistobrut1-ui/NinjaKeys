package com.zuan.ninjakeys;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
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

/** Pengaturan NinjaKeys dengan susunan ringkas bergaya Gboard. */
public class SettingsActivity extends Activity {
    private static final int MATCH=ViewGroup.LayoutParams.MATCH_PARENT, WRAP=ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int BG=0xFFF1F3F4, CARD=Color.WHITE, INK=0xFF202124, MUTED=0xFF5F6368, BLUE=0xFF1A73E8;
    private SharedPreferences sp; private float density; private LinearLayout root;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); sp=Prefs.get(this); density=getResources().getDisplayMetrics().density;
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(px(18),px(18),px(18),px(32));
        scroll.addView(root,new ViewGroup.LayoutParams(MATCH,WRAP)); setContentView(scroll);

        TextView brand=label("NinjaKeys",28,true,INK); brand.setPadding(px(2),px(8),0,px(2)); root.addView(brand);
        TextView sub=label("Keyboard Ninjargon · Offline",14,false,MUTED); sub.setPadding(px(2),0,0,px(18)); root.addView(sub);

        section("Mulai menggunakan"); card();
        button("Aktifkan NinjaKeys",v->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        button("Pilih sebagai keyboard",v->{InputMethodManager imm=(InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE); if(imm!=null)imm.showInputMethodPicker();});
        EditText test=new EditText(this); test.setSingleLine(false); test.setMinLines(2); test.setHint("Coba ketik di sini"); test.setTextColor(INK); root.addView(test,new LinearLayout.LayoutParams(MATCH,WRAP)); endCard();

        section("Bahasa dan tampilan"); card();
        addChoice("Tema keyboard",Prefs.THEME,Themes.names(),0);
        addSeek("Tinggi keyboard",Prefs.HEIGHT,70,140,100,"%");
        addChoice("Mode satu tangan",Prefs.ONE_HAND,new String[]{"Nonaktif","Kiri","Kanan"},0);
        addSwitch("Baris angka",Prefs.NUMBER_ROW,false);
        addSwitch("Popup tombol",Prefs.POPUP,true); endCard();

        section("Ninjargon"); card();
        body("Huruf pada tombol selalu ditampilkan memakai font Ninjargon jika file OTF tersedia. Pilih bentuk teks yang dikirim ke aplikasi lain: rune Unicode fallback atau huruf Latin.");
        addChoice("Teks yang diketik",Prefs.NINJA_OUT,new String[]{"Rune Unicode (fallback)","Huruf Latin"},0);
        endCard();

        section("Preferensi mengetik"); card();
        addSwitch("Saran kata Indonesia + English",Prefs.SUGGEST,true);
        addSwitch("Pelajari kata baru",Prefs.LEARN,true);
        addSwitch("Kapital otomatis",Prefs.AUTOCAP,true);
        addSwitch("Spasi dua kali menjadi titik",Prefs.DOUBLE_SPACE,true);
        addSwitch("Getaran tombol",Prefs.HAPTIC,true);
        addSwitch("Suara tombol",Prefs.SOUND,false); endCard();

        section("Clipboard"); card();
        body("Riwayat salinan tersimpan secara lokal di perangkat. Tekan lama item pada panel Clipboard untuk pin atau lepas pin.");
        addSwitch("Aktifkan riwayat clipboard",Prefs.CLIP_HISTORY,true);
        button("Hapus item yang tidak dipin",v->{new ClipStore(this).clearUnpinned(); Toast.makeText(this,"Item non-pin dihapus",Toast.LENGTH_SHORT).show();});
        button("Hapus seluruh clipboard",v->{new ClipStore(this).clear(); Toast.makeText(this,"Clipboard dibersihkan",Toast.LENGTH_SHORT).show();}); endCard();

        section("Data dan privasi"); card();
        button("Hapus kata yang dipelajari",v->{sp.edit().remove(Prefs.USER_DICT).putLong(Prefs.DICT_RESET,System.currentTimeMillis()).apply(); Toast.makeText(this,"Kamus pribadi dihapus",Toast.LENGTH_SHORT).show();});
        body("NinjaKeys bekerja offline. Teks clipboard disimpan lokal; hindari memakai keyboard pihak ketiga untuk memasukkan PIN atau kata sandi yang sangat sensitif."); endCard();
        TextView version=label("NinjaKeys · Ninjargon keyboard",12,false,MUTED); version.setGravity(Gravity.CENTER); version.setPadding(0,px(20),0,0); root.addView(version);
    }

    private int px(float v){return (int)(v*density+0.5f);}
    private TextView label(String s,int size,boolean bold,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private void section(String s){TextView t=label(s,15,true,BLUE);t.setPadding(px(3),px(20),0,px(8));root.addView(t,new LinearLayout.LayoutParams(MATCH,WRAP));}
    private void card(){LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(px(14),px(8),px(14),px(8));GradientDrawable bg=new GradientDrawable();bg.setColor(CARD);bg.setCornerRadius(px(18));box.setBackground(bg);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH,WRAP);lp.bottomMargin=px(4);root.addView(box,lp);card=box;}
    private LinearLayout card;
    private void endCard(){card=null;}
    private void body(String s){TextView t=label(s,13,false,MUTED);t.setPadding(0,px(8),0,px(10));(card==null?root:card).addView(t,new LinearLayout.LayoutParams(MATCH,WRAP));}
    private void button(String text,View.OnClickListener action){Button b=new Button(this);b.setText(text);b.setTextColor(BLUE);b.setAllCaps(false);b.setGravity(Gravity.CENTER_VERTICAL);b.setOnClickListener(action);(card==null?root:card).addView(b,new LinearLayout.LayoutParams(MATCH,WRAP));}
    private void addSwitch(String title,String key,boolean def){Switch sw=new Switch(this);sw.setText(title);sw.setTextSize(TypedValue.COMPLEX_UNIT_SP,14);sw.setTextColor(INK);sw.setPadding(0,px(9),0,px(9));sw.setChecked(sp.getBoolean(key,def));sw.setOnCheckedChangeListener((v,on)->sp.edit().putBoolean(key,on).apply());(card==null?root:card).addView(sw,new LinearLayout.LayoutParams(MATCH,WRAP));}
    private void addChoice(String title,String key,String[] options,int def){TextView t=label(title,14,false,INK);t.setPadding(0,px(10),0,0);(card==null?root:card).addView(t,new LinearLayout.LayoutParams(MATCH,WRAP));Spinner spin=new Spinner(this);spin.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,options));spin.setSelection(Math.max(0,Math.min(sp.getInt(key,def),options.length-1)));spin.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){sp.edit().putInt(key,pos).apply();}public void onNothingSelected(android.widget.AdapterView<?> p){}});(card==null?root:card).addView(spin,new LinearLayout.LayoutParams(MATCH,WRAP));}
    private void addSeek(String title,String key,int min,int max,int def,String suffix){TextView t=label("",14,false,INK);int current=Math.max(min,Math.min(max,sp.getInt(key,def)));t.setText(title+": "+current+suffix);(card==null?root:card).addView(t,new LinearLayout.LayoutParams(MATCH,WRAP));SeekBar bar=new SeekBar(this);bar.setMax(max-min);bar.setProgress(current-min);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){int val=p+min;t.setText(title+": "+val+suffix);sp.edit().putInt(key,val).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});(card==null?root:card).addView(bar,new LinearLayout.LayoutParams(MATCH,WRAP));}
}
