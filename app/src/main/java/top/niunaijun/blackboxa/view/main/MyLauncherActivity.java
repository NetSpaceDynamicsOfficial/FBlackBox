package top.niunaijun.blackboxa.view.main;

import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.utils.AbiUtils;
import top.niunaijun.blackboxa.view.setting.SettingActivity;

/**
 * Single-file launcher / manager UI for FBlackBox.
 * - Dark dashboard listing all cloned apps
 * - Top-left menu: browse & clone installed apps (searchable, scrollable)
 * - Top-right menu: open SettingActivity
 * - Launch overlay with progress while sandbox boots
 * - Long-press card: Launch / Stop / Clear / Uninstall
 * - Persisted app list & last-launch timestamps in SharedPreferences
 */
public class MyLauncherActivity extends AppCompatActivity {

    private static final int USER_ID = 0;

    private static final String PREFS_NAME = "blackbox_launcher_prefs_v1";
    private static final String KEY_CLONED_APPS = "cloned_apps";
    private static final String KEY_LAST_LAUNCH_PREFIX = "last_launch_";

    // Palette (dark dashboard)
    private static final int COLOR_BG            = 0xFF0F172A;
    private static final int COLOR_CARD          = 0xFF1E293B;
    private static final int COLOR_ACCENT        = 0xFF3B82F6;
    private static final int COLOR_TEXT          = 0xFFE2E8F0;
    private static final int COLOR_MUTED         = 0xFF94A3B8;
    private static final int COLOR_SUCCESS       = 0xFF10B981;
    private static final int COLOR_SUCCESS_BG    = 0xFF064E3B;
    private static final int COLOR_ADD_BG        = 0xFF1E3A8A;

    private LinearLayout rootLayout;
    private LinearLayout headerBar;
    private FrameLayout contentContainer;
    private LinearLayout homeGrid;
    private LinearLayout emptyState;

    private SharedPreferences prefs;
    private final List<ApplicationInfo> clonedApps = new ArrayList<>();
    private final Map<String, Long> launchTimestamps = new HashMap<>();

    private boolean isLaunching = false;

    // ============================================================
    // LIFECYCLE
    // ============================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                getWindow().setStatusBarColor(COLOR_BG);
                getWindow().setNavigationBarColor(COLOR_BG);
            }
        } catch (Throwable ignored) {}
        buildUi();
        refreshHome();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshHome();
    }

    // ============================================================
    // UI CONSTRUCTION (programmatic, no XML)
    // ============================================================

    private void buildUi() {
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(COLOR_BG);

        headerBar = buildHeader();
        rootLayout.addView(headerBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        contentContainer = new FrameLayout(this);
        rootLayout.addView(contentContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scrollView = new ScrollView(this);
        scrollView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        homeGrid = new LinearLayout(this);
        homeGrid.setOrientation(LinearLayout.VERTICAL);
        homeGrid.setPadding(dp(14), dp(14), dp(14), dp(14));
        scrollView.addView(homeGrid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        contentContainer.addView(scrollView);

        emptyState = buildEmptyState();
        contentContainer.addView(emptyState, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootLayout);
    }

    private LinearLayout buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setBackgroundColor(COLOR_BG);
        header.setPadding(dp(6), dp(10), dp(6), dp(10));
        header.setGravity(Gravity.CENTER_VERTICAL);

        // Top-left: Menu button
        TextView menuBtn = new TextView(this);
        menuBtn.setText("\u2630"); // ☰
        menuBtn.setTextSize(24);
        menuBtn.setTextColor(COLOR_TEXT);
        menuBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        menuBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openInstalledAppsDialog();
            }
        });
        header.addView(menuBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Title
        TextView title = new TextView(this);
        title.setText("BlackBox");
        title.setTextColor(COLOR_TEXT);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dp(4);
        header.addView(title, titleLp);

        // Top-right: Settings button
        TextView settingsBtn = new TextView(this);
        settingsBtn.setText("\u2699"); // ⚙
        settingsBtn.setTextSize(24);
        settingsBtn.setTextColor(COLOR_TEXT);
        settingsBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MyLauncherActivity.this, SettingActivity.class));
            }
        });
        header.addView(settingsBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return header;
    }

    private LinearLayout buildEmptyState() {
        LinearLayout empty = new LinearLayout(this);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);

        TextView icon = new TextView(this);
        icon.setText("\uD83D\uDCE6"); // 📦
        icon.setTextSize(64);
        empty.addView(icon);

        TextView text = new TextView(this);
        text.setText("No apps cloned yet");
        text.setTextColor(COLOR_TEXT);
        text.setTextSize(18);
        text.setTypeface(null, Typeface.BOLD);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0, dp(16), 0, dp(8));
        empty.addView(text);

        TextView hint = new TextView(this);
        hint.setText("Tap the menu button (\u2630) at the top-left to add apps from your device.");
        hint.setTextColor(COLOR_MUTED);
        hint.setTextSize(14);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(32), 0, dp(32), 0);
        empty.addView(hint);

        return empty;
    }

    // ============================================================
    // HOME PAGE REFRESH
    // ============================================================

    private void refreshHome() {
        loadClonedApps();
        homeGrid.removeAllViews();

        if (clonedApps.isEmpty()) {
            emptyState.setVisibility(View.VISIBLE);
            return;
        }
        emptyState.setVisibility(View.GONE);

        TextView sectionTitle = new TextView(this);
        sectionTitle.setText("Cloned Apps (" + clonedApps.size() + ")");
        sectionTitle.setTextColor(COLOR_MUTED);
        sectionTitle.setTextSize(12);
        sectionTitle.setPadding(dp(4), 0, 0, dp(12));
        homeGrid.addView(sectionTitle);

        for (ApplicationInfo info : clonedApps) {
            homeGrid.addView(buildAppCard(info));
        }
    }

    private View buildAppCard(ApplicationInfo info) {
        final String pkg = info.packageName;
        final String appName = loadAppName(pkg, info);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackground(buildRoundRect(COLOR_CARD, dp(14)));
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setClickable(true);
        card.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        card.setLayoutParams(lp);

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(loadAppIcon(pkg, info));
        card.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(14);
        card.addView(textCol, textLp);

        TextView nameView = new TextView(this);
        nameView.setText(appName);
        nameView.setTextColor(COLOR_TEXT);
        nameView.setTextSize(16);
        nameView.setTypeface(null, Typeface.BOLD);
        nameView.setMaxLines(1);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(nameView);

        TextView pkgView = new TextView(this);
        pkgView.setText(pkg);
        pkgView.setTextColor(COLOR_MUTED);
        pkgView.setTextSize(12);
        pkgView.setMaxLines(1);
        pkgView.setEllipsize(TextUtils.TruncateAt.END);
        pkgView.setPadding(0, dp(2), 0, 0);
        textCol.addView(pkgView);

        LinearLayout badgeRow = new LinearLayout(this);
        badgeRow.setOrientation(LinearLayout.HORIZONTAL);
        badgeRow.setPadding(0, dp(6), 0, 0);

        TextView badge = new TextView(this);
        badge.setText("\u25CF Cloned"); // ● Cloned
        badge.setTextColor(COLOR_SUCCESS);
        badge.setTextSize(11);
        badgeRow.addView(badge);

        Long lastLaunch = launchTimestamps.get(pkg);
        if (lastLaunch != null && lastLaunch > 0) {
            TextView time = new TextView(this);
            time.setText("  \u00B7  " + formatTime(lastLaunch));
            time.setTextColor(COLOR_MUTED);
            time.setTextSize(11);
            badgeRow.addView(time);
        }

        textCol.addView(badgeRow);

        // Single-click: launch
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLaunchScreenAndLaunch(info, appName);
            }
        });

        // Long-click: manage
        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showManageDialog(info, appName);
                return true;
            }
        });

        return card;
    }

    // ============================================================
    // INSTALLED APPS DIALOG (top-left menu)
    // ============================================================

    private void openInstalledAppsDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(COLOR_BG);
        container.setPadding(dp(16), dp(16), dp(16), dp(16));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = new TextView(this);
        titleView.setText("Installed Apps");
        titleView.setTextColor(COLOR_TEXT);
        titleView.setTextSize(20);
        titleView.setTypeface(null, Typeface.BOLD);
        titleRow.addView(titleView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = new TextView(this);
        closeBtn.setText("\u2715"); // ✕
        closeBtn.setTextColor(COLOR_MUTED);
        closeBtn.setTextSize(18);
        closeBtn.setPadding(dp(12), dp(4), dp(12), dp(4));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                safeDismiss(dialog);
            }
        });
        titleRow.addView(closeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        container.addView(titleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Search bar
        final EditText search = new EditText(this);
        search.setHint("Search by name or package...");
        search.setHintTextColor(COLOR_MUTED);
        search.setTextColor(COLOR_TEXT);
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setBackground(buildRoundRect(COLOR_CARD, dp(10)));
        search.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.topMargin = dp(12);
        searchLp.bottomMargin = dp(12);
        container.addView(search, searchLp);

        // Scrollable list
        ScrollView scrollView = new ScrollView(this);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollView.setLayoutParams(scrollLp);
        final LinearLayout listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(listContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        container.addView(scrollView);

        final List<ApplicationInfo> allApps = loadInstalledApps();
        final Set<String> clonedPkgs = new HashSet<>();
        for (ApplicationInfo a : clonedApps) {
            clonedPkgs.add(a.packageName);
        }

        final Runnable populate = new Runnable() {
            @Override
            public void run() {
                listContainer.removeAllViews();
                String query = search.getText() == null
                        ? "" : search.getText().toString().trim().toLowerCase();
                int count = 0;
                for (ApplicationInfo info : allApps) {
                    String name = loadAppName(info.packageName, info);
                    if (!query.isEmpty()) {
                        if (!name.toLowerCase().contains(query)
                                && !info.packageName.toLowerCase().contains(query)) {
                            continue;
                        }
                    }
                    count++;
                    listContainer.addView(buildInstalledAppRow(info, name, clonedPkgs, dialog));
                }
                if (count == 0) {
                    TextView empty = new TextView(MyLauncherActivity.this);
                    empty.setText("No apps match your search");
                    empty.setTextColor(COLOR_MUTED);
                    empty.setTextSize(14);
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(0, dp(32), 0, dp(32));
                    listContainer.addView(empty);
                }
            }
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                populate.run();
            }
        });

        populate.run();

        dialog.setContentView(container);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        try {
            dialog.show();
        } catch (Throwable t) {
            return;
        }
        window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private View buildInstalledAppRow(final ApplicationInfo info, final String appName,
                                      Set<String> clonedPkgs, final Dialog parentDialog) {
        final String pkg = info.packageName;
        final boolean isCloned = clonedPkgs.contains(pkg);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(buildRoundRect(COLOR_CARD, dp(12)));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(loadAppIcon(pkg, info));
        row.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(12);
        row.addView(textCol, textLp);

        TextView nameView = new TextView(this);
        nameView.setText(appName);
        nameView.setTextColor(COLOR_TEXT);
        nameView.setTextSize(15);
        nameView.setTypeface(null, Typeface.BOLD);
        nameView.setMaxLines(1);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(nameView);

        String versionName = "";
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(pkg, 0);
            if (pi != null && pi.versionName != null) {
                versionName = pi.versionName;
            }
        } catch (Throwable ignored) {}

        String sub = pkg + (versionName.isEmpty() ? "" : "  \u00B7  v" + versionName);
        TextView pkgView = new TextView(this);
        pkgView.setText(sub);
        pkgView.setTextColor(COLOR_MUTED);
        pkgView.setTextSize(11);
        pkgView.setMaxLines(1);
        pkgView.setEllipsize(TextUtils.TruncateAt.END);
        pkgView.setPadding(0, dp(2), 0, 0);
        textCol.addView(pkgView);

        TextView badge = new TextView(this);
        badge.setText(isCloned ? "ADDED" : "ADD");
        badge.setTextColor(isCloned ? COLOR_SUCCESS : COLOR_ACCENT);
        badge.setTextSize(11);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setPadding(dp(8), dp(4), dp(8), dp(4));
        badge.setBackground(buildRoundRect(isCloned ? COLOR_SUCCESS_BG : COLOR_ADD_BG, dp(6)));
        row.addView(badge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                safeDismiss(parentDialog);
                showLaunchScreenAndLaunch(info, appName);
            }
        });

        return row;
    }

    private List<ApplicationInfo> loadInstalledApps() {
        List<ApplicationInfo> result = new ArrayList<>();
        try {
            PackageManager pm = getPackageManager();
            List<ApplicationInfo> all = pm.getInstalledApplications(0);
            String hostPkg = getPackageName();
            if (all != null) {
                for (ApplicationInfo info : all) {
                    try {
                        if ((info.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                        if (info.packageName.equals(hostPkg)) continue;
                        File apk = new File(info.sourceDir);
                        if (!apk.exists()) continue;
                        if (!AbiUtils.isSupport(apk)) continue;
                        result.add(info);
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}

        Collections.sort(result, new Comparator<ApplicationInfo>() {
            @Override
            public int compare(ApplicationInfo a, ApplicationInfo b) {
                String la = loadAppName(a.packageName, a);
                String lb = loadAppName(b.packageName, b);
                return la.compareToIgnoreCase(lb);
            }
        });
        return result;
    }

    // ============================================================
    // LAUNCH SCREEN + SANDBOX LAUNCH
    // ============================================================

    private void showLaunchScreenAndLaunch(final ApplicationInfo info, final String appName) {
        if (isLaunching) {
            return;
        }
        isLaunching = true;

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER);
        container.setBackground(buildRoundRect(COLOR_CARD, dp(20)));
        container.setPadding(dp(32), dp(32), dp(32), dp(32));

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(loadAppIcon(info.packageName, info));
        container.addView(icon, new LinearLayout.LayoutParams(dp(96), dp(96)));

        TextView nameView = new TextView(this);
        nameView.setText(appName);
        nameView.setTextColor(COLOR_TEXT);
        nameView.setTextSize(22);
        nameView.setTypeface(null, Typeface.BOLD);
        nameView.setGravity(Gravity.CENTER);
        nameView.setPadding(0, dp(20), 0, 0);
        nameView.setMaxLines(2);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        container.addView(nameView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView statusView = new TextView(this);
        statusView.setText("Starting Sandbox Engine...");
        statusView.setTextColor(COLOR_MUTED);
        statusView.setTextSize(14);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(0, dp(8), 0, dp(20));
        container.addView(statusView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ProgressBar progress = new ProgressBar(this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            progress.setIndeterminateTintList(
                    android.content.res.ColorStateList.valueOf(COLOR_ACCENT));
        }
        container.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(container);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        try {
            dialog.show();
        } catch (Throwable t) {
            isLaunching = false;
            Toast.makeText(this, "Unable to show launch screen", Toast.LENGTH_SHORT).show();
            return;
        }
        window = dialog.getWindow();
        if (window != null) {
            window.setLayout(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        final String pkg = info.packageName;

        new Thread(new Runnable() {
            @Override
            public void run() {
                final String[] failureMessage = {null};
                boolean success = false;
                try {
                    BlackBoxCore bb = BlackBoxCore.get();
                    if (bb == null) {
                        failureMessage[0] = "Sandbox engine not initialized";
                    } else {
                        try {
                            bb.installPackageAsUser(pkg, USER_ID);
                        } catch (Throwable ignored) {
                            // Already installed or other; we verify below
                        }

                        boolean installed = false;
                        try {
                            List<ApplicationInfo> list =
                                    bb.getInstalledApplications(0, USER_ID);
                            if (list != null) {
                                for (ApplicationInfo a : list) {
                                    if (a != null && pkg.equals(a.packageName)) {
                                        installed = true;
                                        break;
                                    }
                                }
                            }
                        } catch (Throwable ignored) {}

                        if (!installed) {
                            failureMessage[0] = "Failed to install into sandbox";
                        } else {
                            saveClonedApp(pkg);
                            saveLastLaunch(pkg);
                            try {
                                bb.launchApk(pkg, USER_ID);
                                success = true;
                            } catch (Throwable t) {
                                failureMessage[0] = "Launch failed: " + t.getMessage();
                            }
                        }
                    }
                } catch (Throwable t) {
                    failureMessage[0] = "Launch error: " + t.getMessage();
                }

                final boolean finalSuccess = success;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        safeDismiss(dialog);
                        isLaunching = false;
                        if (!finalSuccess) {
                            String msg = failureMessage[0] != null
                                    ? failureMessage[0] : "Failed to launch app";
                            Toast.makeText(MyLauncherActivity.this, msg,
                                    Toast.LENGTH_LONG).show();
                        } else {
                            refreshHome();
                        }
                    }
                });
            }
        }).start();
    }

    // ============================================================
    // MANAGE DIALOG (long-press on card)
    // ============================================================

    private void showManageDialog(final ApplicationInfo info, final String appName) {
        final String pkg = info.packageName;
        final String[] options = {"Launch", "Force Stop", "Clear Data",
                "Uninstall from Sandbox"};

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(appName);
        builder.setItems(options, new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface d, int which) {
                switch (which) {
                    case 0:
                        showLaunchScreenAndLaunch(info, appName);
                        break;
                    case 1:
                        doForceStop(pkg, appName);
                        break;
                    case 2:
                        doClearData(pkg, appName);
                        break;
                    case 3:
                        doUninstall(pkg, appName);
                        break;
                }
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void doForceStop(String pkg, String appName) {
        try {
            BlackBoxCore.get().stopPackage(pkg, USER_ID);
            Toast.makeText(this, appName + " stopped", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Stop failed: " + t.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
        refreshHome();
    }

    private void doClearData(String pkg, String appName) {
        try {
            BlackBoxCore.get().clearPackage(pkg, USER_ID);
            Toast.makeText(this, appName + " data cleared", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Clear failed: " + t.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
        refreshHome();
    }

    private void doUninstall(String pkg, String appName) {
        try {
            BlackBoxCore.get().uninstallPackageAsUser(pkg, USER_ID);
            removeClonedApp(pkg);
            removeLastLaunch(pkg);
            Toast.makeText(this, appName + " uninstalled", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Uninstall failed: " + t.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
        refreshHome();
    }

    // ============================================================
    // PERSISTENCE
    // ============================================================

    private void loadClonedApps() {
        clonedApps.clear();
        launchTimestamps.clear();

        List<ApplicationInfo> installed;
        try {
            BlackBoxCore bb = BlackBoxCore.get();
            installed = bb == null ? null : bb.getInstalledApplications(0, USER_ID);
        } catch (Throwable t) {
            installed = null;
        }

        if (installed != null) {
            clonedApps.addAll(installed);
        }

        // Fallback: if sandbox returned nothing (e.g. re-init), try persisted list.
        if (clonedApps.isEmpty()) {
            Set<String> saved = prefs.getStringSet(KEY_CLONED_APPS,
                    new HashSet<String>());
            if (saved != null && !saved.isEmpty()) {
                PackageManager pm = getPackageManager();
                for (String pkg : saved) {
                    try {
                        ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                        if (ai != null) clonedApps.add(ai);
                    } catch (Throwable ignored) {}
                }
            }
        }

        // Sort: most recently launched first, then alphabetical.
        Collections.sort(clonedApps, new Comparator<ApplicationInfo>() {
            @Override
            public int compare(ApplicationInfo a, ApplicationInfo b) {
                long ta = prefs.getLong(KEY_LAST_LAUNCH_PREFIX + a.packageName, 0);
                long tb = prefs.getLong(KEY_LAST_LAUNCH_PREFIX + b.packageName, 0);
                if (ta != tb) return Long.compare(tb, ta);
                return a.packageName.compareToIgnoreCase(b.packageName);
            }
        });

        for (ApplicationInfo a : clonedApps) {
            long t = prefs.getLong(KEY_LAST_LAUNCH_PREFIX + a.packageName, 0);
            if (t > 0) launchTimestamps.put(a.packageName, t);
        }
    }

    private void saveClonedApp(String pkg) {
        try {
            Set<String> existing = new LinkedHashSet<>(
                    prefs.getStringSet(KEY_CLONED_APPS, new HashSet<String>()));
            existing.add(pkg);
            prefs.edit().putStringSet(KEY_CLONED_APPS, existing).apply();
        } catch (Throwable ignored) {}
    }

    private void removeClonedApp(String pkg) {
        try {
            Set<String> existing = new LinkedHashSet<>(
                    prefs.getStringSet(KEY_CLONED_APPS, new HashSet<String>()));
            existing.remove(pkg);
            prefs.edit().putStringSet(KEY_CLONED_APPS, existing).apply();
        } catch (Throwable ignored) {}
    }

    private void saveLastLaunch(String pkg) {
        try {
            prefs.edit()
                    .putLong(KEY_LAST_LAUNCH_PREFIX + pkg, System.currentTimeMillis())
                    .apply();
        } catch (Throwable ignored) {}
    }

    private void removeLastLaunch(String pkg) {
        try {
            prefs.edit().remove(KEY_LAST_LAUNCH_PREFIX + pkg).apply();
        } catch (Throwable ignored) {}
    }

    // ============================================================
    // SMALL HELPERS
    // ============================================================

    private String loadAppName(String pkg, ApplicationInfo info) {
        try {
            CharSequence cs = getPackageManager().getApplicationLabel(info);
            if (cs != null) return cs.toString();
        } catch (Throwable ignored) {}
        try {
            CharSequence cs = info.loadLabel(getPackageManager());
            if (cs != null) return cs.toString();
        } catch (Throwable ignored) {}
        return pkg;
    }

    private Drawable loadAppIcon(String pkg, ApplicationInfo info) {
        try {
            Drawable d = getPackageManager().getApplicationIcon(pkg);
            if (d != null) return d;
        } catch (Throwable ignored) {}
        try {
            Drawable d = info.loadIcon(getPackageManager());
            if (d != null) return d;
        } catch (Throwable ignored) {}
        try {
            return getResources().getDrawable(android.R.drawable.sym_def_app_icon);
        } catch (Throwable ignored) {}
        return null;
    }

    private Drawable buildRoundRect(int color, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    private void safeDismiss(Dialog dialog) {
        try {
            if (dialog != null && dialog.isShowing()) {
                dialog.dismiss();
            }
        } catch (Throwable ignored) {}
    }

    private String formatTime(long timestamp) {
        long diff = System.currentTimeMillis() - timestamp;
        if (diff < 0) return "just now";
        if (diff < 60_000L) return "just now";
        if (diff < 3_600_000L) return (diff / 60_000L) + "m ago";
        if (diff < 86_400_000L) return (diff / 3_600_000L) + "h ago";
        return (diff / 86_400_000L) + "d ago";
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
