package top.niunaijun.blackboxa.view.main

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.graphics.drawable.DrawableCompat
import androidx.viewpager2.widget.ViewPager2
import com.afollestad.materialdialogs.MaterialDialog
import com.afollestad.materialdialogs.input.input
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.app.App
import top.niunaijun.blackboxa.app.AppManager
import top.niunaijun.blackboxa.databinding.ActivityMainBinding
import top.niunaijun.blackboxa.util.Resolution
import top.niunaijun.blackboxa.util.inflate
import top.niunaijun.blackboxa.view.apps.AppsFragment
import top.niunaijun.blackboxa.view.base.LoadingActivity
import top.niunaijun.blackboxa.view.list.ListActivity
import top.niunaijun.blackboxa.view.setting.SettingActivity


class MainActivity : LoadingActivity() {

    private val viewBinding: ActivityMainBinding by inflate()

    private lateinit var mViewPagerAdapter: ViewPagerAdapter

    private val fragmentList = mutableListOf<AppsFragment>()

    private var currentUser = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Theme-aware system bars (white in light / black in dark).
        // Called BEFORE setContentView to avoid a flash of the wrong color.
        applyThemeSystemBars()

        setContentView(viewBinding.root)
        viewBinding.root.setBackgroundColor(themeBg())

        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.app_name)
        // Toolbar colors come from the SAME theme source as the system bars,
        // so toolbar + bars stay in sync (light: white+black text,
        // dark: black+white text). Must run AFTER initToolbar (which creates
        // the back-arrow navigationIcon) and BEFORE initToolbarSubTitle().
        applyToolbarTheme()

        initViewPager()
        initFab()
        initToolbarSubTitle()
//        val serverManager = ServerManager(this)
//        serverManager.startServer()
    }

    /** Single source of truth for the current theme background color. */
    private fun themeBg(): Int = if (App.isDarkMode(this)) Color.BLACK else Color.WHITE

    /** Single source of truth for the current theme foreground (text/icon) color. */
    private fun themeFg(): Int = if (App.isDarkMode(this)) Color.WHITE else Color.BLACK

    /**
     * Applies the current theme to the status bar, navigation bar, and window
     * background, plus toggles the system-bar icon color so icons stay visible.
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
     * Applies the current theme to the toolbar:
     *  - Background    : same as system bars (white light / black dark)
     *  - Title text    : contrasting (black on light / white on dark)
     *  - Subtitle text : same contrast as title (MainActivity shows user remark here)
     *  - Nav icon      : back-arrow tinted to match the title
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
        toolbar.setSubtitleTextColor(fg)

        toolbar.navigationIcon?.let { icon ->
            val wrapped = DrawableCompat.wrap(icon.mutate())
            DrawableCompat.setTint(wrapped, fg)
            toolbar.navigationIcon = wrapped
        }
    }

    private fun initToolbarSubTitle() {
        updateUserRemark(0)
        //hack code
        viewBinding.toolbarLayout.toolbar.getChildAt(1).setOnClickListener {
            MaterialDialog(this).show {
                title(res = R.string.userRemark)
                input(
                    hintRes = R.string.userRemark,
                    prefill = viewBinding.toolbarLayout.toolbar.subtitle
                ) { _, input ->
                    AppManager.mRemarkSharedPreferences.edit {
                        putString("Remark$currentUser", input.toString())
                        viewBinding.toolbarLayout.toolbar.subtitle = input
                    }
                }
                positiveButton(res = R.string.done)
                negativeButton(res = R.string.cancel)
            }
        }
    }
    //初始化 用户页
    private fun initViewPager() {

        val userList = BlackBoxCore.get().users
        userList.forEach {
            fragmentList.add(AppsFragment.newInstance(it.id))
        }

        currentUser = userList.firstOrNull()?.id ?: 0
        fragmentList.add(AppsFragment.newInstance(userList.size))

        mViewPagerAdapter = ViewPagerAdapter(this)
        mViewPagerAdapter.replaceData(fragmentList)
        viewBinding.viewPager.adapter = mViewPagerAdapter
        viewBinding.dotsIndicator.setViewPager2(viewBinding.viewPager)
        viewBinding.viewPager.registerOnPageChangeCallback(object :
            ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                currentUser = fragmentList[position].userID
                updateUserRemark(currentUser)
                showFloatButton(true)
            }
        })

    }

    private fun initFab() {
        viewBinding.fab.setOnClickListener {
            val userId = viewBinding.viewPager.currentItem
            val intent = Intent(this, ListActivity::class.java)
            intent.putExtra("userID", userId)
            apkPathResult.launch(intent)
        }
    }
    //添加应用按钮 显示动画
    fun showFloatButton(show: Boolean) {
        val tranY: Float = Resolution.convertDpToPixel(120F, App.getContext())
        val time = 200L
        if (show) {
            viewBinding.fab.animate().translationY(0f).alpha(1f).setDuration(time)
                .start()
        } else {
            viewBinding.fab.animate().translationY(tranY).alpha(0f).setDuration(time)
                .start()
        }
    }

    fun scanUser() {
        val userList = BlackBoxCore.get().users

        if (fragmentList.size == userList.size) {
            fragmentList.add(AppsFragment.newInstance(fragmentList.size))
        } else if (fragmentList.size > userList.size + 1) {
            fragmentList.removeLast()
        }

        mViewPagerAdapter.notifyDataSetChanged()

    }

    private fun updateUserRemark(userId: Int) {
        var remark = AppManager.mRemarkSharedPreferences.getString("Remark$userId", "User $userId")
        if (remark.isNullOrEmpty()) {
            remark = "User $userId"
        }

        viewBinding.toolbarLayout.toolbar.subtitle = remark
    }

    private val apkPathResult =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) {
                it.data?.let { data ->
                    val userId = data.getIntExtra("userID", 0)
                    val source = data.getStringExtra("source")
                    if (source != null) {
                        fragmentList[userId].installApk(source)
                    }
                }

            }
        }
    //创建菜单
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }
    //菜单点击事件
    override fun onOptionsItemSelected(item: MenuItem?): Boolean {
        when (item?.itemId) {
//            R.id.main_git -> {
//                val intent =
//                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/FBlackBox/BlackBox"))
//                startActivity(intent)
//            }

            R.id.main_setting -> {
                SettingActivity.start(this)
            }
            R.id.device_setting -> {
                SettingActivity.start(this)
            }

//            R.id.main_tg -> {
//                val intent =
//                    Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/fvblackbox"))
//                startActivity(intent)
//            }

//            R.id.fake_location -> {
////                toast("Still Developing")
//                val intent = Intent(this, FakeManagerActivity::class.java)
//                intent.putExtra("userID", 0)
//                startActivity(intent)
//            }
        }

        return true
    }
    //静态方法
    companion object {
        fun start(context: Context) {
            val intent = Intent(context, MainActivity::class.java)
            context.startActivity(intent)
        }
    }

}
