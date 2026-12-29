package cn.edufy.daily.ui

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import cn.edufy.daily.DailyState
import cn.edufy.daily.DailyViewModel

internal enum class Screen { HOME, DETAIL, EDITOR, REMINDER }

class MainActivity : ComponentActivity() {
    private val vm: DailyViewModel by viewModels()
    private lateinit var scroll: ScrollView
    private var screen = Screen.HOME
    private var selected: Long? = null
    private var draft = Draft()
    private var restoredY: Int? = null
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) message("通知未开启，你仍可在首页查看待办。")
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let {
            screen = Screen.valueOf(it.getString("screen") ?: Screen.HOME.name)
            selected = it.getLong("habit", -1).takeIf { id -> id >= 0 }
            draft = Draft(it.getString("name").orEmpty(), it.getInt("color", Colors.green))
            restoredY = it.getInt("scroll")
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        scroll = ScrollView(this).apply {
            setBackgroundColor(Colors.paper)
            isVerticalScrollBarEnabled = false
            isFillViewport = true
        }
        setContentView(scroll)
        WindowCompat.getInsetsController(window, scroll).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val space = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            view.setPadding(space.left, space.top, space.right, space.bottom)
            insets
        }
        onBackPressedDispatcher.addCallback(this) { back() }
        vm.state.observe(this) { render() }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
        // Reflect changes made in notification settings, even without data changes.
        if (screen == Screen.REMINDER || screen == Screen.HOME) render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen.name)
        outState.putLong("habit", selected ?: -1L)
        outState.putString("name", draft.name)
        outState.putInt("color", draft.color)
        outState.putInt("scroll", scroll.scrollY)
        super.onSaveInstanceState(outState)
    }

    private fun back() {
        when {
            screen == Screen.HOME -> finish()
            screen == Screen.EDITOR && selected != null -> navigate(Screen.DETAIL, selected)
            else -> navigate(Screen.HOME)
        }
    }

    private fun navigate(target: Screen, id: Long? = null) {
        if (isFinishing || isDestroyed) return
        if (screen == Screen.EDITOR) {
            WindowCompat.getInsetsController(window, scroll).hide(WindowInsetsCompat.Type.ime())
        }
        if (target == Screen.EDITOR) {
            val habit = vm.state.value?.habits?.find { it.id == id }
            draft = if (habit == null) Draft() else Draft(habit.name, habit.color)
        }
        screen = target
        selected = id
        restoredY = 0
        render()
    }

    private fun render() {
        val state = vm.state.value ?: return
        val y = restoredY ?: scroll.scrollY
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val x = dp(if (resources.configuration.screenWidthDp < 360) 14 else 20)
            setPadding(x, dp(16), x, dp(34))
            when {
                state.loading -> {
                    gravity = Gravity.CENTER
                    place(ProgressBar(context), 42, 42)
                    caption("正在读取习惯…")
                }
                state.error != null -> {
                    label("暂时无法读取记录", 21, bold = true)
                    caption(state.error.orEmpty())
                    action("重试") { vm.refresh() }
                }
                else -> drawPage(state)
            }
        }
        scroll.removeAllViews()
        scroll.addView(page)
        if (!state.loading) {
            restoredY = null
            scroll.post { if (page.parent == scroll) scroll.scrollTo(0, y) }
        }
    }

    private fun LinearLayout.drawPage(state: DailyState) {
        val item = state.habits.find { it.id == selected }
        if (selected != null && item == null) {
            label("没有找到这个习惯", 20, bold = true)
            action("返回首页") { navigate(Screen.HOME) }
            return
        }
        when (screen) {
            Screen.HOME -> home(state, vm, notificationsAllowed(), ::navigate, ::openReport)
            Screen.DETAIL -> if (item != null) {
                detail(state, item, vm, ::back) { navigate(Screen.EDITOR, item.id) }
            }
            Screen.EDITOR -> editor(item, draft, ::back,
                save = {
                    val editing = selected
                    vm.saveHabit(editing, draft.name.trim(), draft.color) {
                        if (screen == Screen.EDITOR && editing == selected) back()
                    }
                },
                delete = {
                    if (item != null) vm.deleteHabit(item.id)
                    navigate(Screen.HOME)
                }
            )
            Screen.REMINDER -> reminderSettings(
                state.reminder, vm, notificationsAllowed(), ::back, ::askPermission, ::openSettings
            )
        }
    }

    private fun notificationsAllowed(): Boolean {
        val manager = NotificationManagerCompat.from(this)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel("daily-reminder")?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun askPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            message("请在系统设置中允许通知。")
        }
    }

    private fun openSettings() {
        try {
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            if (fallback.resolveActivity(packageManager) != null) startActivity(fallback)
            else message("请前往手机设置，打开朝夕打卡的通知。")
        }
    }

    private fun openReport() {
        try {
            val component = ComponentName("cn.edufy.week", "cn.edufy.week.MainActivity")
            startActivity(Intent.makeMainActivity(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            message("请先安装“七日笺”周报应用。")
        } catch (_: SecurityException) {
            message("无法打开周报，请检查安装版本。")
        }
    }

    private fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
}
