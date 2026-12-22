package top.niunaijun.blackboxa.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import kotlin.math.abs

/**
 *
 * @Description:
 * @Author: wukaicheng
 * @CreateDate: 2021/4/29 21:21
 */
class App : Application() {

    companion object {

        private const val PREF_NAME = "app_theme_pref"
        private const val PREF_KEY_THEME_MODE = "theme_mode"

        // Theme modes
        const val MODE_FOLLOW_SYSTEM = -1
        const val MODE_LIGHT = 0
        const val MODE_DARK = 1

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private lateinit var mContext: Context

        @Volatile
        private var themeMode: Int = MODE_FOLLOW_SYSTEM

        @Volatile
        private var appInstance: App? = null

        @JvmStatic
        fun getContext(): Context {
            return mContext
        }

        /**
         * Manually override the theme.
         * Persists the choice so it survives cold start, then recreates all
         * currently running activities so the change is visible immediately.
         */
        @JvmStatic
        fun setThemeMode(mode: Int) {
            themeMode = mode
            val app = appInstance ?: return
            app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(PREF_KEY_THEME_MODE, mode)
                .apply()
            Handler(Looper.getMainLooper()).post {
                app.recreateAllActivities()
            }
        }

        @JvmStatic
        fun getThemeMode(): Int = themeMode

        @JvmStatic
        fun isDarkMode(context: Context): Boolean {
            return when (themeMode) {
                MODE_LIGHT -> false
                MODE_DARK -> true
                else -> {
                    val uiMode = context.resources.configuration.uiMode and
                            Configuration.UI_MODE_NIGHT_MASK
                    uiMode == Configuration.UI_MODE_NIGHT_YES
                }
            }
        }
    }

    private val runningActivities = mutableSetOf<Activity>()

    override fun attachBaseContext(base: Context?) {
        Log.d("nfh", "App.attachBaseContext: " + Process.myPid())
//        if (processName.endsWith("p0")) {
//                Log.d("nfh", processName);
//                android.os.Debug.waitForDebugger();
//        }
        super.attachBaseContext(base)
        mContext = base!!
        AppManager.doAttachBaseContext(base)
    }

    override fun onCreate() {
        Log.d("nfh", "App.onCreate")
        super.onCreate()
        appInstance = this
        loadThemeMode()             // restore persisted theme before any Activity starts
        registerThemeCallbacks()
        AppManager.doOnCreate(mContext)
    }

    /**
     * Reads the saved theme mode from SharedPreferences.
     * Falls back to MODE_FOLLOW_SYSTEM if nothing has been saved yet.
     */
    private fun loadThemeMode() {
        themeMode = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getInt(PREF_KEY_THEME_MODE, MODE_FOLLOW_SYSTEM)
    }

    /**
     * Intercepts every Activity so the theme (background, system bars, text)
     * is applied app-wide without touching individual Activity classes.
     */
    private fun registerThemeCallbacks() {
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                runningActivities.add(activity)
                applyGlobalTheme(activity)
            }

            override fun onActivityStarted(activity: Activity) {
                applySystemBars(activity)
            }

            override fun onActivityResumed(activity: Activity) {
                // Re-apply: some screens/dialogs reset system bars when they resume.
                applySystemBars(activity)
            }

            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

            override fun onActivityDestroyed(activity: Activity) {
                runningActivities.remove(activity)
            }
        })
    }

    private fun recreateAllActivities() {
        runningActivities.toList().forEach { activity ->
            if (!activity.isFinishing && !activity.isDestroyed) {
                activity.recreate()
            }
        }
    }

    /**
     * Applies white/black background, matching system bars, and inverts neutral
     * text colors across the entire view tree of [activity].
     */
    private fun applyGlobalTheme(activity: Activity) {
        val dark = isDarkMode(activity)
        val bgColor = if (dark) Color.BLACK else Color.WHITE
        val textColor = if (dark) Color.WHITE else Color.BLACK

        val window = activity.window ?: return

        // 1. Window + root content background
        window.decorView.setBackgroundColor(bgColor)
        activity.findViewById<View>(android.R.id.content)?.setBackgroundColor(bgColor)

        // 2. System bars
        applySystemBars(activity)

        // 3. Recolor text after layout finishes so child views exist
        window.decorView.post {
            recolorViewTree(window.decorView, textColor)
        }
    }

    private fun applySystemBars(activity: Activity) {
        val window = activity.window ?: return
        val dark = isDarkMode(activity)
        val barColor = if (dark) Color.BLACK else Color.WHITE

        window.statusBarColor = barColor
        window.navigationBarColor = barColor

        var flags = window.decorView.systemUiVisibility
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags = if (dark) {
                flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            } else {
                flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            flags = if (dark) {
                flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            } else {
                flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
        }
        window.decorView.systemUiVisibility = flags
    }

    /**
     * Walks the view tree and flips neutral text colors (black <-> white).
     * Accent colors (red/green/blue/etc.) are preserved.
     * Views with a solid colored background are skipped so button labels
     * on colored surfaces keep their intended contrast.
     */
    private fun recolorViewTree(view: View, targetTextColor: Int) {
        if (view is TextView) {
            val current = view.currentTextColor
            if (isNeutralColor(current) && !hasColoredBackground(view)) {
                view.setTextColor(targetTextColor)
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                recolorViewTree(view.getChildAt(i), targetTextColor)
            }
        }
    }

    private fun hasColoredBackground(view: View): Boolean {
        val bg = view.background ?: return false
        return if (bg is ColorDrawable) {
            !isNeutralColor(bg.color)
        } else {
            // Non-color drawables (gradients, images) — assume they may be colored;
            // skip recoloring to avoid breaking contrast.
            true
        }
    }

    /**
     * A color is "neutral" when R, G, B are all close to each other
     * (black, white, and grayscale). Accent colors fail this check.
     */
    private fun isNeutralColor(color: Int): Boolean {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        return abs(r - g) < 30 && abs(g - b) < 30 && abs(r - b) < 30
    }
}
