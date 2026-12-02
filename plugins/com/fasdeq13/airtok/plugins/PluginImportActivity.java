package com.fasdeq13.airtok.plugins;

import com.fasdeq13.airtok.core.Prefs;
import com.fasdeq13.airtok.ui.SettingsActivity;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.fasdeq13.airtok.ui.M3Theme;

import java.io.InputStream;

public final class PluginImportActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        M3Theme theme = M3Theme.of(this);

        Intent intent = getIntent();
        Uri uri = intent != null ? intent.getData() : null;
        if (uri == null) {
            finish();
            return;
        }

        PluginManager.PluginInfo preview = null;
        String err = null;
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is != null) preview = PluginManager.inspectStream(is);
            else err = "Не удалось открыть файл";
        } catch (Throwable t) {
            err = t.getMessage();
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.argb(180, 0, 0, 0));
        int p = M3Theme.dp(this, 24);
        root.setPadding(p, p, p, p);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(M3Theme.rounded(theme.surfaceContainer, M3Theme.dp(this, 28)));
        card.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText(preview != null ? preview.name : "Плагин AirTok");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(title);

        TextView meta = new TextView(this);
        meta.setText(preview != null
                ? ("v" + preview.version + " · " + preview.author + (preview.description.isEmpty() ? "" : "\n\n" + preview.description))
                : (err != null ? err : "Ошибка чтения плагина"));
        meta.setTextColor(theme.onSurfaceVariant);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = M3Theme.dp(this, 10);
        mlp.bottomMargin = M3Theme.dp(this, 20);
        card.addView(meta, mlp);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setGravity(Gravity.END);

        TextView cancel = new TextView(this);
        cancel.setText("Отмена");
        cancel.setTextColor(theme.onSurfaceVariant);
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        cancel.setPadding(M3Theme.dp(this, 16), M3Theme.dp(this, 10),
                M3Theme.dp(this, 16), M3Theme.dp(this, 10));
        cancel.setOnClickListener(v -> finish());
        btns.addView(cancel);

        if (preview != null) {
            TextView add = new TextView(this);
            add.setText("Добавить");
            add.setTextColor(theme.onPrimary);
            add.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            add.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            add.setBackground(M3Theme.ripple(theme.primary, theme.onPrimary, M3Theme.dp(this, 20)));
            add.setPadding(M3Theme.dp(this, 20), M3Theme.dp(this, 10),
                    M3Theme.dp(this, 20), M3Theme.dp(this, 10));
            add.setOnClickListener(v -> {
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    if (is != null) {
                        PluginManager.installFromStream(this, is);
                        Toast.makeText(this, "Плагин добавлен", Toast.LENGTH_SHORT).show();
                    }
                } catch (Throwable t) {
                    Toast.makeText(this, "Ошибка: " + t.getMessage(), Toast.LENGTH_LONG).show();
                }
                Intent openSettings = new Intent(this, SettingsActivity.class);
                openSettings.putExtra("tab", 2);
                startActivity(openSettings);
                finish();
            });
            btns.addView(add);
        }

        card.addView(btns);
        root.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }
}
