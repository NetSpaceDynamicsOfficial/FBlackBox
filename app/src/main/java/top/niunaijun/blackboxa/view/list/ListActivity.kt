package top.niunaijun.blackboxa.view.list

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.graphics.drawable.DrawableCompat
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import cbfg.rvadapter.RVAdapter
import com.ferfalk.simplesearchview.SimpleSearchView
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.app.App
import top.niunaijun.blackboxa.bean.InstalledAppBean
import top.niunaijun.blackboxa.databinding.ActivityListBinding
import top.niunaijun.blackboxa.util.InjectionUtil
import top.niunaijun.blackboxa.util.inflate
import top.niunaijun.blackboxa.view.base.BaseActivity


class ListActivity : BaseActivity() {

    private val viewBinding: ActivityListBinding by inflate()

    private lateinit var mAdapter: RVAdapter<InstalledAppBean>

    private lateinit var viewModel: ListViewModel

    private var appList: List<InstalledAppBean> = ArrayList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1) Apply system bars BEFORE setContentView so the window is already
        //    correct color on the very first frame (no theme-colored flash).
        applyThemeSystemBars()

        setContentView(viewBinding.root)
        viewBinding.root.setBackgroundColor(themeBg())

        // 2) initToolbar first — this creates the Toolbar view and its
        //    navigationIcon (back arrow). We can only tint what exists.
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.installed_app, true)

        // 3) Toolbar colors come from the SAME theme source as the system
        //    bars (App.isDarkMode) → toolbar + bars stay perfectly synced.
        applyToolbarTheme()

        mAdapter = RVAdapter<InstalledAppBean>(this,ListAdapter()).bind(viewBinding.recyclerView).setItemClickListener { _, item, _ ->
            finishWithResult(item.packageName)
        }

        viewBinding.recyclerView.layoutManager = LinearLayoutManager(this)


        initSearchView()
        initViewModel()
    }

    /**
     * Safety net: App.kt re-applies system bars via its onActivityResumed
     * callback, but it does NOT re-apply the toolbar theme. If anything
     * (dialogs, config changes, search view state) mutates toolbar colors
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
     *
     * NOTE: initViewModel() later calls setTitle(...) with different strings.
     * That's safe — setTitleTextColor() persists on the Toolbar, so swapping
     * the title text keeps our contrasting color.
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

    // ---------------------------------------------------------------------
    //  Existing methods — unchanged
    // ---------------------------------------------------------------------

    private fun initSearchView() {
        viewBinding.searchView.setOnQueryTextListener(object : SimpleSearchView.OnQueryTextListener {
            override fun onQueryTextChange(newText: String): Boolean {
                filterApp(newText)
                return true
            }

            override fun onQueryTextCleared(): Boolean {
                return true
            }

            override fun onQueryTextSubmit(query: String): Boolean {
                return true
            }

        })
    }

    private fun initViewModel() {
        viewModel = ViewModelProvider(this, InjectionUtil.getListFactory()).get(ListViewModel::class.java)
        val onlyShowXp = intent.getBooleanExtra("onlyShowXp", false)
        val userID = intent.getIntExtra("userID",0)

        if (onlyShowXp) {
            viewModel.getInstalledModules()
            viewBinding.toolbarLayout.toolbar.setTitle(R.string.installed_module)
        } else {
            viewModel.getInstallAppList(userID)
            viewBinding.toolbarLayout.toolbar.setTitle(R.string.installed_app)
        }

        viewModel.loadingLiveData.observe(this) {
            if (it) {
                viewBinding.stateView.showLoading()
            } else {
                viewBinding.stateView.showContent()

            }
        }

        viewModel.appsLiveData.observe(this) {
            if (it != null) {
                this.appList = it
                viewBinding.searchView.setQuery("", false)
                filterApp("")
                if (it.isNotEmpty()) {
                    viewBinding.stateView.showContent()
                    viewModel.previewInstalledList()
                } else {
                    viewBinding.stateView.showEmpty()
                }
            }
        }
    }

    private fun filterApp(newText: String) {
        val newList = this.appList.filter {
            it.name.contains(newText, true) or it.packageName.contains(newText, true)
        }
        mAdapter.setItems(newList)
    }

    private val openDocumentedResult = registerForActivityResult(ActivityResultContracts.GetContent()) {
        it?.run {
            finishWithResult(it.toString())
        }
    }

    private fun finishWithResult(source: String) {
        intent.putExtra("source", source)
        setResult(Activity.RESULT_OK, intent)
        val imm: InputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        window.peekDecorView()?.run {
            imm.hideSoftInputFromWindow(windowToken, 0)
        }
        finish()
    }


    override fun onBackPressed() {
        if (viewBinding.searchView.isSearchOpen) {
            viewBinding.searchView.closeSearch()
        } else {
            super.onBackPressed()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.list_choose) {
            openDocumentedResult.launch("application/vnd.android.package-archive")
        }
        return true
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_list, menu)
        val item = menu!!.findItem(R.id.list_search)
        viewBinding.searchView.setMenuItem(item)

        return true
    }

    override fun onStop() {
        super.onStop()
        viewModel.loadingLiveData.postValue(true)
        viewModel.loadingLiveData.removeObservers(this)
        viewModel.appsLiveData.postValue(null)
        viewModel.appsLiveData.removeObservers(this)
    }


    companion object{
        fun start(context: Context,onlyShowXp:Boolean){
            val intent = Intent(context,ListActivity::class.java)
            intent.putExtra("onlyShowXp",onlyShowXp)
            context.startActivity(intent)
        }
    }
}
