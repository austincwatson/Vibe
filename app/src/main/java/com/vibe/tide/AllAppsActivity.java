package com.vibe.tide;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Every installed app. A search box sits above the list, and a rail of letters on the
 * left jumps straight to the apps starting with that letter.
 *
 * Remote: Up from the first app reaches search, Left from any app reaches the rail at
 * that app's letter, moving along the rail scrolls the list, and OK or Right on a
 * letter selects its first app.
 */
public class AllAppsActivity extends Activity {

    private static final int RAIL_W = 40, LIST_W = 340, EDGE = 64, GAP = 16;

    private PillList list;
    private TextView title, count;
    private EditText search;
    private LinearLayout rail;
    private FrameLayout content;
    private Ui.Drift drift;
    private boolean shown;

    private List<Apps.App> all = new ArrayList<>();
    /** First row for each letter currently in the list, in order. */
    private final Map<String, View> firstRowFor = new LinkedHashMap<>();
    private final Map<String, TextView> railFor = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        FrameLayout screen = new FrameLayout(this);
        drift = Ui.backdrop(screen);
        content = new FrameLayout(this);
        screen.addView(content, new FrameLayout.LayoutParams(-1, -1));

        content.addView(Ui.meta(this, Ui.HOUSE), Ui.corner(this, Gravity.TOP | Gravity.START));

        // Title, left. The column spans up to the rail so "All Apps" is never clipped
        // to the width of the shorter line under it.
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        title = Ui.serif(this, 96);
        title.setText("All Apps");
        count = Ui.serifItalic(this, 28);
        left.addView(title);
        left.addView(count, Ui.under(this, title.getTextSize(), 14, 4));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL | Gravity.START);
        lp.leftMargin = Ui.dp(this, 60);
        lp.rightMargin = Ui.dp(this, EDGE + LIST_W + GAP + RAIL_W + 24);
        content.addView(left, lp);

        // Search, above the list.
        search = buildSearch();
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(Ui.dp(this, LIST_W), Ui.dp(this, 52), Gravity.END | Gravity.TOP);
        sp.setMargins(0, Ui.dp(this, 52), Ui.dp(this, EDGE), 0);
        content.addView(search, sp);

        // Letter rail, just left of the list.
        rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        rail.setClipChildren(false);
        rail.setClipToPadding(false);
        FrameLayout.LayoutParams railLp = new FrameLayout.LayoutParams(Ui.dp(this, RAIL_W), -1, Gravity.END);
        railLp.setMargins(0, Ui.dp(this, 124), Ui.dp(this, EDGE + LIST_W + GAP), Ui.dp(this, 24));
        content.addView(rail, railLp);

        list = new PillList(this);
        list.alignTop();
        list.setVerticalFadingEdgeEnabled(true);
        list.setFadingEdgeLength(Ui.dp(this, 48));
        list.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 24));
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(Ui.dp(this, LIST_W), -1, Gravity.END);
        rp.setMargins(0, Ui.dp(this, 116), Ui.dp(this, EDGE), Ui.dp(this, 16));
        content.addView(list, rp);
        setContentView(screen);

        Ui.rise(title, 0, 1f);
        count.setAlpha(0f);

        new Thread(() -> {
            final List<Apps.App> found = Apps.allApps(getApplicationContext());
            runOnUiThread(() -> {
                all = found;
                show("", true);
            });
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.restore(content);
        drift.start();
        if (shown) {
            Ui.rise(title, 0, 1f);
            Ui.rise(count, 100, 0.78f);
            list.enter();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        drift.stop();
    }

    @Override
    public void onBackPressed() {
        // Back clears a search first, then leaves.
        if (search.getText().length() > 0) {
            search.setText("");
            View first = list.first();
            if (first != null) first.requestFocus();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.tide_fade_in, R.anim.tide_fade_out);
    }

    // ---------------------------------------------------------------- list

    /** Rebuilds the list (and rail) for a search query. */
    private void show(String query, boolean firstTime) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Apps.App> starts = new ArrayList<>(), contains = new ArrayList<>();
        for (Apps.App a : all) {
            String label = a.label.toLowerCase(Locale.ROOT);
            if (q.isEmpty() || label.startsWith(q) || label.contains(" " + q)) starts.add(a);
            else if (label.contains(q)) contains.add(a);
        }
        List<Apps.App> shownApps = new ArrayList<>(starts);
        shownApps.addAll(contains);

        list.clear();
        firstRowFor.clear();
        List<View> rows = new ArrayList<>();
        List<String> rowLetters = new ArrayList<>();
        for (final Apps.App a : shownApps) {
            View row = list.add(a.label, false, () -> open(a));
            row.setId(View.generateViewId());
            String letter = letterOf(a.label);
            if (!firstRowFor.containsKey(letter)) firstRowFor.put(letter, row);
            rows.add(row);
            rowLetters.add(letter);
        }
        if (q.isEmpty()) {
            list.divider();
            final Apps.App fire = fireHome();
            View row = list.add(fire.label, true, () -> open(fire));
            row.setId(View.generateViewId());
            rows.add(row);
            rowLetters.add(null);
        }
        buildRail();

        // Left from an app goes to its letter on the rail; Up from the first app, to search.
        for (int i = 0; i < rows.size(); i++) {
            View row = rows.get(i);
            String letter = rowLetters.get(i);
            TextView target = letter != null ? railFor.get(letter) : lastRail();
            if (target != null) row.setNextFocusLeftId(target.getId());
            if (i == 0) row.setNextFocusUpId(search.getId());
        }
        if (!rows.isEmpty()) search.setNextFocusDownId(rows.get(0).getId());

        if (q.isEmpty()) {
            count.setText(all.size() == 1 ? "1 app installed" : all.size() + " apps installed");
        } else {
            count.setText(shownApps.isEmpty() ? "No matches"
                    : shownApps.size() == 1 ? "1 match" : shownApps.size() + " matches");
        }
        list.scrollTo(0, 0);

        if (firstTime) {
            Ui.rise(count, 100, 0.78f);
            list.enter();
            shown = true;
            View first = list.first();
            if (first != null) first.requestFocus();
        }
    }

    private static String letterOf(String label) {
        for (int i = 0; i < label.length(); i++) {
            char ch = Character.toUpperCase(label.charAt(i));
            if (ch >= 'A' && ch <= 'Z') return i == 0 ? String.valueOf(ch) : "#";
            if (!Character.isWhitespace(ch)) return "#";
        }
        return "#";
    }

    private Apps.App fireHome() {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setPackage(Apps.AMAZON_HOME_PKG);
        return new Apps.App(Apps.AMAZON_HOME_PKG, "Fire TV Home", i);
    }

    private void open(final Apps.App a) {
        if (Apps.AMAZON_HOME_PKG.equals(a.pkg)) HomeWatcher.pause(this);
        Ui.launchAway(this, content, () -> {
            if (Apps.launch(this, a.launch)) return true;
            Apps.toast(this, "Couldn't open " + a.label);
            return false;
        });
    }

    // ---------------------------------------------------------------- rail

    private void buildRail() {
        rail.removeAllViews();
        railFor.clear();
        // Letters shrink to fit the rail's height rather than overflowing it.
        int n = Math.max(1, firstRowFor.size());
        int avail = getResources().getDisplayMetrics().heightPixels - Ui.dp(this, 124 + 24 + 8);
        int cell = Math.max(Ui.dp(this, 18), Math.min(Ui.dp(this, 30), avail / n - Ui.dp(this, 2)));
        for (final Map.Entry<String, View> e : firstRowFor.entrySet()) {
            final String letter = e.getKey();
            final TextView t = railLetter(letter);
            if (cell < Ui.dp(this, 26)) t.setTextSize(12);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cell, cell);
            lp.topMargin = lp.bottomMargin = Ui.dp(this, 1);
            rail.addView(t, lp);
            railFor.put(letter, t);

            t.setOnFocusChangeListener((v, has) -> {
                styleRail(t, has);
                if (has) {
                    View row = firstRowFor.get(letter);
                    if (row != null) list.reveal(row);
                }
            });
            t.setOnClickListener(v -> selectLetter(letter));
            t.setOnKeyListener((v, code, ev) -> {
                if (ev.getAction() == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    selectLetter(letter);
                    return true;
                }
                return false;
            });
        }
        // Up from the top letter goes to search; the rail doesn't wrap downward.
        if (rail.getChildCount() > 0) {
            rail.getChildAt(0).setNextFocusUpId(search.getId());
            View last = rail.getChildAt(rail.getChildCount() - 1);
            last.setNextFocusDownId(last.getId());
        }
    }

    private TextView lastRail() {
        TextView last = null;
        for (TextView t : railFor.values()) last = t;
        return last;
    }

    private void selectLetter(String letter) {
        View row = firstRowFor.get(letter);
        if (row != null) row.requestFocus();
    }

    private TextView railLetter(String letter) {
        TextView t = new TextView(this);
        t.setId(View.generateViewId());
        t.setText(letter);
        t.setTypeface(Font.medium(this));
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setFocusable(true);
        t.setClickable(true);
        styleRail(t, false);
        return t;
    }

    private void styleRail(TextView t, boolean focused) {
        if (focused) {
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(PillList.CREAM);
            t.setBackground(dot);
            t.setTextColor(PillList.INK);
            t.animate().scaleX(1.15f).scaleY(1.15f).setDuration(PillList.DURATION).setInterpolator(PillList.EASE).start();
        } else {
            t.setBackground(null);
            t.setTextColor(0x99EFE6D6);
            t.animate().scaleX(1f).scaleY(1f).setDuration(PillList.DURATION).setInterpolator(PillList.EASE).start();
        }
    }

    // ---------------------------------------------------------------- search

    private EditText buildSearch() {
        final EditText e = new EditText(this);
        e.setId(View.generateViewId());
        e.setSingleLine(true);
        e.setHint("Search apps");
        e.setTypeface(Font.regular(this));
        e.setTextSize(19);
        e.setTextColor(PillList.CREAM);
        e.setHintTextColor(0x80EFE6D6);
        e.setIncludeFontPadding(false);
        e.setGravity(Gravity.CENTER_VERTICAL);
        e.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), 0);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        styleSearch(e, false);
        e.setOnFocusChangeListener((v, has) -> styleSearch(e, has));
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { show(s.toString(), false); }
        });
        // Search / Done on the keyboard closes it and moves to the first result.
        e.setOnEditorActionListener((v, action, ev) -> {
            hideKeyboard(e);
            View first = list.first();
            if (first != null) first.requestFocus();
            return true;
        });
        return e;
    }

    private void styleSearch(EditText e, boolean focused) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Ui.dp(this, 26));
        bg.setColor(focused ? 0x33EFE6D6 : 0x1AEFE6D6);
        bg.setStroke(Math.max(1, Ui.dp(this, focused ? 2 : 1)), focused ? PillList.CREAM : 0x33EFE6D6);
        e.setBackground(bg);
    }

    private void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }
}
