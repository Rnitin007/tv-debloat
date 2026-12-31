package com.debloat.tvlauncher;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    // Design grid is 1920x1080; everything is multiplied by S to fit the real display.
    private static final int COLS = 4;
    private static final int TW = 380, TH = 214, PX = 416, PY = 290, GX = 146;
    private static final int BAND_X = 96, BAND_Y = 720, BAND_W = 1728, BAND_H = 290, DOCK_TILE_Y = 758;
    private static final int PAGE_H = 1080, GRID_TOP = 1130;
    private static final float FOCUS_SCALE = 1.08f;

    private static class Item {
        String pkg, label;
        Intent intent;
        Drawable img;
        boolean banner;
    }

    private static class InputEntry {
        String id, label;
        boolean connected, tuner;
    }

    private float S;
    private SharedPreferences prefs;

    private ScrollView scroll;
    private FrameLayout content;
    private View glow;
    private GradientDrawable glowDrawable;
    private GlassView glass;
    private TextView bigName, greeting, wifiText;
    private LinearLayout pillBar;
    private final TextView[] pills = new TextView[3];
    private FrameLayout dockLayer;
    private RecyclerView grid;
    private GridAdapter adapter;
    private LinearLayout dropdown;

    private final List<Item> dock = new ArrayList<>();
    private final List<Item> apps = new ArrayList<>();
    private final List<FrameLayout> dockTiles = new ArrayList<>();
    private final List<InputEntry> inputs = new ArrayList<>();

    private int row = 1, col = 0;
    private boolean ddOpen;
    private int ddIndex;
    private int glowColor = 0xFF5B7CFA;
    private ValueAnimator glowAnim;
    private Typeface outfit;

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { reload(); }
    };

    private int p(float v) { return Math.round(v * S); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        S = getResources().getDisplayMetrics().widthPixels / 1920f;
        prefs = getSharedPreferences("home", MODE_PRIVATE);
        outfit = Typeface.createFromAsset(getAssets(), "Outfit.ttf");
        buildUi();
        loadApps();
        populate();
        restoreSelection();
        content.post(new Runnable() { @Override public void run() { applySelection(false); } });
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
    }

    @Override protected void onStop() {
        super.onStop();
        try { unregisterReceiver(pkgReceiver); } catch (Exception ignored) { }
    }

    @Override protected void onResume() {
        super.onResume();
        refreshGreeting();
        refreshWifi();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // Home pressed while already open: back to the dock.
        closeDropdown();
        row = 1;
        applySelection(true);
    }

    // ---------------------------------------------------------------- UI

    private TextView text(String s, float sizePx, int color, int weight) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, p(sizePx));
        t.setTextColor(color);
        t.setTypeface(outfit);
        t.setFontVariationSettings("'wght' " + weight);
        t.setIncludeFontPadding(false);
        return t;
    }

    private FrameLayout.LayoutParams at(float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                w < 0 ? ViewGroup.LayoutParams.WRAP_CONTENT : p(w),
                h < 0 ? ViewGroup.LayoutParams.WRAP_CONTENT : p(h));
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.leftMargin = p(x);
        lp.topMargin = p(y);
        return lp;
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        scroll.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        content = new FrameLayout(this);
        scroll.addView(content, new ViewGroup.LayoutParams(-1, p(PAGE_H + 400)));

        // Ambient glow behind the dock.
        glow = new View(this);
        glowDrawable = new GradientDrawable();
        glowDrawable.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowDrawable.setGradientRadius(p(600));
        glowDrawable.setGradientCenter(0.5f, 0.5f);
        glowDrawable.setColors(new int[]{withAlpha(glowColor, 0x70), 0x00000000});
        glow.setBackground(glowDrawable);
        glow.setAlpha(0f);
        content.addView(glow, at(360, 300, 1200, 1200));

        // Greeting, clock, date.
        greeting = text("", 36, 0xCCFFFFFF, 300);
        content.addView(greeting, at(96, 72, -1, -1));

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, p(150));
        clock.setTextColor(Color.WHITE);
        clock.setTypeface(outfit);
        clock.setFontVariationSettings("'wght' 100");
        clock.setIncludeFontPadding(false);
        content.addView(clock, at(92, 118, -1, -1));

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        date.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, p(38));
        date.setTextColor(0xB3FFFFFF);
        date.setTypeface(outfit);
        date.setFontVariationSettings("'wght' 300");
        date.setIncludeFontPadding(false);
        content.addView(date, at(96, 292, -1, -1));

        // Top-right pills.
        pillBar = new LinearLayout(this);
        pillBar.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-2, p(84));
        plp.gravity = Gravity.TOP | Gravity.RIGHT;
        plp.topMargin = p(72);
        plp.rightMargin = p(96);
        String[] names = {"Inputs", "Wi-Fi", "Settings"};
        for (int i = 0; i < 3; i++) {
            TextView t = text(names[i], 30, 0xF2FFFFFF, 400);
            t.setGravity(Gravity.CENTER);
            t.setPadding(p(40), 0, p(40), 0);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(p(42));
            bg.setColor(0x26FFFFFF);
            t.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -1);
            if (i > 0) lp.leftMargin = p(20);
            pillBar.addView(t, lp);
            pills[i] = t;
        }
        wifiText = pills[1];
        content.addView(pillBar, plp);

        // Focused dock app name.
        bigName = text("", 92, 0xFFFFFFFF, 200);
        content.addView(bigName, at(96, 590, 1700, -1));

        // Dock band + tiles.
        View band = new View(this);
        GradientDrawable bandBg = new GradientDrawable();
        bandBg.setCornerRadius(p(60));
        bandBg.setColor(0xFF1B1B1E);
        band.setBackground(bandBg);
        content.addView(band, at(BAND_X, BAND_Y, BAND_W, BAND_H));
        dockLayer = new FrameLayout(this);
        content.addView(dockLayer, at(0, 0, 1920, PAGE_H));

        // App grid.
        grid = new RecyclerView(this);
        grid.setLayoutManager(new GridLayoutManager(this, COLS));
        grid.setOverScrollMode(View.OVER_SCROLL_NEVER);
        grid.setFocusable(false);
        grid.setItemAnimator(null);
        adapter = new GridAdapter();
        grid.setAdapter(adapter);
        content.addView(grid, at(GX, GRID_TOP, COLS * PX, 400));

        // Inputs dropdown (hidden until opened).
        dropdown = new LinearLayout(this);
        dropdown.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable ddBg = new GradientDrawable();
        ddBg.setCornerRadius(p(36));
        ddBg.setColor(0xF0202024);
        dropdown.setBackground(ddBg);
        dropdown.setPadding(p(16), p(16), p(16), p(16));
        dropdown.setVisibility(View.GONE);
        content.addView(dropdown, new FrameLayout.LayoutParams(-2, -2));

        glass = new GlassView(this, p(3));
        content.addView(glass, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
    }

    // ---------------------------------------------------------------- data

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Map<String, Item> byPkg = new LinkedHashMap<>();
        String[] cats = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
        for (String cat : cats) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || byPkg.containsKey(pkg)) continue;
                Item it = new Item();
                it.pkg = pkg;
                it.label = String.valueOf(ri.loadLabel(pm));
                it.intent = new Intent(Intent.ACTION_MAIN).addCategory(cat)
                        .setClassName(pkg, ri.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                Drawable bn = ri.activityInfo.loadBanner(pm);
                it.banner = bn != null;
                it.img = bn != null ? bn : ri.activityInfo.loadIcon(pm);
                byPkg.put(pkg, it);
            }
        }
        dock.clear();
        for (String pkg : getResources().getStringArray(R.array.dock_packages)) {
            Item it = byPkg.remove(pkg);
            if (it != null && dock.size() < COLS) dock.add(it);
        }
        apps.clear();
        apps.addAll(byPkg.values());
        Collections.sort(apps, new Comparator<Item>() {
            @Override public int compare(Item a, Item b) { return a.label.compareToIgnoreCase(b.label); }
        });
    }

    private void reload() {
        loadApps();
        populate();
        clampSelection();
        applySelection(false);
    }

    private void populate() {
        dockLayer.removeAllViews();
        dockTiles.clear();
        for (int i = 0; i < dock.size(); i++) {
            FrameLayout tile = makeTile(dock.get(i));
            dockLayer.addView(tile, at(GX + i * PX, DOCK_TILE_Y, TW, TH));
            dockTiles.add(tile);
        }
        int rows = (apps.size() + COLS - 1) / COLS;
        ViewGroup.LayoutParams lp = grid.getLayoutParams();
        lp.height = p(Math.max(1, rows) * PY);
        grid.setLayoutParams(lp);
        ViewGroup.LayoutParams cl = content.getLayoutParams();
        cl.height = p(GRID_TOP + Math.max(1, rows) * PY + 200);
        content.setLayoutParams(cl);
        ViewGroup.LayoutParams gl = glass.getLayoutParams();
        gl.height = cl.height;
        glass.setLayoutParams(gl);
        adapter.notifyDataSetChanged();
    }

    private FrameLayout makeTile(Item it) {
        FrameLayout tile = new FrameLayout(this);
        tile.setBackgroundColor(0xFF26262A);
        tile.setClipToOutline(true);
        tile.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), p(22));
            }
        });
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(it.img);
        if (it.banner) {
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            tile.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        } else {
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(p(120), p(120));
            ilp.gravity = Gravity.CENTER;
            tile.addView(iv, ilp);
        }
        return tile;
    }

    private class GridAdapter extends RecyclerView.Adapter<GridAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            FrameLayout tile;
            TextView label;
            VH(FrameLayout cell, FrameLayout tile, TextView label) {
                super(cell);
                this.tile = tile;
                this.label = label;
            }
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            FrameLayout cell = new FrameLayout(MainActivity.this);
            cell.setLayoutParams(new RecyclerView.LayoutParams(p(PX), p(PY)));
            FrameLayout tile = new FrameLayout(MainActivity.this);
            tile.setBackgroundColor(0xFF26262A);
            tile.setClipToOutline(true);
            tile.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), p(22));
                }
            });
            cell.addView(tile, at(0, 0, TW, TH));
            TextView label = text("", 30, 0xFFFFFFFF, 300);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER_HORIZONTAL);
            label.setAlpha(0f);
            cell.addView(label, at(0, TH + 30, TW, -1));
            return new VH(cell, tile, label);
        }

        @Override public void onBindViewHolder(VH h, int pos) {
            Item it = apps.get(pos);
            h.tile.removeAllViews();
            ImageView iv = new ImageView(MainActivity.this);
            iv.setImageDrawable(it.img);
            if (it.banner) {
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                h.tile.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            } else {
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(p(120), p(120));
                ilp.gravity = Gravity.CENTER;
                h.tile.addView(iv, ilp);
            }
            h.label.setText(it.label);
            boolean sel = row >= 2 && (row - 2) * COLS + col == pos;
            h.tile.setScaleX(sel ? FOCUS_SCALE : 1f);
            h.tile.setScaleY(sel ? FOCUS_SCALE : 1f);
            h.label.setAlpha(sel ? 1f : 0f);
        }

        @Override public int getItemCount() { return apps.size(); }
    }

    // ---------------------------------------------------------------- selection

    private int rowCount() { return 2 + (apps.size() + COLS - 1) / COLS; }

    private int colsInRow(int r) {
        if (r == 0) return 3;
        if (r == 1) return Math.max(1, dock.size());
        int start = (r - 2) * COLS;
        return Math.max(1, Math.min(COLS, apps.size() - start));
    }

    private void clampSelection() {
        row = Math.max(0, Math.min(row, rowCount() - 1));
        if (row == 1 && dock.isEmpty() && !apps.isEmpty()) row = 2;
        col = Math.max(0, Math.min(col, colsInRow(row) - 1));
    }

    private void restoreSelection() {
        String last = prefs.getString("last", null);
        row = 1;
        col = 0;
        if (last != null) {
            for (int i = 0; i < dock.size(); i++) if (dock.get(i).pkg.equals(last)) { row = 1; col = i; }
            for (int i = 0; i < apps.size(); i++) if (apps.get(i).pkg.equals(last)) { row = 2 + i / COLS; col = i % COLS; }
        }
        clampSelection();
    }

    private void setTileFocus(int r, int c, boolean f) {
        float s = f ? FOCUS_SCALE : 1f;
        if (r == 1 && c < dockTiles.size()) {
            dockTiles.get(c).animate().scaleX(s).scaleY(s).setDuration(180).start();
        } else if (r >= 2) {
            RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition((r - 2) * COLS + c);
            if (vh instanceof GridAdapter.VH) {
                GridAdapter.VH h = (GridAdapter.VH) vh;
                h.tile.animate().scaleX(s).scaleY(s).setDuration(180).start();
                h.label.animate().alpha(f ? 1f : 0f).setDuration(180).start();
            }
        }
    }

    private int shownRow = -1, shownCol = -1;

    private void applySelection(boolean animate) {
        if (shownRow >= 0) setTileFocus(shownRow, shownCol, false);
        shownRow = row;
        shownCol = col;
        setTileFocus(row, col, true);

        RectF r = rectFor(row, col);
        float radius = row == 0 ? r.height() / 2f : p(30);
        glass.moveTo(r.left, r.top, r.width(), r.height(), radius, animate);

        // Dock name + glow only while the dock is selected.
        if (row == 1 && col < dock.size()) {
            Item it = dock.get(col);
            bigName.setText(it.label);
            bigName.animate().alpha(1f).setDuration(200).start();
            setGlow(sampleColor(it.img), 1f);
        } else {
            bigName.animate().alpha(0f).setDuration(200).start();
            glow.animate().alpha(row == 0 ? 0.35f : 0f).setDuration(250).start();
        }

        // Scroll the page: dock and top bar at the top, grid rows lifted under the pills.
        int target = row >= 2 ? p(GRID_TOP + (row - 2) * PY - 120) : 0;
        scroll.smoothScrollTo(0, target);

        if (row >= 2) {
            grid.post(new Runnable() { @Override public void run() { setTileFocus(row, col, true); } });
        }
    }

    private RectF rectFor(int r, int c) {
        if (ddOpen) {
            View v = dropdown.getChildAt(ddIndex);
            return new RectF(dropdown.getLeft() + v.getLeft() - p(4), dropdown.getTop() + v.getTop() - p(2),
                    dropdown.getLeft() + v.getRight() + p(4), dropdown.getTop() + v.getBottom() + p(2));
        }
        if (r == 0) {
            View v = pills[Math.min(c, 2)];
            float l = pillBar.getLeft() + v.getLeft(), t = pillBar.getTop() + v.getTop();
            return new RectF(l - p(6), t - p(6), l + v.getWidth() + p(6), t + v.getHeight() + p(6));
        }
        float x = p(GX + c * PX), y = r == 1 ? p(DOCK_TILE_Y) : p(GRID_TOP + (r - 2) * PY);
        float in = p(28);
        return new RectF(x - in, y - in, x + p(TW) + in, y + p(TH) + in);
    }

    // ---------------------------------------------------------------- keys

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean enter = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean dpad = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (!(enter || dpad || k == KeyEvent.KEYCODE_BACK)) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (enter) { if (e.getRepeatCount() == 0) activate(); }
            else if (k == KeyEvent.KEYCODE_BACK) back();
            else move(k);
        }
        return true;
    }

    private void back() {
        if (ddOpen) { closeDropdown(); return; }
        if (row != 1) { row = 1; clampSelection(); applySelection(true); }
    }

    private void move(int k) {
        if (ddOpen) {
            if (k == KeyEvent.KEYCODE_DPAD_UP) ddIndex = Math.max(0, ddIndex - 1);
            else if (k == KeyEvent.KEYCODE_DPAD_DOWN) ddIndex = Math.min(inputs.size() - 1, ddIndex + 1);
            else { closeDropdown(); return; }
            applySelection(true);
            return;
        }
        int nr = row, nc = col;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: nc = Math.max(0, col - 1); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: nc = Math.min(colsInRow(row) - 1, col + 1); break;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (row == 0) return;
                nr = row - 1;
                if (nr == 1 && dock.isEmpty()) nr = 0;
                if (row == 1) nc = Math.min(col, 2);
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (row >= rowCount() - 1) return;
                nr = row + 1;
                if (row == 0) nc = Math.min(col + 1, Math.max(0, dock.size() - 1));
                if (nr == 1 && dock.isEmpty()) nr = 2;
                break;
        }
        row = nr;
        col = Math.min(nc, colsInRow(nr) - 1);
        applySelection(true);
    }

    private void activate() {
        if (ddOpen) {
            InputEntry in = inputs.get(ddIndex);
            closeDropdown();
            switchInput(in);
            return;
        }
        if (row == 0) {
            if (col == 0) openDropdown();
            else if (col == 1) launchSettings(Settings.ACTION_WIFI_SETTINGS);
            else launchSettings(Settings.ACTION_SETTINGS);
            return;
        }
        Item it = row == 1 ? (col < dock.size() ? dock.get(col) : null)
                : apps.get((row - 2) * COLS + col);
        if (it == null) return;
        prefs.edit().putString("last", it.pkg).apply();
        try { startActivity(it.intent); } catch (Exception ignored) { }
    }

    private void launchSettings(String action) {
        try { startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception ignored) { }
    }

    // ---------------------------------------------------------------- inputs dropdown

    private void loadInputs() {
        inputs.clear();
        TvInputManager tim = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
        if (tim == null) return;
        List<InputEntry> hdmi = new ArrayList<>(), other = new ArrayList<>();
        InputEntry tuner = null;
        for (TvInputInfo info : tim.getTvInputList()) {
            int type = info.getType();
            InputEntry e = new InputEntry();
            e.id = info.getId();
            CharSequence custom = info.loadCustomLabel(this);
            CharSequence lbl = custom != null && custom.length() > 0 ? custom : info.loadLabel(this);
            e.connected = tim.getInputState(e.id) != TvInputManager.INPUT_STATE_DISCONNECTED;
            if (type == TvInputInfo.TYPE_HDMI) {
                if (info.isHidden(this)) continue;
                e.label = String.valueOf(lbl);
                hdmi.add(e);
            } else if (type == TvInputInfo.TYPE_COMPOSITE || type == TvInputInfo.TYPE_COMPONENT) {
                e.label = String.valueOf(lbl);
                other.add(e);
            } else if (type == TvInputInfo.TYPE_TUNER && tuner == null) {
                e.label = "Live TV";
                e.tuner = true;
                e.connected = true;
                tuner = e;
            }
        }
        Collections.sort(hdmi, new Comparator<InputEntry>() {
            @Override public int compare(InputEntry a, InputEntry b) { return a.label.compareToIgnoreCase(b.label); }
        });
        inputs.addAll(hdmi);
        inputs.addAll(other);
        if (tuner != null) inputs.add(tuner);
    }

    private void openDropdown() {
        loadInputs();
        if (inputs.isEmpty()) return;
        dropdown.removeAllViews();
        for (InputEntry in : inputs) {
            TextView t = text(in.label, 32, in.connected ? 0xFFFFFFFF : 0x80FFFFFF, 400);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(p(28), 0, p(28), 0);
            dropdown.addView(t, new LinearLayout.LayoutParams(p(360), p(68)));
        }
        View pill = pills[0];
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dropdown.getLayoutParams();
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.leftMargin = pillBar.getLeft() + pill.getLeft();
        lp.topMargin = pillBar.getBottom() + p(14);
        dropdown.setLayoutParams(lp);
        dropdown.setVisibility(View.VISIBLE);
        ddOpen = true;
        ddIndex = 0;
        dropdown.post(new Runnable() { @Override public void run() { applySelection(false); } });
    }

    private void closeDropdown() {
        if (!ddOpen) return;
        ddOpen = false;
        dropdown.setVisibility(View.GONE);
        applySelection(true);
    }

    private void switchInput(InputEntry in) {
        Intent i;
        if (in.tuner) i = new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI);
        else i = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(in.id));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(i); } catch (Exception ignored) { }
    }

    // ---------------------------------------------------------------- misc

    private void refreshGreeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        greeting.setText(h < 5 ? "Good night" : h < 12 ? "Good morning" : h < 18 ? "Good afternoon" : "Good evening");
    }

    private void refreshWifi() {
        String name = "Wi-Fi";
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            WifiInfo wi = wm.getConnectionInfo();
            String ssid = wi == null ? null : wi.getSSID();
            if (ssid != null && !ssid.equals("<unknown ssid>") && !ssid.equals("0x")) {
                name = ssid.replace("\"", "");
            }
        } catch (Exception ignored) { }
        wifiText.setText(name);
    }

    private static int withAlpha(int c, int a) { return (a << 24) | (c & 0x00FFFFFF); }

    private void setGlow(int target, float alpha) {
        glow.animate().alpha(alpha).setDuration(300).start();
        if (glowAnim != null) glowAnim.cancel();
        final int from = glowColor;
        glowAnim = ValueAnimator.ofObject(new ArgbEvaluator(), from, target);
        glowAnim.setDuration(450);
        glowAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                glowColor = (Integer) a.getAnimatedValue();
                glowDrawable.setColors(new int[]{withAlpha(glowColor, 0x70), 0x00000000});
            }
        });
        glowAnim.start();
    }

    private final Map<Drawable, Integer> colorCache = new java.util.HashMap<>();

    private int sampleColor(Drawable d) {
        Integer cached = colorCache.get(d);
        if (cached != null) return cached;
        int result = 0xFF5B7CFA;
        try {
            Drawable.ConstantState cs = d.getConstantState();
            Drawable copy = cs != null ? cs.newDrawable().mutate() : null;
            if (copy != null) {
                Bitmap b = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(b);
                copy.setBounds(0, 0, 16, 9);
                copy.draw(c);
                float rs = 0, gs = 0, bs = 0, ws = 0;
                float[] hsv = new float[3];
                for (int y = 0; y < 9; y++) {
                    for (int x = 0; x < 16; x++) {
                        int px = b.getPixel(x, y);
                        if (Color.alpha(px) < 128) continue;
                        Color.colorToHSV(px, hsv);
                        float w = 0.05f + hsv[1] * hsv[2];
                        rs += Color.red(px) * w; gs += Color.green(px) * w; bs += Color.blue(px) * w; ws += w;
                    }
                }
                if (ws > 0) {
                    float r = rs / ws, g = gs / ws, bl = bs / ws;
                    float m = Math.max(r, Math.max(g, bl));
                    if (m > 1 && m < 200) { float k = 200f / m; r = Math.min(255, r * k); g = Math.min(255, g * k); bl = Math.min(255, bl * k); }
                    result = Color.rgb((int) r, (int) g, (int) bl);
                }
                b.recycle();
            }
        } catch (Exception ignored) { }
        colorCache.put(d, result);
        return result;
    }
}
