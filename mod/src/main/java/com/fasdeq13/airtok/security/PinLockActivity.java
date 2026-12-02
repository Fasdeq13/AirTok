package com.fasdeq13.airtok.security;

import com.fasdeq13.airtok.core.Prefs;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.AlphaAnimation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.ScaleAnimation;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.fasdeq13.airtok.ui.M3Theme;
import com.fasdeq13.airtok.ui.SvgIcon;

import java.util.Locale;

public final class PinLockActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private M3Theme theme;
    private final StringBuilder entered = new StringBuilder(4);
    private final View[] dots = new View[4];
    private LinearLayout pinCard;
    private LinearLayout lockoutScreen;
    private TextView lockoutTimerTv;
    private TextView subtitle;
    private View bioBtn;
    private boolean setupMode = false;
    private String firstPin = null;
    private CancellationSignal bioCancel;

    private final Runnable tickLockout = new Runnable() {
        @Override
        public void run() {
            updateLockoutState();
            if (LockManager.isLockedOut()) {
                handler.postDelayed(this, 500L);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        theme = M3Theme.of(this);
        setupMode = getIntent() != null && getIntent().getBooleanExtra("setup", false);
        if (!setupMode) LockManager.muteAudio(this);

        Window w = getWindow();
        if (w != null) {
            w.setStatusBarColor(theme.background);
            w.setNavigationBarColor(theme.background);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(theme.background);
        root.setFitsSystemWindows(true);

        pinCard = new LinearLayout(this);
        pinCard.setOrientation(LinearLayout.VERTICAL);
        pinCard.setGravity(Gravity.CENTER);
        int pad = M3Theme.dp(this, 24);
        pinCard.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText(setupMode ? "Новый пароль" : "AirTok");
        title.setTextColor(theme.onSurface);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setGravity(Gravity.CENTER);
        pinCard.addView(title);

        subtitle = new TextView(this);
        subtitle.setText(setupMode ? "Введите 4 цифры" : "Введите код-пароль");
        subtitle.setTextColor(theme.onSurfaceVariant);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = M3Theme.dp(this, 6);
        slp.bottomMargin = M3Theme.dp(this, 28);
        pinCard.addView(subtitle, slp);

        LinearLayout dotsRow = new LinearLayout(this);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            View dot = new View(this) {
                private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

                @Override
                protected void onDraw(Canvas canvas) {
                    float w1 = getWidth(), h1 = getHeight();
                    float cx = w1 / 2f, cy = h1 / 2f;
                    if (idx < entered.length()) {
                        p.setStyle(Paint.Style.FILL);
                        p.setColor(theme.primary);
                        canvas.drawCircle(cx, cy, Math.min(w1, h1) * 0.42f, p);
                    } else {
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth(M3Theme.dp(getContext(), 2));
                        p.setColor(theme.outline);
                        canvas.drawCircle(cx, cy, Math.min(w1, h1) * 0.36f, p);
                    }
                }
            };
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    M3Theme.dp(this, 24), M3Theme.dp(this, 24));
            dlp.setMargins(M3Theme.dp(this, 10), 0, M3Theme.dp(this, 10), 0);
            dots[i] = dot;
            dotsRow.addView(dot, dlp);
        }
        LinearLayout.LayoutParams drlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drlp.bottomMargin = M3Theme.dp(this, 36);
        pinCard.addView(dotsRow, drlp);

        String[][] keys = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {(!setupMode && Prefs.isBiometricEnabled() && Build.VERSION.SDK_INT >= 28) ? "BIO" : "", "0", "DEL"}
        };
        for (String[] rowKeys : keys) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            for (String k : rowKeys) {
                View kv = buildKey(k);
                if ("BIO".equals(k)) bioBtn = kv;
                row.addView(kv);
            }
            pinCard.addView(row);
        }

        AnimationSet anim = new AnimationSet(true);
        anim.setDuration(240L);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addAnimation(new AlphaAnimation(0f, 1f));
        anim.addAnimation(new ScaleAnimation(0.93f, 1f, 0.93f, 1f,
                ScaleAnimation.RELATIVE_TO_SELF, 0.5f,
                ScaleAnimation.RELATIVE_TO_SELF, 0.5f));
        pinCard.startAnimation(anim);

        root.addView(pinCard, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        lockoutScreen = buildLockoutScreen();
        lockoutScreen.setVisibility(View.GONE);
        root.addView(lockoutScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        updateLockoutState();
        if (!setupMode && !LockManager.isLockedOut() && Prefs.isBiometricEnabled() && Build.VERSION.SDK_INT >= 28) {
            root.post(this::triggerBiometric);
        }
        if (!setupMode && LockManager.isLockedOut()) {
            handler.postDelayed(tickLockout, 500L);
        }
    }

    private LinearLayout buildLockoutScreen() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(theme.background);
        int p = M3Theme.dp(this, 28);
        box.setPadding(p, p, p, p);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(M3Theme.rounded(0x28FF5252, M3Theme.dp(this, 28)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(SvgIcon.of(this, SvgIcon.LOCK, 0xFFFF6E6E));
        badge.addView(iv, new FrameLayout.LayoutParams(
                M3Theme.dp(this, 40), M3Theme.dp(this, 40), Gravity.CENTER));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                M3Theme.dp(this, 84), M3Theme.dp(this, 84));
        blp.bottomMargin = M3Theme.dp(this, 22);
        box.addView(badge, blp);

        TextView head = new TextView(this);
        head.setText("AirTok заблокирован");
        head.setTextColor(theme.onSurface);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        head.setGravity(Gravity.CENTER);
        box.addView(head);

        lockoutTimerTv = new TextView(this);
        lockoutTimerTv.setTextColor(0xFFFF6E6E);
        lockoutTimerTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        lockoutTimerTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        lockoutTimerTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = M3Theme.dp(this, 10);
        box.addView(lockoutTimerTv, tlp);

        TextView hint = new TextView(this);
        hint.setText("Слишком много неверных попыток.\nОтпечаток пальца временно недоступен.");
        hint.setTextColor(theme.onSurfaceVariant);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = M3Theme.dp(this, 10);
        box.addView(hint, hlp);

        return box;
    }

    private void updateLockoutState() {
        if (setupMode) {
            lockoutScreen.setVisibility(View.GONE);
            pinCard.setVisibility(View.VISIBLE);
            return;
        }
        long leftMs = LockManager.remainingLockMs();
        if (leftMs > 0L) {
            if (bioCancel != null) {
                try { bioCancel.cancel(); } catch (Throwable ignored) {}
                bioCancel = null;
            }
            pinCard.setVisibility(View.GONE);
            lockoutScreen.setVisibility(View.VISIBLE);
            if (bioBtn != null) bioBtn.setVisibility(View.INVISIBLE);
            long totalSec = (leftMs + 999L) / 1000L;
            long min = totalSec / 60L;
            long sec = totalSec % 60L;
            if (min > 0L) {
                lockoutTimerTv.setText(String.format(Locale.ROOT, "Повторите через %d мин %02d сек", min, sec));
            } else {
                lockoutTimerTv.setText(String.format(Locale.ROOT, "Повторите через %d сек", sec));
            }
        } else {
            lockoutScreen.setVisibility(View.GONE);
            pinCard.setVisibility(View.VISIBLE);
            if (bioBtn != null) {
                bioBtn.setVisibility(Prefs.isBiometricEnabled() && Build.VERSION.SDK_INT >= 28
                        ? View.VISIBLE : View.INVISIBLE);
            }
        }
    }

    private View buildKey(String key) {
        int size = M3Theme.dp(this, 72);
        FrameLayout btn = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMargins(M3Theme.dp(this, 10), M3Theme.dp(this, 8),
                M3Theme.dp(this, 10), M3Theme.dp(this, 8));
        btn.setLayoutParams(lp);
        if (key.isEmpty()) return btn;

        boolean isDigit = key.length() == 1 && Character.isDigit(key.charAt(0));
        btn.setBackground(isDigit
                ? M3Theme.glassOrRipple(this, theme.surfaceContainer, theme.primary, size / 2f / getResources().getDisplayMetrics().density)
                : M3Theme.ripple(Color.TRANSPARENT, theme.primary, size / 2f));

        if ("BIO".equals(key)) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(SvgIcon.of(this, SvgIcon.FINGERPRINT, theme.primary));
            btn.addView(iv, new FrameLayout.LayoutParams(
                    M3Theme.dp(this, 30), M3Theme.dp(this, 30), Gravity.CENTER));
        } else {
            TextView tv = new TextView(this);
            tv.setText("DEL".equals(key) ? "⌫" : key);
            tv.setTextColor(isDigit ? theme.onSurface : theme.primary);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isDigit ? 24 : 22);
            tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tv.setGravity(Gravity.CENTER);
            btn.addView(tv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        btn.setOnClickListener(v -> onKeyTap(key));
        return btn;
    }

    private void onKeyTap(String key) {
        if (!setupMode && LockManager.isLockedOut()) {
            updateLockoutState();
            return;
        }
        if ("DEL".equals(key)) {
            if (entered.length() > 0) {
                entered.deleteCharAt(entered.length() - 1);
                dots[entered.length()].invalidate();
            }
            return;
        }
        if ("BIO".equals(key)) {
            if (!LockManager.isLockedOut()) triggerBiometric();
            return;
        }
        if (entered.length() >= 4) return;
        int pos = entered.length();
        entered.append(key);
        dots[pos].invalidate();

        AnimatorSet pop = new AnimatorSet();
        pop.playTogether(
                ObjectAnimator.ofFloat(dots[pos], View.SCALE_X, 0.7f, 1.15f, 1f),
                ObjectAnimator.ofFloat(dots[pos], View.SCALE_Y, 0.7f, 1.15f, 1f)
        );
        pop.setDuration(200L);
        pop.setInterpolator(new OvershootInterpolator());
        pop.start();

        if (entered.length() == 4) {
            dots[pos].postDelayed(this::handleComplete, 140L);
        }
    }

    private void handleComplete() {
        String code = entered.toString();
        if (setupMode) {
            if (firstPin == null) {
                firstPin = code;
                entered.setLength(0);
                for (View d : dots) d.invalidate();
                subtitle.setText("Повторите пароль");
            } else if (firstPin.equals(code)) {
                Prefs.setPinCode(code);
                Prefs.setPinLockEnabled(true);
                LockManager.unlock(this);
                setResult(RESULT_OK);
                finish();
            } else {
                firstPin = null;
                entered.setLength(0);
                for (View d : dots) d.invalidate();
                subtitle.setText("Не совпало. Введите 4 цифры");
            }
        } else {
            if (LockManager.isLockedOut()) {
                updateLockoutState();
                return;
            }
            if (code.equals(Prefs.getPinCode())) {
                LockManager.unlock(this);
                finish();
            } else {
                entered.setLength(0);
                for (View d : dots) d.invalidate();
                long lockMs = LockManager.recordFailure();
                if (lockMs > 0L) {
                    updateLockoutState();
                    handler.removeCallbacks(tickLockout);
                    handler.postDelayed(tickLockout, 500L);
                } else {
                    int fails = Prefs.getPinFailCount();
                    subtitle.setText("Неверный пароль (" + fails + "/3)");
                }
            }
        }
    }

    private void triggerBiometric() {
        if (Build.VERSION.SDK_INT < 28 || setupMode || LockManager.isLockedOut()) return;
        try {
            bioCancel = new CancellationSignal();
            BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                    .setTitle("Вход в AirTok")
                    .setNegativeButton("Пароль", getMainExecutor(), (d, w) -> {})
                    .build();
            prompt.authenticate(bioCancel, getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                            if (LockManager.isLockedOut()) {
                                updateLockoutState();
                                return;
                            }
                            LockManager.unlock(PinLockActivity.this);
                            finish();
                        }
                    });
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tickLockout);
        if (bioCancel != null) {
            try { bioCancel.cancel(); } catch (Throwable ignored) {}
        }
        if (!setupMode && LockManager.isUnlocked()) {
            LockManager.restoreAudio(this);
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (setupMode) super.onBackPressed();
        else moveTaskToBack(true);
    }
}
