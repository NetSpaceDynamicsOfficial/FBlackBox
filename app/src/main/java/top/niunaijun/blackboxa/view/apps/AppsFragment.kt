package top.niunaijun.blackboxa.view.apps

import android.graphics.Color
import android.graphics.Point
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListPopupWindow
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import cbfg.rvadapter.RVAdapter
import com.afollestad.materialdialogs.MaterialDialog
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackboxa.R
import top.niunaijun.blackboxa.bean.AppInfo
import top.niunaijun.blackboxa.databinding.FragmentAppsBinding
import top.niunaijun.blackboxa.util.InjectionUtil
import top.niunaijun.blackboxa.util.ShortcutUtil
import top.niunaijun.blackboxa.util.inflate
import top.niunaijun.blackboxa.util.toast
import top.niunaijun.blackboxa.view.base.LoadingActivity
import top.niunaijun.blackboxa.view.main.MainActivity
import java.util.*
import kotlin.math.abs


/**
 *
 * @Description:
 * @Author: wukaicheng
 * @CreateDate: 2021/4/29 22:21
 */
class AppsFragment : Fragment() {

    var userID: Int = 0

    private lateinit var viewModel: AppsViewModel

    private lateinit var mAdapter: RVAdapter<AppInfo>

    private val viewBinding: FragmentAppsBinding by inflate()

    // Changed type: PopupMenu -> ListPopupWindow (styled custom popup)
    private var popupMenu: ListPopupWindow? = null


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel =
            ViewModelProvider(this, InjectionUtil.getAppsFactory()).get(AppsViewModel::class.java)
        userID = requireArguments().getInt("userID", 0)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        viewBinding.stateView.showEmpty()

        mAdapter =
            RVAdapter<AppInfo>(requireContext(), AppsAdapter()).bind(viewBinding.recyclerView)

        viewBinding.recyclerView.adapter = mAdapter
        viewBinding.recyclerView.layoutManager = GridLayoutManager(requireContext(), 4)

        val touchCallBack = AppsTouchCallBack { from, to ->
            onItemMove(from, to)
            viewModel.updateSortLiveData.postValue(true)
        }

        val itemTouchHelper = ItemTouchHelper(touchCallBack)
        itemTouchHelper.attachToRecyclerView(viewBinding.recyclerView)

        mAdapter.setItemClickListener { _, data, _ ->
            showLoading()
            viewModel.launchApk(data.packageName, userID)
        }


        interceptTouch()
        setOnLongClick()
        return viewBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initData()
    }

    override fun onStart() {
        super.onStart()
        viewModel.getInstalledApps(userID)
    }

    /**
     * 拖拽优化
     */
    private fun interceptTouch() {
        val point = Point()
        viewBinding.recyclerView.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_UP -> {
                    if (!isMove(point, e)) {
                        popupMenu?.show()
                    }
                    popupMenu = null
                    point.set(0, 0)
                }

                MotionEvent.ACTION_MOVE -> {
                    if (point.x == 0 && point.y == 0) {
                        point.x = e.rawX.toInt()
                        point.y = e.rawY.toInt()
                    }
                    isDownAndUp(point, e)

                    if (isMove(point, e)) {
                        popupMenu?.dismiss()
                    }
                }
            }
            return@setOnTouchListener false
        }
    }

    private fun isMove(point: Point, e: MotionEvent): Boolean {
        val max = 40

        val x = point.x
        val y = point.y

        val xU = abs(x - e.rawX)
        val yU = abs(y - e.rawY)
        return xU > max || yU > max
    }

    private fun isDownAndUp(point: Point, e: MotionEvent) {
        val min = 10
        val y = point.y
        val yU = y - e.rawY

        if (abs(yU) > min) {
            (requireActivity() as MainActivity).showFloatButton(yU < 0)
        }
    }

    private fun onItemMove(fromPosition: Int, toPosition: Int) {
        if (fromPosition < toPosition) {
            for (i in fromPosition until toPosition) {
                Collections.swap(mAdapter.getItems(), i, i + 1)
            }
        } else {
            for (i in fromPosition downTo toPosition + 1) {
                Collections.swap(mAdapter.getItems(), i, i - 1)
            }
        }
        mAdapter.notifyItemMoved(fromPosition, toPosition)
    }

    private fun setOnLongClick() {
        mAdapter.setItemLongClickListener { view, data, _ ->
            // Replaces previous PopupMenu block — same anchor, same menu resource,
            // but rendered via a styled ListPopupWindow (white text + colored accent bar).
            showStyledPopupMenu(view, data)
            true
        }
    }

    /**
     * Styled popup menu:
     *  - Default popup background (pulled from theme's android:popupBackground)
     *  - White bold text per item
     *  - Colored left accent bar per item to visually differentiate actions
     */
    private fun showStyledPopupMenu(anchor: View, data: AppInfo) {
        // Read the menu titles from the same resource, so the option order & labels
        // stay in sync with R.menu.app_menu without duplicating strings.
        val tempPopup = PopupMenu(requireContext(), anchor)
        tempPopup.inflate(R.menu.app_menu)
        val menu = tempPopup.menu

        val menuTitles = ArrayList<String>(menu.size())
        val menuIds = ArrayList<Int>(menu.size())
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            menuTitles.add(item.title.toString())
            menuIds.add(item.itemId)
        }

        val styledAdapter = object : BaseAdapter() {
            override fun getCount(): Int = menuTitles.size
            override fun getItem(position: Int): Any = menuTitles[position]
            override fun getItemId(position: Int): Long = menuIds[position].toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = (convertView as? LinearLayout) ?: LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                // Reset children once on first creation.
                if (row.childCount == 0) {
                    val accentBar = View(requireContext()).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(4), dp(36))
                    }
                    row.addView(accentBar)

                    val label = TextView(requireContext()).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginStart = dp(12) }
                        setPadding(dp(8), dp(12), dp(20), dp(12))
                        setTextColor(Color.WHITE)
                        textSize = 15f
                        setTypeface(null, Typeface.BOLD)
                    }
                    row.addView(label)
                }

                val itemId = menuIds[position]

                (row.getChildAt(0))?.setBackgroundColor(itemAccentColor(itemId))
                (row.getChildAt(1) as? TextView)?.text = menuTitles[position]

                return row
            }
        }

        val popup = ListPopupWindow(requireContext())
        popup.anchorView = anchor
        popup.setAdapter(styledAdapter)
        popup.isModal = true
        popup.width = dp(200)
        popup.verticalOffset = dp(4)
        popup.setBackgroundDrawable(resolveDefaultPopupBackground())

        popup.setOnItemClickListener { _, _, position, _ ->
            handleMenuAction(menuIds[position], data)
            popup.dismiss()
        }

        popupMenu = popup
        popup.show()
    }

    /**
     * Accent color per menu action. Text stays white — the accent bar alone
     * differentiates "danger / caution / neutral / positive" actions.
     */
    private fun itemAccentColor(itemId: Int): Int = when (itemId) {
        R.id.app_remove -> Color.parseColor("#FF5252")   // red   — destructive
        R.id.app_clear -> Color.parseColor("#FFA726")    // amber — caution
        R.id.app_stop -> Color.parseColor("#42A5F5")     // blue  — neutral
        R.id.app_shortcut -> Color.parseColor("#66BB6A") // green — positive
        else -> Color.WHITE
    }

    /**
     * Returns the theme's default popup background drawable so the popup
     * keeps its "default" chrome. Falls back to a rounded dark surface if
     * the theme doesn't expose one.
     */
    private fun resolveDefaultPopupBackground() = run {
        val attrs = intArrayOf(android.R.attr.popupBackground)
        val ta = requireContext().obtainStyledAttributes(attrs)
        val resId = ta.getResourceId(0, 0)
        ta.recycle()

        if (resId != 0) {
            requireContext().getDrawable(resId)
        } else {
            GradientDrawable().apply {
                setColor(Color.parseColor("#2E2E2E"))
                cornerRadius = dp(8).toFloat()
            }
        }
    }

    /**
     * Preserves all previous PopupMenu click-handling logic.
     */
    private fun handleMenuAction(itemId: Int, data: AppInfo) {
        when (itemId) {
            R.id.app_remove -> {
                if (data.isXpModule) {
                    toast(R.string.uninstall_module_toast)
                } else {
                    unInstallApk(data)
                }
            }
            R.id.app_clear -> clearApk(data)
            R.id.app_stop -> stopApk(data)
            R.id.app_shortcut -> ShortcutUtil.createShortcut(requireContext(), userID, data)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun initData() {
        viewBinding.stateView.showLoading()
        viewModel.getInstalledApps(userID)
        viewModel.appsLiveData.observe(viewLifecycleOwner) {

            if (it != null) {
                mAdapter.setItems(it)
                if (it.isEmpty()) {
                    viewBinding.stateView.showEmpty()
                } else {
                    viewBinding.stateView.showContent()
                }
            }
        }

        viewModel.resultLiveData.observe(viewLifecycleOwner) {
            if (!TextUtils.isEmpty(it)) {
                hideLoading()
                requireContext().toast(it)
                viewModel.getInstalledApps(userID)
                scanUser()
            }
        }

        viewModel.launchLiveData.observe(viewLifecycleOwner) {
            it?.run {
                hideLoading()
                if (!it) {
                    toast(R.string.start_fail)
                }
            }
        }

        viewModel.updateSortLiveData.observe(viewLifecycleOwner) {
            if (this::mAdapter.isInitialized) {
                viewModel.updateApkOrder(userID, mAdapter.getItems())
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.resultLiveData.value = null
        viewModel.launchLiveData.value = null
    }

    private fun unInstallApk(info: AppInfo) {
        MaterialDialog(requireContext()).show {
            title(R.string.uninstall_app)
            message(text = getString(R.string.uninstall_app_hint, info.name))
            positiveButton(R.string.done) {
                showLoading()
                viewModel.unInstall(info.packageName, userID)
            }
            negativeButton(R.string.cancel)
        }
    }

    /**
     * 强行停止软件
     * @param info AppInfo
     */
    private fun stopApk(info: AppInfo) {
        MaterialDialog(requireContext()).show {
            title(R.string.app_stop)
            message(text = getString(R.string.app_stop_hint, info.name))
            positiveButton(R.string.done) {
                BlackBoxCore.get().stopPackage(info.packageName, userID)
                toast(getString(R.string.is_stop, info.name))
            }
            negativeButton(R.string.cancel)
        }
    }

    /**
     * 清除软件数据
     * @param info AppInfo
     */
    private fun clearApk(info: AppInfo) {
        MaterialDialog(requireContext()).show {
            title(R.string.app_clear)
            message(text = getString(R.string.app_clear_hint, info.name))
            positiveButton(R.string.done) {
                showLoading()
                viewModel.clearApkData(info.packageName, userID)
            }
            negativeButton(R.string.cancel)
        }
    }


    fun installApk(source: String) {
        showLoading()
        viewModel.install(source, userID)
    }


    private fun scanUser() {
        (requireActivity() as MainActivity).scanUser()
    }

    private fun showLoading() {
        Log.d("nfh", "AppsFragment.showLoading")
        if (requireActivity() is LoadingActivity) {
            (requireActivity() as LoadingActivity).showLoading()
        }
    }


    private fun hideLoading() {
        Log.d("nfh", "AppsFragment.hideLoading")
        if (requireActivity() is LoadingActivity) {
            (requireActivity() as LoadingActivity).hideLoading()
        }
    }


    companion object {
        fun newInstance(userID: Int): AppsFragment {
            val fragment = AppsFragment()
            val bundle = bundleOf("userID" to userID)
            fragment.arguments = bundle
            return fragment
        }
    }
}
