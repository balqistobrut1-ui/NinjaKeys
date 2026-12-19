package com.zuan.ninjakeys;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Locale;

/** Keyboard yang digambar langsung di Canvas: multi-touch, tekan-lama, repeat hapus, geser spasi. */
public class NinjaKeyboardView extends View {

    public interface Listener {
        /** Karakter biasa (sudah mengikuti shift). */
        void onText(String text);

        /** Tombol fungsi: salah satu Layouts.T_* */
        void onSpecial(int type);

        /** Geser di spasi: -1 kiri, +1 kanan. */
        void onCursorMove(int dir);
    }

    private static final class KeyBox {
        final Layouts.Key key;
        final RectF rect = new RectF(); // area gambar
        final RectF hit = new RectF();  // area sentuh (tanpa celah)
        int pressCount;

        KeyBox(Layouts.Key key) {
            this.key = key;
        }
    }

    private static final class Pointer {
        KeyBox box;
        float downX;
        float lastX;
        boolean consumed;
        boolean moved;
        Runnable longRun;
        Runnable repeatRun;
    }

    private static final long LONG_PRESS_MS = 350;
    private static final long REPEAT_START_MS = 400;
    private static final long REPEAT_MS = 45;

    private Listener listener;
    private Themes.Theme theme = Themes.get(0);
    private Layouts.Page page = Layouts.letters(false);
    private final ArrayList<KeyBox> boxes = new ArrayList<>();
    private final SparseArray<Pointer> pointers = new SparseArray<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean shift;
    private boolean caps;
    private boolean ninja;
    private Typeface ninjaFont;
    private boolean popupOn = true;
    private boolean haptic = true;
    private boolean sound;
    private String enterLabel;
    private int oneHand;
    private int totalHeightPx;
    private float labelSize;

    private final float dp;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF tmp = new RectF();
    private final AudioManager audio;

    public NinjaKeyboardView(Context context) {
        super(context);
        dp = context.getResources().getDisplayMetrics().density;
        text.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTextAlign(Paint.Align.RIGHT);
        hintPaint.setTextSize(10f * dp);
        icon.setStyle(Paint.Style.STROKE);
        icon.setStrokeWidth(2f * dp);
        icon.setStrokeCap(Paint.Cap.ROUND);
        icon.setStrokeJoin(Paint.Join.ROUND);
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
    }

    // ------------------------------------------------------------------ setelan

    public void setListener(Listener l) {
        listener = l;
    }

    public void setTheme(Themes.Theme t) {
        theme = t;
        invalidate();
    }

    public void setPage(Layouts.Page p) {
        page = p;
        rebuild();
        invalidate();
    }

    public void setShift(boolean s, boolean c) {
        shift = s;
        caps = c;
        invalidate();
    }

    public void setNinja(boolean on, Typeface font) {
        ninja = on;
        ninjaFont = font;
        invalidate();
    }

    public void setEnterLabel(String label) {
        enterLabel = label;
        invalidate();
    }

    public void setOptions(boolean hapticOn, boolean soundOn, boolean popup) {
        haptic = hapticOn;
        sound = soundOn;
        popupOn = popup;
    }

    public void setOneHand(int mode) {
        oneHand = mode;
        rebuild();
        invalidate();
    }

    public void setTotalHeight(int px) {
        totalHeightPx = px;
        requestLayout();
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int h = totalHeightPx > 0 ? totalHeightPx : (int) (220 * dp);
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuild();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelAll();
    }

    private void rebuild() {
        cancelAll();
        boxes.clear();
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float hInset = 2.5f * dp;
        float vInset = 4f * dp;
        float areaX = 0f;
        float areaW = w;

        if (oneHand != 0) {
            areaW = w * 0.84f;
            areaX = oneHand == 1 ? 0f : w - areaW;
            float sideW = w - areaW;
            float sx = oneHand == 1 ? areaW : 0f;
            KeyBox side = new KeyBox(Layouts.EXPAND_KEY);
            side.hit.set(sx, 0, sx + sideW, h);
            side.rect.set(sx + hInset, vInset, sx + sideW - hInset, h - vInset);
            boxes.add(side);
        }

        int rows = page.rows.length;
        float rowH = h / (float) rows;
        labelSize = Math.min(rowH * 0.40f, 26f * dp);

        for (int r = 0; r < rows; r++) {
            Layouts.Key[] row = page.rows[r];
            float total = 0f;
            for (Layouts.Key k : row) total += k.weight;
            float x = areaX;
            for (Layouts.Key k : row) {
                float kw = areaW * k.weight / total;
                if (k.type != Layouts.T_PAD) {
                    KeyBox b = new KeyBox(k);
                    b.hit.set(x, r * rowH, x + kw, (r + 1) * rowH);
                    b.rect.set(x + hInset, r * rowH + vInset, x + kw - hInset, (r + 1) * rowH - vInset);
                    boxes.add(b);
                }
                x += kw;
            }
        }
    }

    // ------------------------------------------------------------------ gambar

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(theme.bg);
        for (KeyBox b : boxes) drawKey(c, b);
        if (popupOn) {
            for (int i = 0; i < pointers.size(); i++) {
                Pointer p = pointers.valueAt(i);
                if (p.box.key.type == Layouts.T_CHAR && !p.consumed) drawPopup(c, p.box);
            }
        }
    }

    private boolean isFunction(int t) {
        return t != Layouts.T_CHAR && t != Layouts.T_SPACE;
    }

    private boolean isAsciiLetter(Layouts.Key k) {
        return k.type == Layouts.T_CHAR && k.label.length() == 1
                && k.label.charAt(0) >= 'a' && k.label.charAt(0) <= 'z';
    }

    private String shownText(Layouts.Key k) {
        if (page.letters && (shift || caps)) return k.label.toUpperCase(Locale.ROOT);
        return k.label;
    }

    private void drawKey(Canvas c, KeyBox b) {
        Layouts.Key k = b.key;
        int t = k.type;
        boolean pressed = b.pressCount > 0;
        boolean fn = isFunction(t);

        int bg = pressed ? theme.keyPressed : (fn ? theme.keyFn : theme.key);
        int fg = fn ? theme.textFn : theme.text;

        if (t == Layouts.T_ENTER) {
            bg = pressed ? Themes.darker(theme.accent) : theme.accent;
            fg = theme.accentText;
        } else if (t == Layouts.T_SHIFT && (shift || caps)) {
            bg = theme.accent;
            fg = theme.accentText;
        } else if (t == Layouts.T_NINJA && ninja) {
            bg = pressed ? Themes.darker(theme.accent) : theme.accent;
            fg = theme.accentText;
        }

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(bg);
        float rad = 8f * dp;
        c.drawRoundRect(b.rect, rad, rad, fill);

        icon.setColor(fg);
        RectF r = b.rect;
        switch (t) {
            case Layouts.T_CHAR:
                drawKeyLabel(c, k, r, labelSize, fg);
                if (k.alt != null && !pressed) {
                    hintPaint.setColor(theme.hint);
                    c.drawText(k.alt, r.right - 4f * dp, r.top + 12f * dp, hintPaint);
                }
                if (ninja && isAsciiLetter(k)) {
                    hintPaint.setColor(theme.hint);
                    c.drawText(k.label.toUpperCase(Locale.ROOT), r.right - 4f * dp, r.bottom - 4f * dp, hintPaint);
                }
                break;
            case Layouts.T_SHIFT:
                drawShift(c, r, fg, shift || caps, caps);
                break;
            case Layouts.T_DEL:
                drawDel(c, r);
                break;
            case Layouts.T_ENTER:
                if (enterLabel == null) drawEnter(c, r);
                else drawCentered(c, enterLabel, r, labelSize * 0.62f, fg, Typeface.DEFAULT_BOLD);
                break;
            case Layouts.T_SPACE:
                drawCentered(c, ninja ? "NINJARGON" : "Indonesia \u00B7 English", r,
                        labelSize * 0.5f, theme.hint, null);
                break;
            case Layouts.T_CLIP:
                drawCentered(c, "CLIP", r, labelSize * 0.48f, fg, Typeface.DEFAULT_BOLD);
                break;
            case Layouts.T_NINJA:
                drawCentered(c, "OUT", r, labelSize * 0.52f, fg, Typeface.DEFAULT_BOLD);
                break;
            case Layouts.T_TO_SYM1:
                drawCentered(c, "?123", r, labelSize * 0.6f, fg, Typeface.DEFAULT_BOLD);
                break;
            case Layouts.T_TO_ABC:
                drawCentered(c, "ABC", r, labelSize * 0.6f, fg, Typeface.DEFAULT_BOLD);
                break;
            case Layouts.T_TO_SYM2:
                drawCentered(c, "=\\<", r, labelSize * 0.6f, fg, Typeface.DEFAULT_BOLD);
                break;
            case Layouts.T_EXPAND:
                drawExpand(c, r);
                break;
            default:
                break;
        }
    }

    private void drawPopup(Canvas c, KeyBox b) {
        RectF r = b.rect;
        float pw = r.width() * 1.3f;
        float ph = r.height() * 1.15f;
        float top = r.top - ph - 2f * dp;
        if (top < 0f) return; // baris paling atas: tidak ada ruang
        float left = r.centerX() - pw / 2f;
        float margin = 2f * dp;
        if (left < margin) left = margin;
        if (left + pw > getWidth() - margin) left = getWidth() - margin - pw;
        tmp.set(left, top, left + pw, top + ph);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(theme.popup);
        c.drawRoundRect(tmp, 10f * dp, 10f * dp, fill);
        drawKeyLabel(c, b.key, tmp, labelSize * 1.35f, theme.text);
    }

    private void drawKeyLabel(Canvas c, Layouts.Key k, RectF r, float size, int color) {
        if (ninja && isAsciiLetter(k)) {
            char up = Character.toUpperCase(k.label.charAt(0));
            if (ninjaFont != null) {
                drawCentered(c, String.valueOf(up), r, size * 1.1f, color, ninjaFont);
            } else {
                drawCentered(c, String.valueOf(Ninjargon.toRune(up)), r, size * 1.05f, color, null);
            }
        } else {
            drawCentered(c, shownText(k), r, size, color, null);
        }
    }

    private void drawCentered(Canvas c, String s, RectF r, float size, int color, Typeface tf) {
        text.setTextSize(size);
        text.setColor(color);
        text.setTypeface(tf == null ? Typeface.DEFAULT : tf);
        float y = r.centerY() - (text.descent() + text.ascent()) / 2f;
        c.drawText(s, r.centerX(), y, text);
    }

    private void drawShift(Canvas c, RectF r, int color, boolean filled, boolean capsLock) {
        float s = Math.min(r.width(), r.height()) * 0.28f;
        float cx = r.centerX();
        float cy = r.centerY() - (capsLock ? s * 0.12f : 0f);
        path.reset();
        path.moveTo(cx, cy - s);
        path.lineTo(cx + s, cy);
        path.lineTo(cx + s * 0.45f, cy);
        path.lineTo(cx + s * 0.45f, cy + s * 0.9f);
        path.lineTo(cx - s * 0.45f, cy + s * 0.9f);
        path.lineTo(cx - s * 0.45f, cy);
        path.lineTo(cx - s, cy);
        path.close();
        icon.setColor(color);
        icon.setStyle(filled ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        c.drawPath(path, icon);
        icon.setStyle(Paint.Style.STROKE);
        if (capsLock) {
            c.drawLine(cx - s * 0.45f, cy + s * 1.3f, cx + s * 0.45f, cy + s * 1.3f, icon);
        }
    }

    private void drawDel(Canvas c, RectF r) {
        float s = Math.min(r.width(), r.height()) * 0.26f;
        float cx = r.centerX();
        float cy = r.centerY();
        path.reset();
        path.moveTo(cx - s * 1.2f, cy);
        path.lineTo(cx - s * 0.5f, cy - s * 0.85f);
        path.lineTo(cx + s * 1.2f, cy - s * 0.85f);
        path.lineTo(cx + s * 1.2f, cy + s * 0.85f);
        path.lineTo(cx - s * 0.5f, cy + s * 0.85f);
        path.close();
        c.drawPath(path, icon);
        c.drawLine(cx - s * 0.1f, cy - s * 0.35f, cx + s * 0.65f, cy + s * 0.35f, icon);
        c.drawLine(cx + s * 0.65f, cy - s * 0.35f, cx - s * 0.1f, cy + s * 0.35f, icon);
    }

    private void drawEnter(Canvas c, RectF r) {
        float s = Math.min(r.width(), r.height()) * 0.26f;
        float cx = r.centerX();
        float cy = r.centerY();
        path.reset();
        path.moveTo(cx + s, cy - s * 0.8f);
        path.lineTo(cx + s, cy + s * 0.1f);
        path.lineTo(cx - s, cy + s * 0.1f);
        c.drawPath(path, icon);
        path.reset();
        path.moveTo(cx - s * 0.35f, cy - s * 0.55f);
        path.lineTo(cx - s, cy + s * 0.1f);
        path.lineTo(cx - s * 0.35f, cy + s * 0.75f);
        c.drawPath(path, icon);
    }

    private void drawShuriken(Canvas c, RectF r, int fg, int bg) {
        float cx = r.centerX();
        float cy = r.centerY();
        float outer = Math.min(r.width(), r.height()) * 0.32f;
        float inner = outer * 0.34f;
        path.reset();
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(-90 + i * 45);
            float rad = (i % 2 == 0) ? outer : inner;
            float px = cx + (float) (Math.cos(a) * rad);
            float py = cy + (float) (Math.sin(a) * rad);
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(fg);
        c.drawPath(path, fill);
        fill.setColor(bg);
        c.drawCircle(cx, cy, inner * 0.7f, fill);
    }

    private void drawExpand(Canvas c, RectF r) {
        float s = r.width() * 0.18f;
        float dir = oneHand == 1 ? 1f : -1f;
        float cx = r.centerX();
        float cy = r.centerY();
        icon.setColor(theme.textFn);
        path.reset();
        path.moveTo(cx - dir * s * 0.5f, cy - s);
        path.lineTo(cx + dir * s * 0.5f, cy);
        path.lineTo(cx - dir * s * 0.5f, cy + s);
        c.drawPath(path, icon);
    }

    // ------------------------------------------------------------------ sentuhan

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int idx = e.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                pointerDown(e.getPointerId(idx), e.getX(idx), e.getY(idx));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) {
                    pointerMove(e.getPointerId(i), e.getX(i), e.getY(i));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                pointerUp(e.getPointerId(idx));
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelAll();
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    private KeyBox findKey(float x, float y) {
        for (KeyBox b : boxes) {
            if (b.hit.contains(x, y)) return b;
        }
        float cx = Math.max(0f, Math.min(getWidth() - 1f, x));
        float cy = Math.max(0f, Math.min(getHeight() - 1f, y));
        if (cx != x || cy != y) {
            for (KeyBox b : boxes) {
                if (b.hit.contains(cx, cy)) return b;
            }
        }
        return null;
    }

    private boolean hasLong(Layouts.Key k) {
        return k.alt != null || k.longSpecial != 0;
    }

    private void pointerDown(final int id, float x, float y) {
        if (listener == null) return;
        KeyBox b = findKey(x, y);
        if (b == null) return;

        final Pointer p = new Pointer();
        p.box = b;
        p.downX = x;
        p.lastX = x;
        pointers.put(id, p);
        b.pressCount++;
        feedback(b.key.type);

        if (b.key.type == Layouts.T_DEL) {
            p.consumed = true;
            listener.onSpecial(Layouts.T_DEL);
            p.repeatRun = new Runnable() {
                @Override
                public void run() {
                    if (pointers.get(id) != p || listener == null) return;
                    listener.onSpecial(Layouts.T_DEL);
                    handler.postDelayed(this, REPEAT_MS);
                }
            };
            handler.postDelayed(p.repeatRun, REPEAT_START_MS);
        } else if (hasLong(b.key)) {
            scheduleLong(id, p);
        }
        invalidate();
    }

    private void scheduleLong(final int id, final Pointer p) {
        p.longRun = new Runnable() {
            @Override
            public void run() {
                if (pointers.get(id) != p || p.consumed || listener == null) return;
                p.consumed = true;
                Layouts.Key k = p.box.key;
                feedback(Layouts.T_CHAR);
                if (k.alt != null) listener.onText(k.alt);
                else if (k.longSpecial != 0) listener.onSpecial(k.longSpecial);
                invalidate();
            }
        };
        handler.postDelayed(p.longRun, LONG_PRESS_MS);
    }

    private void pointerMove(int id, float x, float y) {
        Pointer p = pointers.get(id);
        if (p == null || listener == null) return;
        int type = p.box.key.type;

        if (type == Layouts.T_SPACE) {
            if (!p.moved && Math.abs(x - p.downX) < 20f * dp) return;
            float step = 11f * dp;
            float dx = x - p.lastX;
            while (Math.abs(dx) >= step) {
                int dir = dx > 0 ? 1 : -1;
                listener.onCursorMove(dir);
                p.lastX += dir * step;
                dx = x - p.lastX;
                p.moved = true;
                p.consumed = true;
            }
            return;
        }

        if (type == Layouts.T_CHAR && !p.consumed) {
            KeyBox nb = findKey(x, y);
            if (nb != null && nb != p.box && nb.key.type == Layouts.T_CHAR) {
                p.box.pressCount = Math.max(0, p.box.pressCount - 1);
                p.box = nb;
                nb.pressCount++;
                if (p.longRun != null) handler.removeCallbacks(p.longRun);
                if (hasLong(nb.key)) scheduleLong(id, p);
                invalidate();
            }
        }
    }

    private void pointerUp(int id) {
        Pointer p = pointers.get(id);
        if (p == null) return;
        pointers.remove(id);
        if (p.longRun != null) handler.removeCallbacks(p.longRun);
        if (p.repeatRun != null) handler.removeCallbacks(p.repeatRun);
        p.box.pressCount = Math.max(0, p.box.pressCount - 1);
        invalidate();
        if (p.consumed || listener == null) return;

        Layouts.Key k = p.box.key;
        if (k.type == Layouts.T_CHAR) {
            listener.onText(page.letters && (shift || caps) ? k.label.toUpperCase(Locale.ROOT) : k.label);
        } else if (k.type != Layouts.T_PAD) {
            listener.onSpecial(k.type);
        }
    }

    private void cancelAll() {
        handler.removeCallbacksAndMessages(null);
        pointers.clear();
        for (KeyBox b : boxes) b.pressCount = 0;
    }

    private void feedback(int type) {
        if (haptic) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP,
                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        }
        if (sound && audio != null) {
            int fx;
            if (type == Layouts.T_DEL) fx = AudioManager.FX_KEYPRESS_DELETE;
            else if (type == Layouts.T_ENTER) fx = AudioManager.FX_KEYPRESS_RETURN;
            else if (type == Layouts.T_SPACE) fx = AudioManager.FX_KEYPRESS_SPACEBAR;
            else fx = AudioManager.FX_KEYPRESS_STANDARD;
            audio.playSoundEffect(fx, -1f);
        }
    }
}
