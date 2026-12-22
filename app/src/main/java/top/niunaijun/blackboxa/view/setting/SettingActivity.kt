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

        // Theme-aware system bars (white in light / black in dark).
        // Called BEFORE setContentView to avoid a flash of the wrong color.
        applyWhiteSystemBars()

        setContentView(viewBinding.root)
        viewBinding.root.setBackgroundColor(themeBg())

        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.setting, true)
        // Toolbar colors come from the SAME theme source as the system bars,
        // so toolbar + bars are always in sync (light: white+black text,
        // dark: black+white text).
        applyToolbarTheme()

        supportFragmentManager.beginTransaction()
                .replace(R.id.fragment, SettingFragment())
                .commit()
    }

    /** Single source of truth for the current theme background color. */
    private fun themeBg(): Int = if (App.isDarkMode(this)) Color.BLACK else Color.WHITE

    /** Single source of truth for the current theme foreground (text/icon) color. */
    private fun themeFg(): Int = if (App.isDarkMode(this)) Color.WHITE else Color.BLACK

    /**
     * Applies the current theme to the status bar, navigation bar, and window
     * background, plus toggles the system-bar icon color so icons stay visible.
     *
     * Name kept as `applyWhiteSystemBars` per existing convention, but the
     * method is now theme-aware (reads App.isDarkMode()).
     */
    private fun applyWhiteSystemBars() {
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
     * Applies the current theme to the toolbar:
     *  - Background  : same as system bars (white light / black dark)
     *  - Title text  : contrasting (black on light / white on dark)
     *  - Nav icon    : back-arrow tinted to match the title
     *
     * Must be called AFTER initToolbar() — initToolbar creates the back-arrow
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
