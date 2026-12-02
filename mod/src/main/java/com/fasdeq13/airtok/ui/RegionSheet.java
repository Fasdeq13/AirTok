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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.fasdeq13.airtok.core.Prefs;
import com.fasdeq13.airtok.hooks.RegionData;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RegionSheet {

    public interface OnRegionSelected {
        void onSelected(RegionData.Region region);
    }

    private RegionSheet() {}

    public static void show(Context ctx, M3Theme theme, OnRegionSelected callback) {
        Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(ctx, 28)));
        int pad = M3Theme.dp(ctx, 20);
        root.setPadding(pad, pad, pad, pad);

        View handle = new View(ctx);
        handle.setBackground(M3Theme.rounded(theme.outlineVariant, M3Theme.dp(ctx, 2)));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                M3Theme.dp(ctx, 36), M3Theme.dp(ctx, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = M3Theme.dp(ctx, 16);
        root.addView(handle, hlp);

        TextView title = new TextView(ctx);
        title.setText("Регион");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = M3Theme.dp(ctx, 12);
        root.addView(title, tlp);

        EditText search = new EditText(ctx);
        search.setHint("Поиск страны...");
        search.setHintTextColor(theme.onSurfaceVariant);
        search.setTextColor(theme.onSurface);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        search.setSingleLine(true);
        search.setBackground(M3Theme.rounded(theme.surfaceContainerHighest, M3Theme.dp(ctx, 24)));
        int spH = M3Theme.dp(ctx, 16);
        int spV = M3Theme.dp(ctx, 12);
        search.setPadding(spH, spV, spH, spV);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = M3Theme.dp(ctx, 12);
        root.addView(search, slp);

        List<RegionData.Region> filtered = new ArrayList<>();
        for (RegionData.Region r : RegionData.ALL) filtered.add(r);
        String currentIso = Prefs.getRegionIso();

        ListView list = new ListView(ctx);
        list.setDivider(null);
        list.setDividerHeight(M3Theme.dp(ctx, 6));
        list.setVerticalScrollBarEnabled(false);

        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public RegionData.Region getItem(int pos) { return filtered.get(pos); }
            @Override public long getItemId(int pos) { return pos; }

            @Override
            public View getView(int pos, View convertView, ViewGroup parent) {
                RegionData.Region r = filtered.get(pos);
                boolean selected = r.iso.equals(currentIso);

                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                int bg = selected ? theme.secondaryContainer : theme.surfaceContainerHigh;
                row.setBackground(M3Theme.ripple(bg, theme.primary, M3Theme.dp(ctx, 16)));
                int rpH = M3Theme.dp(ctx, 14);
                int rpV = M3Theme.dp(ctx, 12);
                row.setPadding(rpH, rpV, rpH, rpV);

                ImageView flag = new ImageView(ctx);
                flag.setImageDrawable(FlagDrawable.rounded(ctx, r.iso, 5));
                LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                        M3Theme.dp(ctx, 34), M3Theme.dp(ctx, 22));
                flp.rightMargin = M3Theme.dp(ctx, 14);
                row.addView(flag, flp);

                TextView name = new TextView(ctx);
                name.setText(r.nameRu);
                name.setTextColor(selected ? theme.onSecondaryContainer : theme.onSurface);
                name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                name.setTypeface(Typeface.create(
                        selected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                row.addView(name, nlp);

                if (selected) {
                    TextView dot = new TextView(ctx);
                    dot.setText("●");
                    dot.setTextColor(theme.primary);
                    dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    row.addView(dot);
                }

                row.setOnClickListener(v -> {
                    Prefs.setRegionIso(r.iso);
                    dialog.dismiss();
                    if (callback != null) callback.onSelected(r);
                });
                return row;
            }
        };
        list.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                filtered.clear();
                for (RegionData.Region r : RegionData.ALL) {
                    if (q.isEmpty()
                            || r.nameRu.toLowerCase(Locale.ROOT).contains(q)
                            || r.iso.contains(q)) {
                        filtered.add(r);
                    }
                }
                adapter.notifyDataSetChanged();
            }
        });

        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, M3Theme.dp(ctx, 420));
        root.addView(list, llp);

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.92f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }
}
