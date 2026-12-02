package com.fasdeq13.airtok.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.fasdeq13.airtok.core.Prefs;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class FontPickerDialog {

    public interface Callback {
        void onPickCustomFile();
        void onFontChanged();
    }

    private static final class FontItem {
        final String label;
        final String mode;
        final String value;
        final Typeface preview;

        FontItem(String label, String mode, String value, Typeface preview) {
            this.label = label;
            this.mode = mode;
            this.value = value;
            this.preview = preview;
        }
    }

    private FontPickerDialog() {}

    public static void showAddMenu(Context ctx, M3Theme theme, Callback cb) {
        Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(ctx, 28)));
        int pad = M3Theme.dp(ctx, 20);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(ctx);
        title.setText("Шрифт");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = M3Theme.dp(ctx, 14);
        root.addView(title, tlp);

        root.addView(buildChoiceBtn(ctx, theme, "Свой (.ttf / .otf)", v -> {
            dialog.dismiss();
            if (cb != null) cb.onPickCustomFile();
        }));

        View gap = new View(ctx);
        root.addView(gap, new LinearLayout.LayoutParams(1, M3Theme.dp(ctx, 10)));

        root.addView(buildChoiceBtn(ctx, theme, "Из системы", v -> {
            dialog.dismiss();
            showSystemFonts(ctx, theme, cb);
        }));

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.86f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private static View buildChoiceBtn(Context ctx, M3Theme theme, String text, View.OnClickListener click) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(theme.onSurface);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setBackground(M3Theme.ripple(theme.surfaceContainerHigh, theme.primary, M3Theme.dp(ctx, 18)));
        int pH = M3Theme.dp(ctx, 18);
        int pV = M3Theme.dp(ctx, 16);
        tv.setPadding(pH, pV, pH, pV);
        tv.setOnClickListener(click);
        return tv;
    }

    private static void showSystemFonts(Context ctx, M3Theme theme, Callback cb) {
        List<FontItem> items = new ArrayList<>();
        items.add(new FontItem("По умолчанию (TikTok)", "default", "", Typeface.DEFAULT));
        items.add(new FontItem("Roboto", "system", "sans-serif", Typeface.create("sans-serif", Typeface.NORMAL)));
        items.add(new FontItem("Roboto Medium", "system", "sans-serif-medium", Typeface.create("sans-serif-medium", Typeface.NORMAL)));
        items.add(new FontItem("Roboto Light", "system", "sans-serif-light", Typeface.create("sans-serif-light", Typeface.NORMAL)));
        items.add(new FontItem("Roboto Condensed", "system", "sans-serif-condensed", Typeface.create("sans-serif-condensed", Typeface.NORMAL)));
        items.add(new FontItem("Serif", "system", "serif", Typeface.SERIF));
        items.add(new FontItem("Monospace", "system", "monospace", Typeface.MONOSPACE));

        File sysDir = new File("/system/fonts");
        File[] files = sysDir.listFiles((dir, name) ->
                name.endsWith(".ttf") || name.endsWith(".otf"));
        if (files != null) {
            Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (File f : files) {
                String n = f.getName();
                if (n.contains("Emoji") || n.contains("Color")) continue;
                try {
                    Typeface tf = Typeface.createFromFile(f);
                    String clean = n.replace(".ttf", "").replace(".otf", "");
                    items.add(new FontItem(clean, "system", f.getAbsolutePath(), tf));
                } catch (Throwable ignored) {}
            }
        }

        Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(ctx, 28)));
        int pad = M3Theme.dp(ctx, 20);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(ctx);
        title.setText("Системные шрифты");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = M3Theme.dp(ctx, 12);
        root.addView(title, tlp);

        EditText search = new EditText(ctx);
        search.setHint("Поиск шрифта...");
        search.setHintTextColor(theme.onSurfaceVariant);
        search.setTextColor(theme.onSurface);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        search.setSingleLine(true);
        search.setBackground(M3Theme.rounded(theme.surfaceContainerHighest, M3Theme.dp(ctx, 22)));
        search.setPadding(M3Theme.dp(ctx, 16), M3Theme.dp(ctx, 11),
                M3Theme.dp(ctx, 16), M3Theme.dp(ctx, 11));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = M3Theme.dp(ctx, 12);
        root.addView(search, slp);

        final List<FontItem> filtered = new ArrayList<>(items);

        ListView list = new ListView(ctx);
        list.setDivider(null);
        list.setDividerHeight(M3Theme.dp(ctx, 6));
        list.setVerticalScrollBarEnabled(false);

        String curVal = Prefs.getFontValue();
        String curMode = Prefs.getFontMode();

        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public FontItem getItem(int pos) { return filtered.get(pos); }
            @Override public long getItemId(int pos) { return pos; }

            @Override
            public View getView(int pos, View convertView, ViewGroup parent) {
                FontItem it = filtered.get(pos);
                boolean sel = it.mode.equals(curMode) && it.value.equals(curVal);

                TextView tv = new TextView(ctx);
                tv.setText(it.label);
                tv.setTypeface(it.preview);
                tv.setTextColor(sel ? theme.onSecondaryContainer : theme.onSurface);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                tv.setGravity(Gravity.CENTER_VERTICAL);
                tv.setBackground(M3Theme.ripple(
                        sel ? theme.secondaryContainer : theme.surfaceContainerHigh,
                        theme.primary, M3Theme.dp(ctx, 16)));
                int pH = M3Theme.dp(ctx, 16);
                int pV = M3Theme.dp(ctx, 14);
                tv.setPadding(pH, pV, pH, pV);
                tv.setOnClickListener(v -> {
                    Prefs.setFont(it.mode, it.value);
                    dialog.dismiss();
                    if (cb != null) cb.onFontChanged();
                });
                return tv;
            }
        };
        list.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                filtered.clear();
                for (FontItem it : items) {
                    if (q.isEmpty() || it.label.toLowerCase(Locale.ROOT).contains(q)) {
                        filtered.add(it);
                    }
                }
                adapter.notifyDataSetChanged();
            }
        });

        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, M3Theme.dp(ctx, 400)));

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.90f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }
}
