package com.zuan.ninjakeys;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;

/** Clipboard lokal dengan item pin, kompatibel dengan riwayat versi lama. */
public final class ClipStore {
    private static final int MAX_ITEMS = 25;
    private static final int MAX_LEN = 2000;
    private final SharedPreferences sp;
    private final ArrayList<String> items = new ArrayList<>();
    private final ArrayList<String> pins = new ArrayList<>();

    public ClipStore(Context c) { sp = Prefs.get(c); load(); }

    private void load() {
        items.clear(); pins.clear();
        try { JSONArray a = new JSONArray(sp.getString(Prefs.CLIPS, "[]"));
            for (int i=0;i<a.length();i++) items.add(a.getString(i));
        } catch (JSONException ignored) { items.clear(); }
        try { JSONArray a = new JSONArray(sp.getString(Prefs.CLIP_PINS, "[]"));
            for (int i=0;i<a.length();i++) pins.add(a.getString(i));
        } catch (JSONException ignored) { pins.clear(); }
    }

    private void save() {
        JSONArray a = new JSONArray(); for (String s:items) a.put(s);
        JSONArray p = new JSONArray(); for (String s:pins) p.put(s);
        sp.edit().putString(Prefs.CLIPS,a.toString()).putString(Prefs.CLIP_PINS,p.toString()).apply();
    }

    public synchronized void add(String s) {
        if (s==null || s.trim().isEmpty() || s.length()>MAX_LEN) return;
        load(); items.remove(s); items.add(0,s);
        while(items.size()>MAX_ITEMS) { int remove=-1; for(int i=items.size()-1;i>=0;i--) if(!pins.contains(items.get(i))) { remove=i; break; } if(remove<0) break; items.remove(remove); }
        save();
    }

    public synchronized ArrayList<String> list() {
        load(); ArrayList<String> out=new ArrayList<>();
        for(String s:pins) if(items.contains(s)) out.add(s);
        for(String s:items) if(!pins.contains(s)) out.add(s);
        return out;
    }

    public synchronized boolean isPinned(String s) { load(); return pins.contains(s); }
    public synchronized void togglePin(String s) {
        if(s==null) return; load();
        if(pins.contains(s)) pins.remove(s); else { pins.add(0,s); if(!items.contains(s)) items.add(0,s); }
        save();
    }
    public synchronized void removeAt(int index) {
        load(); if(index>=0 && index<items.size()) { String s=items.remove(index); pins.remove(s); save(); }
    }
    public synchronized void remove(String s) { load(); items.remove(s); pins.remove(s); save(); }
    public synchronized void clearUnpinned() { load(); ArrayList<String> kept=new ArrayList<>(); for(String s:items) if(pins.contains(s)) kept.add(s); items.clear(); items.addAll(kept); save(); }
    public synchronized void clear() { items.clear(); pins.clear(); save(); }
}
