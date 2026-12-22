package top.niunaijun.blackboxa.view.main

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.ListPopupWindow
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.widget.Toolbar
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

    private var overflowPopup: ListPopupWindow? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Theme-aware system bars (white in light / black in dark).
        // Called BEFORE setContentView to avoid a flash of the wrong color.
        applyThemeSystemBars()

        setContentView(viewBinding.root)
        viewBinding.root.setBackgroundColor(themeBg())

        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.app_name)
        // Toolbar colors come from the SAME theme source as the system bars.
        applyToolbarTheme()

        initViewPager()
        initFab()
        // FAB colors come from the theme (contrast against page background).
        applyFabTheme()
        initToolbarSubTitle()
        // Replace default overflow popup with a styled one (dark bg + white text).
        setupStyledOverflow()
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
     * Applies the current theme to the toolbar:
     *  - Background    : same as system bars
     *  - Title text    : contrasting
     *  - Subtitle text : contrasting (shows user remark)
     *  - Nav icon      : tinted to match title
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

    /**
     * FAB theming — linked to the same theme helpers.
     *
     * FAB background uses themeFg() (contrast to page bg) so it stands out on
     * both white and black screens. Icon uses themeBg() (matches page bg) so
     * the icon is visible on top of the FAB.
     *
     *   Light mode  -> black FAB + white icon
     *   Dark mode   -> white FAB + black icon
     */
    private fun applyFabTheme() {
        val fg = themeFg()
        val bg = themeBg()

        viewBinding.fab.backgroundTintList = ColorStateList.valueOf(fg)
        viewBinding.fab.imageTintList = ColorStateList.valueOf(bg)
    }

    // ---------------------------------------------------------------------
    //  Styled overflow menu (replaces the default PopupMenu background/text)
    // ---------------------------------------------------------------------

    /**
     * Finds the toolbar's internal overflow button (inside ActionMenuView)
     * and overrides its click to show our styled popup instead of the default.
     * Runs after layout, so the menu has already been inflated by the framework.
     */
    private fun setupStyledOverflow() {
        viewBinding.toolbarLayout.toolbar.post {
            val overflow = findOverflowButton(viewBinding.toolbarLayout.toolbar) ?: return@post
            overflow.setOnClickListener {
                showStyledOverflowMenu(it)
            }
        }
    }

    /**
     * Walks the toolbar children looking for the ActionMenuView, then returns
     * its last child (that's the overflow "three dots" button).
     */
    private fun findOverflowButton(toolbar: Toolbar): View? {
        for (i in 0 until toolbar.childCount) {
            val child = toolbar.getChildAt(i)
            if (child is ActionMenuView && child.childCount > 0) {
                return child.getChildAt(child.childCount - 1)
            }
        }
        return null
    }

    /**
     * Shows a ListPopupWindow with a custom dark rounded background and
     * WHITE bold text per item. Menu items are read live from
     * R.menu.menu_main, so any future entries appear automatically.
     */
    private fun showStyledOverflowMenu(anchor: View) {
        // Read items from the same menu resource, so labels/order stay in sync
        // with R.menu.menu_main without duplicating strings.
        val tempPopup = PopupMenu(this, anchor)
        tempPopup.inflate(R.menu.menu_main)
        val menu = tempPopup.menu

        val titles = ArrayList<String>(menu.size())
        val ids = ArrayList<Int>(menu.size())
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            titles.add(item.title.toString())
            ids.add(item.itemId)
        }
        if (titles.isEmpty()) return

        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = titles.size
            override fun getItem(position: Int): Any = titles[position]
            override fun getItemId(position: Int): Long = ids[position].toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = (convertView as? TextView) ?: TextView(this@MainActivity).apply {
                    layoutParams = AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    setPadding(dp(20), dp(14), dp(20), dp(14))
                    setTextColor(Color.WHITE)
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                }
                tv.text = titles[position]
                return tv
            }
        }

        val popup = ListPopupWindow(this)
        popup.anchorView = anchor
        popup.setAdapter(adapter)
        popup.isModal = true
        popup.width = dp(200)
        popup.verticalOffset = dp(4)
        popup.setBackgroundDrawable(createOverflowBackground())

        popup.setOnItemClickListener { _, _, position, _ ->
            handleMenuAction(ids[position])
            popup.dismiss()
        }

        overflowPopup = popup
        popup.show()
    }

    /**
     * Special dark background for the overflow popup — rounded corners to
     * match typical Material menu look. Independent from the light/dark
     * toggle (user explicitly asked for a "special" background with white text).
     */
    private fun createOverflowBackground(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor("#2E2E2E"))
            cornerRadius = dp(8).toFloat()
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /**
     * Shared action dispatcher. Used by both the standard onOptionsItemSelected
     * path and the custom styled overflow menu.
     */
    private fun handleMenuAction(itemId: Int) {
        when (itemId) {
            R.id.main_setting -> SettingActivity.start(this)
            R.id.device_setting -> SettingActivity.start(this)
        }
    }

    // ---------------------------------------------------------------------
    //  Existing methods — unchanged
    // ---------------------------------------------------------------------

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

    override fun onStop() {
        super.onStop()
        overflowPopup?.dismiss()
        overflowPopup = null
    }

    //创建菜单
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }
    //菜单点击事件
    override fun onOptionsItemSelected(item: MenuItem?): Boolean {
        // Delegate to the shared handler so the standard path and the styled
        // popup path stay in sync.
        item?.let { handleMenuAction(it.itemId) }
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
