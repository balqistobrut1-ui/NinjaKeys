package com.zuan.ninjakeys;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Layanan keyboard (IME): menghubungkan tampilan, kamus, clipboard, emoji, dan mode Ninjargon. */
public class KeyboardService extends InputMethodService implements NinjaKeyboardView.Listener {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static final int PAGE_ABC = 0;
    private static final int PAGE_SYM1 = 1;
    private static final int PAGE_SYM2 = 2;

    private static final int V_KEYS = 0;
    private static final int V_EMOJI = 1;
    private static final int V_CLIP = 2;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshRun = new Runnable() {
        @Override
        public void run() {
            refresh();
        }
    };

    private SharedPreferences prefs;
    private WordDictionary dict;
    private ClipStore clips;
    private ClipboardManager clipboard;
    private ClipboardManager.OnPrimaryClipChangedListener clipListener;
    private Typeface ninjaFont;
    private boolean ninjaFontTried;

    // tampilan
    private String builtSignature = "";
    private Themes.Theme theme = Themes.get(0);
    private NinjaKeyboardView kv;
    private final TextView[] sugg = new TextView[3];
    private final String[] suggestOut = new String[3];
    private View emojiPanel;
    private View clipPanel;
    private GridView emojiGrid;
    private EmojiAdapter emojiAdapter;
    private final ArrayList<TextView> emojiTabViews = new ArrayList<>();
    private List<EmojiData.Category> emojiCats = new ArrayList<>();
    private BaseAdapter clipAdapter;
    private ArrayList<String> clipItems = new ArrayList<>();
    private TextView clipEmptyView;

    // status
    private int page = PAGE_ABC;
    private boolean shift;
    private boolean caps;
    private boolean shiftAuto;
    private boolean ninja;
    private String enterLabel;
    private long lastShiftTap;
    private long lastSpaceTime;
    private long seenDictReset;
    private boolean fieldPassword;
    private boolean fieldNoSuggest;

    // ------------------------------------------------------------------ siklus hidup

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = Prefs.get(this);
        dict = new WordDictionary(this);
        dict.loadAsync(getApplicationContext());
        clips = new ClipStore(this);
        seenDictReset = prefs.getLong(Prefs.DICT_RESET, 0L);
        emojiCats = EmojiData.load(this);
        ninja = prefs.getBoolean(Prefs.NINJA_ON, false);

        clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipListener = new ClipboardManager.OnPrimaryClipChangedListener() {
            @Override
            public void onPrimaryClipChanged() {
                captureClip();
            }
        };
        if (clipboard != null) clipboard.addPrimaryClipChangedListener(clipListener);
    }

    @Override
    public void onDestroy() {
        if (clipboard != null && clipListener != null) clipboard.removePrimaryClipChangedListener(clipListener);
        if (dict != null) dict.flush();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override
    public View onCreateInputView() {
        return buildInputView();
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        long reset = prefs.getLong(Prefs.DICT_RESET, 0L);
        if (reset != seenDictReset) {
            seenDictReset = reset;
            dict.clearUser();
        }
        if (kv == null || !builtSignature.equals(signature())) {
            setInputView(onCreateInputView());
        }
        readEditorInfo(info);
        shift = false;
        caps = false;
        shiftAuto = false;
        showView(V_KEYS);
        applyViewState();
        refresh();
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        super.onFinishInputView(finishingInput);
        if (dict != null) dict.flush();
        showView(V_KEYS);
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                candidatesStart, candidatesEnd);
        scheduleRefresh();
    }

    // ------------------------------------------------------------------ membangun tampilan

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private String signature() {
        return prefs.getInt(Prefs.THEME, 0) + "|" + prefs.getInt(Prefs.HEIGHT, 100) + "|"
                + prefs.getInt(Prefs.ONE_HAND, 0) + "|" + prefs.getBoolean(Prefs.NUMBER_ROW, false);
    }

    private View buildInputView() {
        builtSignature = signature();
        theme = Themes.get(prefs.getInt(Prefs.THEME, 0));
        boolean numRow = prefs.getBoolean(Prefs.NUMBER_ROW, false);
        int scale = prefs.getInt(Prefs.HEIGHT, 100);
        int rows = numRow ? 5 : 4;
        int kbHeight = dp(50f * rows * scale / 100f);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bg);

        root.addView(buildStrip(), new LinearLayout.LayoutParams(MATCH, dp(44)));

        FrameLayout stack = new FrameLayout(this);
        kv = new NinjaKeyboardView(this);
        kv.setListener(this);
        kv.setTheme(theme);
        kv.setTotalHeight(kbHeight);
        kv.setOneHand(prefs.getInt(Prefs.ONE_HAND, 0));
        stack.addView(kv, new FrameLayout.LayoutParams(MATCH, kbHeight));

        emojiPanel = buildEmojiPanel();
        emojiPanel.setVisibility(View.GONE);
        stack.addView(emojiPanel, new FrameLayout.LayoutParams(MATCH, kbHeight));

        clipPanel = buildClipPanel();
        clipPanel.setVisibility(View.GONE);
        stack.addView(clipPanel, new FrameLayout.LayoutParams(MATCH, kbHeight));

        root.addView(stack, new LinearLayout.LayoutParams(MATCH, kbHeight));
        return root;
    }

    private TextView iconButton(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        t.setTextColor(theme.text);
        return t;
    }

    private TextView barButton(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(theme.text);
        t.setBackgroundColor(theme.keyFn);
        t.setPadding(dp(12), 0, dp(12), 0);
        return t;
    }

    private View buildStrip() {
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBackgroundColor(theme.bg);

        TextView clipBtn = iconButton("\uD83D\uDCCB");
        clipBtn.setOnClickListener(v -> showView(V_CLIP));
        strip.addView(clipBtn, new LinearLayout.LayoutParams(dp(44), MATCH));

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            t.setTextColor(theme.text);
            t.setOnClickListener(v -> pickSuggestion(idx));
            sugg[i] = t;
            strip.addView(t, new LinearLayout.LayoutParams(0, MATCH, 1f));
            if (i < 2) {
                View d = new View(this);
                d.setBackgroundColor(theme.hint);
                d.setAlpha(0.4f);
                strip.addView(d, new LinearLayout.LayoutParams(dp(1), dp(22)));
            }
        }

        TextView gear = iconButton("\u2699\uFE0F");
        gear.setOnClickListener(v -> openSettings());
        strip.addView(gear, new LinearLayout.LayoutParams(dp(44), MATCH));
        return strip;
    }

    private View buildEmojiPanel() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(theme.bg);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(tabs, new ViewGroup.LayoutParams(WRAP, MATCH));
        col.addView(hs, new LinearLayout.LayoutParams(MATCH, dp(40)));

        emojiTabViews.clear();
        addEmojiTab(tabs, "\uD83D\uDD52", -1);
        for (int i = 0; i < emojiCats.size(); i++) addEmojiTab(tabs, emojiCats.get(i).icon, i);

        emojiGrid = new GridView(this);
        emojiGrid.setNumColumns(8);
        emojiGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        emojiAdapter = new EmojiAdapter();
        emojiGrid.setAdapter(emojiAdapter);
        emojiGrid.setOnItemClickListener((parent, view, position, id) -> commitEmoji(emojiAdapter.getItem(position)));
        col.addView(emojiGrid, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        TextView abc = barButton("ABC");
        abc.setOnClickListener(v -> showView(V_KEYS));
        TextView del = barButton("\u232B");
        del.setOnClickListener(v -> onSpecial(Layouts.T_DEL));
        bar.addView(abc, new LinearLayout.LayoutParams(0, MATCH, 1f));
        bar.addView(del, new LinearLayout.LayoutParams(0, MATCH, 1f));
        col.addView(bar, new LinearLayout.LayoutParams(MATCH, dp(42)));

        selectEmojiTab(emojiCats.isEmpty() ? -1 : 0);
        return col;
    }

    private void addEmojiTab(LinearLayout tabs, String icon, final int idx) {
        TextView t = new TextView(this);
        t.setText(icon);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setTextColor(theme.text);
        t.setOnClickListener(v -> selectEmojiTab(idx));
        emojiTabViews.add(t);
        tabs.addView(t, new LinearLayout.LayoutParams(dp(46), MATCH));
    }

    private void selectEmojiTab(int idx) {
        if (emojiAdapter == null) return;
        List<String> items;
        if (idx < 0) items = loadRecent();
        else if (idx < emojiCats.size()) items = emojiCats.get(idx).items;
        else items = new ArrayList<>();
        emojiAdapter.setItems(items);
        if (emojiGrid != null) emojiGrid.setSelection(0);
        for (int i = 0; i < emojiTabViews.size(); i++) {
            emojiTabViews.get(i).setAlpha(i == idx + 1 ? 1f : 0.45f);
        }
    }

    private final class EmojiAdapter extends BaseAdapter {
        private List<String> items = new ArrayList<>();

        void setItems(List<String> l) {
            items = l;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public String getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView tv = convertView instanceof TextView
                    ? (TextView) convertView : new TextView(KeyboardService.this);
            tv.setText(items.get(position));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(8), 0, dp(8));
            tv.setTextColor(theme.text);
            return tv;
        }
    }

    private View buildClipPanel() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(theme.bg);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Clipboard");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.text);
        title.setPadding(dp(14), 0, 0, 0);
        TextView clear = barButton("Hapus semua");
        clear.setOnClickListener(v -> {
            clips.clear();
            refreshClips();
        });
        TextView back = barButton("ABC");
        back.setOnClickListener(v -> showView(V_KEYS));
        head.addView(title, new LinearLayout.LayoutParams(0, MATCH, 1f));
        head.addView(clear, new LinearLayout.LayoutParams(WRAP, MATCH));
        head.addView(back, new LinearLayout.LayoutParams(dp(64), MATCH));
        col.addView(head, new LinearLayout.LayoutParams(MATCH, dp(42)));

        FrameLayout body = new FrameLayout(this);
        ListView list = new ListView(this);
        list.setDivider(new ColorDrawable(theme.bg));
        list.setDividerHeight(dp(4));
        clipAdapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return clipItems.size();
            }

            @Override
            public Object getItem(int position) {
                return clipItems.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = convertView instanceof TextView
                        ? (TextView) convertView : new TextView(KeyboardService.this);
                tv.setText(clipItems.get(position));
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                tv.setTextColor(theme.text);
                tv.setMaxLines(2);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setBackgroundColor(theme.key);
                tv.setPadding(dp(12), dp(10), dp(12), dp(10));
                return tv;
            }
        };
        list.setAdapter(clipAdapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < clipItems.size()) commitRaw(clipItems.get(position));
            showView(V_KEYS);
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            clips.removeAt(position);
            refreshClips();
            return true;
        });
        body.addView(list, new FrameLayout.LayoutParams(MATCH, MATCH));

        clipEmptyView = new TextView(this);
        clipEmptyView.setText("Belum ada yang disalin.\nTekan lama item untuk menghapusnya.");
        clipEmptyView.setGravity(Gravity.CENTER);
        clipEmptyView.setTextColor(theme.hint);
        clipEmptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        body.addView(clipEmptyView, new FrameLayout.LayoutParams(MATCH, MATCH));
        col.addView(body, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        return col;
    }

    private void refreshClips() {
        clipItems = clips.list();
        if (clipAdapter != null) clipAdapter.notifyDataSetChanged();
        if (clipEmptyView != null) clipEmptyView.setVisibility(clipItems.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showView(int v) {
        if (kv == null || emojiPanel == null || clipPanel == null) return;
        kv.setVisibility(v == V_KEYS ? View.VISIBLE : View.GONE);
        emojiPanel.setVisibility(v == V_EMOJI ? View.VISIBLE : View.GONE);
        clipPanel.setVisibility(v == V_CLIP ? View.VISIBLE : View.GONE);
        if (v == V_EMOJI) selectEmojiTab(loadRecent().isEmpty() && !emojiCats.isEmpty() ? 0 : -1);
        if (v == V_CLIP) refreshClips();
    }

    private Layouts.Page currentPage() {
        switch (page) {
            case PAGE_SYM1:
                return Layouts.symbols1();
            case PAGE_SYM2:
                return Layouts.symbols2();
            default:
                return Layouts.letters(prefs.getBoolean(Prefs.NUMBER_ROW, false));
        }
    }

    private void applyViewState() {
        if (kv == null) return;
        kv.setOptions(prefs.getBoolean(Prefs.HAPTIC, true), prefs.getBoolean(Prefs.SOUND, false),
                prefs.getBoolean(Prefs.POPUP, true));
        kv.setNinja(ninja, ninja ? loadNinjaFont() : null);
        kv.setEnterLabel(enterLabel);
        kv.setPage(currentPage());
        kv.setShift(shift, caps);
    }

    private Typeface loadNinjaFont() {
        if (!ninjaFontTried) {
            ninjaFontTried = true;
            try {
                ninjaFont = Typeface.createFromAsset(getAssets(), "fonts/ninjargon.ttf");
            } catch (Exception e) {
                ninjaFont = null;
            }
        }
        return ninjaFont;
    }

    // ------------------------------------------------------------------ info kolom input

    private void readEditorInfo(EditorInfo info) {
        fieldPassword = false;
        fieldNoSuggest = false;
        page = PAGE_ABC;
        enterLabel = null;
        if (info == null) return;

        int cls = info.inputType & InputType.TYPE_MASK_CLASS;
        int var = info.inputType & InputType.TYPE_MASK_VARIATION;
        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
                || cls == InputType.TYPE_CLASS_DATETIME) {
            page = PAGE_SYM1;
            fieldNoSuggest = true;
            if (cls == InputType.TYPE_CLASS_NUMBER && var == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
                fieldPassword = true;
            }
        } else if (cls == InputType.TYPE_CLASS_TEXT) {
            if (var == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || var == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || var == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) {
                fieldPassword = true;
            }
            if (var == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    || var == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                    || var == InputType.TYPE_TEXT_VARIATION_URI) {
                fieldNoSuggest = true;
            }
            if ((info.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) fieldNoSuggest = true;
        } else {
            fieldNoSuggest = true;
        }

        if ((info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0) {
            switch (info.imeOptions & EditorInfo.IME_MASK_ACTION) {
                case EditorInfo.IME_ACTION_GO:
                    enterLabel = "Go";
                    break;
                case EditorInfo.IME_ACTION_SEARCH:
                    enterLabel = "Cari";
                    break;
                case EditorInfo.IME_ACTION_SEND:
                    enterLabel = "Kirim";
                    break;
                case EditorInfo.IME_ACTION_NEXT:
                    enterLabel = "Next";
                    break;
                case EditorInfo.IME_ACTION_DONE:
                    enterLabel = "Selesai";
                    break;
                case EditorInfo.IME_ACTION_PREVIOUS:
                    enterLabel = "Prev";
                    break;
                default:
                    break;
            }
        }
    }

    // ------------------------------------------------------------------ event tombol

    private boolean runeOutput() {
        return ninja && prefs.getInt(Prefs.NINJA_OUT, 0) == 0;
    }

    @Override
    public void onText(String t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || t == null || t.isEmpty()) return;
        char c0 = t.charAt(0);
        if (!Character.isLetterOrDigit(c0) && c0 != '\'') learnCurrent(ic); // tanda baca = akhir kata
        ic.commitText(runeOutput() ? Ninjargon.toRunes(t) : t, 1);
        if (shift && !caps) {
            shift = false;
            shiftAuto = false;
            if (kv != null) kv.setShift(false, false);
        }
        scheduleRefresh();
    }

    @Override
    public void onSpecial(int type) {
        switch (type) {
            case Layouts.T_DEL:
                doDelete();
                break;
            case Layouts.T_ENTER:
                doEnter();
                break;
            case Layouts.T_SPACE:
                doSpace();
                break;
            case Layouts.T_SHIFT:
                doShift();
                break;
            case Layouts.T_TO_SYM1:
                page = PAGE_SYM1;
                applyPage();
                break;
            case Layouts.T_TO_SYM2:
                page = PAGE_SYM2;
                applyPage();
                break;
            case Layouts.T_TO_ABC:
                page = PAGE_ABC;
                applyPage();
                break;
            case Layouts.T_EMOJI:
                showView(V_EMOJI);
                break;
            case Layouts.T_NINJA:
                ninja = !ninja;
                prefs.edit().putBoolean(Prefs.NINJA_ON, ninja).apply();
                if (kv != null) kv.setNinja(ninja, ninja ? loadNinjaFont() : null);
                scheduleRefresh();
                break;
            case Layouts.T_PICKER:
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showInputMethodPicker();
                break;
            case Layouts.T_SETTINGS:
                openSettings();
                break;
            case Layouts.T_EXPAND:
                prefs.edit().putInt(Prefs.ONE_HAND, 0).apply();
                if (kv != null) kv.setOneHand(0);
                break;
            default:
                break;
        }
    }

    @Override
    public void onCursorMove(int dir) {
        sendDownUpKeyEvents(dir < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    private void applyPage() {
        if (kv == null) return;
        kv.setPage(currentPage());
        kv.setShift(shift, caps);
    }

    private void doShift() {
        long now = SystemClock.uptimeMillis();
        if (caps) {
            caps = false;
            shift = false;
        } else if (shift && now - lastShiftTap < 350) {
            caps = true;
            shift = true;
        } else {
            shift = !shift;
        }
        shiftAuto = false;
        lastShiftTap = now;
        if (kv != null) kv.setShift(shift, caps);
    }

    private void doDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
        } else {
            CharSequence before = ic.getTextBeforeCursor(2, 0);
            if (before == null || before.length() == 0) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            } else {
                int n = 1;
                if (before.length() == 2 && Character.isHighSurrogate(before.charAt(0))
                        && Character.isLowSurrogate(before.charAt(1))) {
                    n = 2;
                }
                ic.deleteSurroundingText(n, 0);
            }
        }
        scheduleRefresh();
    }

    private void doEnter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        learnCurrent(ic);
        EditorInfo ei = getCurrentInputEditorInfo();
        int action = ei == null ? EditorInfo.IME_ACTION_NONE : (ei.imeOptions & EditorInfo.IME_MASK_ACTION);
        boolean plain = ei == null
                || (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
                || action == EditorInfo.IME_ACTION_NONE
                || action == EditorInfo.IME_ACTION_UNSPECIFIED;
        if (plain) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
        else ic.performEditorAction(action);
        scheduleRefresh();
    }

    private void doSpace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long now = SystemClock.uptimeMillis();
        boolean handled = false;
        if (prefs.getBoolean(Prefs.DOUBLE_SPACE, true) && now - lastSpaceTime < 500) {
            CharSequence b = ic.getTextBeforeCursor(2, 0);
            if (b != null && b.length() == 2 && b.charAt(1) == ' ' && Character.isLetterOrDigit(b.charAt(0))) {
                ic.deleteSurroundingText(1, 0);
                ic.commitText(". ", 1);
                handled = true;
            }
        }
        if (!handled) {
            learnCurrent(ic);
            ic.commitText(" ", 1);
        }
        lastSpaceTime = handled ? 0 : now;
        scheduleRefresh();
    }

    // ------------------------------------------------------------------ emoji + clipboard

    private ArrayList<String> loadRecent() {
        ArrayList<String> out = new ArrayList<>();
        String raw = prefs.getString(Prefs.RECENT_EMOJI, "");
        if (raw != null && !raw.isEmpty()) {
            for (String s : raw.split(" ")) {
                if (!s.isEmpty()) out.add(s);
            }
        }
        return out;
    }

    private void commitEmoji(String e) {
        if (e == null) return;
        commitRaw(e);
        ArrayList<String> recent = loadRecent();
        recent.remove(e);
        recent.add(0, e);
        while (recent.size() > 32) recent.remove(recent.size() - 1);
        prefs.edit().putString(Prefs.RECENT_EMOJI, TextUtils.join(" ", recent)).apply();
    }

    private void commitRaw(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || s == null) return;
        ic.commitText(s, 1);
        scheduleRefresh();
    }

    private void captureClip() {
        if (clipboard == null || !prefs.getBoolean(Prefs.CLIP_HISTORY, true)) return;
        try {
            ClipData d = clipboard.getPrimaryClip();
            if (d == null || d.getItemCount() == 0) return;
            ClipDescription desc = d.getDescription();
            if (desc != null && desc.getExtras() != null
                    && desc.getExtras().getBoolean("android.content.extra.IS_SENSITIVE", false)) {
                return; // jangan simpan salinan yang ditandai sensitif (mis. password manager)
            }
            CharSequence t = d.getItemAt(0).coerceToText(this);
            if (t != null) clips.add(t.toString());
        } catch (Exception ignored) {
            // clipboard tidak bisa dibaca saat ini
        }
    }

    // ------------------------------------------------------------------ saran kata

    private void scheduleRefresh() {
        handler.removeCallbacks(refreshRun);
        handler.post(refreshRun);
    }

    private static boolean isWordChar(char c) {
        return Character.isLetter(c) || c == '\'';
    }

    private String readWord(InputConnection ic) {
        CharSequence cs = ic.getTextBeforeCursor(40, 0);
        if (cs == null) return "";
        String b = cs.toString();
        if (runeOutput()) b = Ninjargon.toLatin(b);
        int i = b.length();
        while (i > 0 && isWordChar(b.charAt(i - 1))) i--;
        String w = b.substring(i);
        while (w.startsWith("'")) w = w.substring(1);
        return w;
    }

    private boolean suggestionsAllowed() {
        return prefs.getBoolean(Prefs.SUGGEST, true) && !fieldPassword && !fieldNoSuggest && dict != null;
    }

    private void learnCurrent(InputConnection ic) {
        if (dict == null || fieldPassword || fieldNoSuggest) return;
        if (!prefs.getBoolean(Prefs.LEARN, true)) return;
        dict.learn(readWord(ic));
    }

    private void refresh() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            updateStrip("");
            return;
        }

        if (prefs.getBoolean(Prefs.AUTOCAP, true) && !caps && page == PAGE_ABC && kv != null) {
            EditorInfo ei = getCurrentInputEditorInfo();
            int mode = ei == null ? 0 : ic.getCursorCapsMode(ei.inputType);
            boolean want = mode != 0;
            if (want && !shift) {
                shift = true;
                shiftAuto = true;
                kv.setShift(true, caps);
            } else if (!want && shift && shiftAuto) {
                shift = false;
                shiftAuto = false;
                kv.setShift(false, caps);
            }
        }
        updateStrip(suggestionsAllowed() ? readWord(ic) : "");
    }

    private static String adaptCase(String w, String cur) {
        if (w.isEmpty() || cur.isEmpty()) return w;
        String up = cur.toUpperCase(Locale.ROOT);
        if (cur.length() > 1 && cur.equals(up) && !cur.equals(cur.toLowerCase(Locale.ROOT))) {
            return w.toUpperCase(Locale.ROOT);
        }
        if (Character.isUpperCase(cur.charAt(0))) {
            return Character.toUpperCase(w.charAt(0)) + w.substring(1);
        }
        return w;
    }

    private void updateStrip(String cur) {
        for (int i = 0; i < 3; i++) {
            suggestOut[i] = null;
            if (sugg[i] != null) sugg[i].setText("");
        }
        if (cur.isEmpty()) {
            if (ninja && sugg[1] != null) sugg[1].setText("\u5FCD  NINJARGON");
            return;
        }
        ArrayList<String> out = new ArrayList<>();
        out.add(cur);
        String[] cand = dict.suggest(cur, 3);
        for (String w : cand) {
            if (out.size() >= 3) break;
            out.add(adaptCase(w, cur));
        }
        for (int i = 0; i < out.size() && i < 3; i++) {
            suggestOut[i] = out.get(i);
            if (sugg[i] != null) sugg[i].setText(out.get(i));
        }
    }

    private void pickSuggestion(int idx) {
        String w = suggestOut[idx];
        if (w == null) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String cur = readWord(ic);
        if (!cur.isEmpty()) ic.deleteSurroundingText(cur.length(), 0);
        ic.commitText((runeOutput() ? Ninjargon.toRunes(w) : w) + " ", 1);
        scheduleRefresh();
    }

    private void openSettings() {
        Intent i = new Intent(this, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        requestHideSelf(0);
    }
}
