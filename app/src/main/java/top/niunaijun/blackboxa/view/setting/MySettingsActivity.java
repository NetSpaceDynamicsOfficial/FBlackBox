package top.niunaijun.blackboxa.view.setting;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackboxa.app.AppManager;
import top.niunaijun.blackboxa.view.fake.FakeManagerActivity;
import top.niunaijun.blackboxa.view.gms.GmsManagerActivity;
import top.niunaijun.blackboxa.view.xp.XpActivity;

/**
 * Programmatic, single-file Engine Settings screen.
 * Dark slate theme: #0F172A bg, #1E293B cards, #334155 borders,
 * #F8FAFC primary text, #94A3B8 secondary text, #38BDF8 accent.
 */
public class MySettingsActivity extends AppCompatActivity {

    private static final int COLOR_BG     = 0xFF0F172A;
    private static final int COLOR_CARD   = 0xFF1E293B;
    private static final int COLOR_BORDER = 0xFF334155;
    private static final int COLOR_TEXT   = 0xFFF8FAFC;
    private static final int COLOR_MUTED  = 0xFF94A3B8;
    private static final int COLOR_ACCENT = 0xFF38BDF8;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                getWindow().setStatusBarColor(COLOR_BG);
                getWindow().setNavigationBarColor(COLOR_BG);
            }
        } catch (Throwable ignored) {}

        // Hide default action bar if the theme provides one.
        try {
            if (getSupportActionBar() != null) {
                getSupportActionBar().hide();
            }
        } catch (Throwable ignored) {}

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);

        root.addView(buildHeader());

        ScrollView scrollView = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(4), dp(16), dp(24));

        // ================= VIRTUAL ENGINE =================
        content.addView(buildSectionHeader("VIRTUAL ENGINE"));

        content.addView(buildSwitchCard(
                "Hide Root",
                "Prevent sandboxed apps from detecting root",
                safeHideRoot(),
                new OnToggle() {
                    @Override
                    public void onToggle(boolean checked) {
                        AppManager.getMBlackBoxLoader().invalidHideRoot(checked);
                    }
                }));

        content.addView(buildSwitchCard(
                "Hide Xposed",
                "Conceal Xposed framework from sandboxed apps",
                safeHideXposed(),
                new OnToggle() {
                    @Override
                    public void onToggle(boolean checked) {
                        AppManager.getMBlackBoxLoader().invalidHideXposed(checked);
                    }
                }));

        content.addView(buildSwitchCard(
                "Enable Xposed",
                "Allow Xposed modules to hook into sandboxed apps",
                safeXPEnabled(),
                new OnToggle() {
                    @Override
                    public void onToggle(boolean checked) {
                        BlackBoxCore.get().setXPEnable(checked);
                    }
                }));

        content.addView(buildSwitchCard(
                "Daemon Service",
                "Keep sandbox processes alive in the background",
                safeDaemonEnabled(),
                new OnToggle() {
                    @Override
                    public void onToggle(boolean checked) {
                        AppManager.getMBlackBoxLoader().invalidDaemonEnable(checked);
                    }
                }));

        content.addView(buildSwitchCard(
                "Enable Frida",
                "Enable Frida instrumentation for sandboxed apps",
                safeFridaEnabled(),
                new OnToggle() {
                    @Override
                    public void onToggle(boolean checked) {
                        AppManager.getMBlackBoxLoader().invalidFridaEnable(checked);
                    }
                }));

        // ================= MODULES & SERVICES =================
        content.addView(buildSectionHeader("MODULES & SERVICES"));

        content.addView(buildActionCard(
                "\uD83E\uDDE9",
                "Xposed Modules",
                "Manage and configure installed Xposed modules",
                new Runnable() {
                    @Override
                    public void run() {
                        try {
                            startActivity(new Intent(
                                    MySettingsActivity.this, XpActivity.class));
                        } catch (Throwable t) {
                            toast("Failed to open Xposed Modules");
                        }
                    }
                }));

        content.addView(buildActionCard(
                "\uD83D\uDCE1",
                "GMS Manager",
                "Configure Google Mobile Services in sandbox",
                new Runnable() {
                    @Override
                    public void run() {
                        boolean supported = false;
                        try {
                            supported = BlackBoxCore.get().isSupportGms();
                        } catch (Throwable ignored) {}
                        if (!supported) {
                            toast("GMS is not supported in this build");
                            return;
                        }
                        try {
                            startActivity(new Intent(
                                    MySettingsActivity.this,
                                    GmsManagerActivity.class));
                        } catch (Throwable t) {
                            toast("Failed to open GMS Manager");
                        }
                    }
                }));

        content.addView(buildActionCard(
                "\uD83D\uDCCD",
                "Fake Location",
                "Spoof GPS coordinates inside sandbox",
                new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Intent intent = new Intent(
                                    MySettingsActivity.this, FakeManagerActivity.class);
                            intent.putExtra("userID", 0);
                            startActivity(intent);
                        } catch (Throwable t) {
                            toast("Failed to open Fake Location");
                        }
                    }
                }));

        content.addView(buildActionCard(
                "\u2699",
                "Default Settings",
                "Open the original FBlackBox settings screen",
                new Runnable() {
                    @Override
                    public void run() {
                        try {
                            startActivity(new Intent(
                                    MySettingsActivity.this, SettingActivity.class));
                        } catch (Throwable t) {
                            toast("Failed to open Settings");
                        }
                    }
                }));

        scrollView.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
    }

    // ------------------------------------------------------------------
    // Safe boolean readers (guard against null / uninitialized state)
    // ------------------------------------------------------------------

    private boolean safeHideRoot() {
        try {
            Boolean b = AppManager.getMBlackBoxLoader().hideRoot();
            return b != null && b;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean safeHideXposed() {
        try {
            Boolean b = AppManager.getMBlackBoxLoader().hideXposed();
            return b != null && b;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean safeXPEnabled() {
        try {
            Boolean b = BlackBoxCore.get().isXPEnable();
            return b != null && b;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean safeDaemonEnabled() {
        try {
            Boolean b = AppManager.getMBlackBoxLoader().daemonEnable();
            return b != null && b;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean safeFridaEnabled() {
        try {
            Boolean b = AppManager.getMBlackBoxLoader().fridaEnable();
            return b != null && b;
        } catch (Throwable t) {
            return false;
        }
    }

    // ------------------------------------------------------------------
    // UI builders
    // ------------------------------------------------------------------

    private interface OnToggle {
        void onToggle(boolean checked);
    }

    private LinearLayout buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(6), dp(10), dp(16), dp(10));
        header.setBackgroundColor(COLOR_BG);

        TextView back = new TextView(this);
        back.setText("\u2190"); // ←
        back.setTextSize(22);
        back.setTextColor(COLOR_TEXT);
        back.setPadding(dp(14), dp(8), dp(14), dp(8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        header.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("Engine Settings");
        title.setTextColor(COLOR_TEXT);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dp(6);
        header.addView(title, titleLp);

        return header;
    }

    private TextView buildSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_ACCENT);
        tv.setTextSize(11);
        tv.setTypeface(null, Typeface.BOLD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            tv.setLetterSpacing(0.12f);
        }
        tv.setPadding(dp(4), dp(18), dp(4), dp(8));
        return tv;
    }

    private View buildSwitchCard(String title, String subtitle,
                                 boolean initial, final OnToggle onToggle) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(buildCardBackground());
        card.setPadding(dp(16), dp(14), dp(12), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        card.addView(textCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(COLOR_TEXT);
        titleView.setTextSize(15);
        titleView.setTypeface(null, Typeface.BOLD);
        textCol.addView(titleView);

        TextView subView = new TextView(this);
        subView.setText(subtitle);
        subView.setTextColor(COLOR_MUTED);
        subView.setTextSize(12);
        subView.setPadding(0, dp(2), 0, 0);
        textCol.addView(subView);

        SwitchCompat sw = new SwitchCompat(this);
        sw.setChecked(initial);
        applySwitchTint(sw);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                try {
                    onToggle.onToggle(isChecked);
                    toast(title + (isChecked ? " enabled" : " disabled"));
                } catch (Throwable t) {
                    toast("Failed to update " + title);
                }
            }
        });
        card.addView(sw, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        return card;
    }

    private void applySwitchTint(SwitchCompat sw) {
        try {
            int[][] states = new int[][]{
                    new int[]{android.R.attr.state_checked},
                    new int[]{}
            };
            int[] thumb = new int[]{COLOR_ACCENT, COLOR_MUTED};
            int[] track = new int[]{COLOR_ACCENT, COLOR_BORDER};
            sw.setThumbTintList(new ColorStateList(states, thumb));
            sw.setTrackTintList(new ColorStateList(states, track));
        } catch (Throwable ignored) {}
    }

    private View buildActionCard(String emoji, String title, String subtitle,
                                 final Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(buildCardBackground());
        card.setPadding(dp(16), dp(14), dp(12), dp(14));
        card.setClickable(true);
        card.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);

        TextView icon = new TextView(this);
        icon.setText(emoji);
        icon.setTextSize(22);
        icon.setGravity(Gravity.CENTER);
        card.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(12);
        card.addView(textCol, textLp);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(COLOR_TEXT);
        titleView.setTextSize(15);
        titleView.setTypeface(null, Typeface.BOLD);
        textCol.addView(titleView);

        TextView subView = new TextView(this);
        subView.setText(subtitle);
        subView.setTextColor(COLOR_MUTED);
        subView.setTextSize(12);
        subView.setPadding(0, dp(2), 0, 0);
        textCol.addView(subView);

        TextView chevron = new TextView(this);
        chevron.setText("\u203A"); // ›
        chevron.setTextColor(COLOR_MUTED);
        chevron.setTextSize(22);
        card.addView(chevron, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });

        return card;
    }

    private GradientDrawable buildCardBackground() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(COLOR_CARD);
        d.setCornerRadius(dp(12));
        d.setStroke(dp(1), COLOR_BORDER);
        return d;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
