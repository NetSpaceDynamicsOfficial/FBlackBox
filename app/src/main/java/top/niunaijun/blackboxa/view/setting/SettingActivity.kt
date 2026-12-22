package top.niunaijun.blackboxa.view.setting

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.core.graphics.drawable.DrawableCompat
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.app.App
import top.niunaijun.blackboxa.databinding.ActivitySettingBinding
import top.niunaijun.blackboxa.util.inflate
import top.niunaijun.blackboxa.view.base.BaseActivity

class SettingActivity : BaseActivity() {

    private val viewBinding: ActivitySettingBinding by inflate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1) Apply system bars BEFORE setContentView so the window is already
        //    correct color on the very first frame (no theme-colored flash).
        applyThemeSystemBars()

        setContentView(viewBinding.root)
        viewBinding.root.setBackgroundColor(themeBg())

        // 2) initToolbar first — this creates the Toolbar view and its
        //    navigationIcon (back arrow). We can only tint what exists.
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.setting, true)

        // 3) Toolbar colors come from the SAME theme source as the system
        //    bars (App.isDarkMode) → toolbar + bars stay perfectly synced.
        //    Light:  white bar + white toolbar + black title/icon
        //    Dark:   black bar + black toolbar + white title/icon
        applyToolbarTheme()

        supportFragmentManager.beginTransaction()
                .replace(R.id.fragment, SettingFragment())
                .commit()
    }

    /**
     * Safety net: App.kt re-applies system bars via its onActivityResumed
     * callback, but it does NOT re-apply the toolbar theme. If anything
     * (dialogs, config changes, third-party views) mutates toolbar colors
     * while the activity is backgrounded, onResume is where we re-assert.
     * All operations are idempotent — repeated calls are no-ops if unchanged.
     */
    override fun onResume() {
        super.onResume()
        applyThemeSystemBars()
        applyToolbarTheme()
    }

    // ---------------------------------------------------------------------
    //  Theme helpers — LINKED TO App.kt (App.isDarkMode is the single source)
    // ---------------------------------------------------------------------

    /** Background color for current theme — driven by App.isDarkMode(this). */
    private fun themeBg(): Int = if (App.isDarkMode(this)) Color.BLACK else Color.WHITE

    /** Foreground (text/icon) color — inverted from background for contrast. */
    private fun themeFg(): Int = if (App.isDarkMode(this)) Color.WHITE else Color.BLACK

    /**
     * Applies the current theme to:
     *  - Status bar background
     *  - Navigation bar background
     *  - Window (decorView) background
     *  - System-bar icon brightness (dark icons on light bg, light icons on dark bg)
     *
     * Reads App.isDarkMode(this) — so toggling the switch in SettingFragment
     * (which calls App.setThemeMode() → recreateAllActivities) makes this
     * screen re-render in the new theme automatically.
     */
    private fun applyThemeSystemBars() {
        val dark = App.isDarkMode(this)
        val bg = themeBg()

        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.setBackgroundColor(bg)

        var flags = window.decorView.systemUiVisibility
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // API 23+: dark status-bar icons for light background, light icons for dark.
            flags = if (dark) {
                flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            } else {
                flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // API 26+: dark nav-bar icons for light background, light icons for dark.
            flags = if (dark) {
                flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            } else {
                flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
        }
        window.decorView.systemUiVisibility = flags
    }

    /**
     * Applies the current theme to the toolbar. Same App.isDarkMode source
     * as the system bars — this is the "link":
     *
     *   - Background    : matches system bar color (white light / black dark)
     *   - Title text    : contrasting (black on light / white on dark)
     *   - Nav icon      : back-arrow tinted to match the title
     *
     * Must run AFTER initToolbar() — initToolbar creates the back-arrow
     * navigationIcon, and there is nothing to tint until it exists.
     */
    private fun applyToolbarTheme() {
        val bg = themeBg()
        val fg = themeFg()

        val toolbar = viewBinding.toolbarLayout.toolbar
        toolbar.setBackgroundColor(bg)
        toolbar.setTitleTextColor(fg)

        toolbar.navigationIcon?.let { icon ->
            val wrapped = DrawableCompat.wrap(icon.mutate())
            DrawableCompat.setTint(wrapped, fg)
            toolbar.navigationIcon = wrapped
        }
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, SettingActivity::class.java)
            intent.action = Intent.ACTION_OPEN_DOCUMENT
            context.startActivity(intent)
        }
    }

}
