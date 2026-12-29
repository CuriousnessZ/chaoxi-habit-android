package cn.edufy.daily.ui

import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import cn.edufy.daily.Poem
import cn.edufy.daily.ReadingState
import cn.edufy.daily.ReadingViewModel

class ReadingActivity : ComponentActivity() {
    private val vm: ReadingViewModel by viewModels()
    private lateinit var scroll: ScrollView
    private val navy = 0xFF354580.toInt()
    private val ice = 0xFFE8EBF9.toInt()
    private var online = true
    private var library = false
    private var opened: Poem? = null
    private var selectedId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        online = savedInstanceState?.getBoolean("online") ?: true
        library = savedInstanceState?.getBoolean("library") ?: false
        selectedId = savedInstanceState?.getString("selected")
        scroll = ScrollView(this).apply {
            setBackgroundColor(Colors.paper)
            isVerticalScrollBarEnabled = false
            isFillViewport = true
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        onBackPressedDispatcher.addCallback(this) { back() }
        vm.state.observe(this) { render(it) }
        vm.message.observe(this) {
            if (it != null) {
                Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
                vm.message.value = null
            }
        }
    }

    override fun onResume() { super.onResume(); vm.resume() }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("online", online)
        outState.putBoolean("library", library)
        outState.putString("selected", opened?.id)
        super.onSaveInstanceState(outState)
    }

    private fun move(toLibrary: Boolean, poem: Poem? = null) {
        library = toLibrary
        opened = poem
        selectedId = poem?.id
        scroll.scrollTo(0, 0)
        render(vm.state.value!!)
    }

    private fun back() {
        when {
            opened != null -> move(true)
            library -> move(false)
            else -> finish()
        }
    }

    private fun render(state: ReadingState) {
        if (opened == null && selectedId != null) opened = state.saved.find { it.id == selectedId }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            inset(18, 16)
            header(if (library) "我的收藏" else "联网阅读", ::back) {
                if (!library) label("收藏 " + state.saved.size, 15, navy, true).apply {
                    inset(13, 12)
                    surface(ice, 16) { move(true) }
                }
            }
            if (library && opened == null) {
                if (state.saved.isEmpty()) {
                    label("暂无收藏", 21, bold = true, top = 40)
                    caption("在阅读页收藏诗句或整首唐诗，断网时也能在这里回看。")
                    action("返回每日阅读", 20, navy) { move(false) }
                } else {
                    caption("共 " + state.saved.size + " 条，内容已保存在这台设备上。", 20)
                    for (book in state.saved) group(top = 14) {
                        surface(Colors.white, 20) { move(true, book) }
                        inset(18)
                        label(book.title, 19, navy, true)
                        caption(book.author + "    " + book.lines.first(), 8)
                    }
                }
            } else {
                if (!library) group(row = true, top = 13) {
                    fun tab(title: String, isLive: Boolean) {
                        group(weight = 1f, start = if (isLive) 0 else 8) {
                            val active = online == isLive
                            action(title, 0, if (active) navy else Colors.white,
                                if (active) Colors.white else navy) {
                                online = isLive
                                scroll.scrollTo(0, 0)
                                render(vm.state.value!!)
                            }
                        }
                    }
                    tab("在线诗句", true)
                    tab("每日唐诗", false)
                }
                if (!library && online) {
                    livePanel(state)
                } else if (!library) group(row = true, top = 15) {
                    label(state.status, 13, Colors.muted, weight = 1f)
                    if (state.fetching) place(ProgressBar(context), 28, 28)
                    else label("刷新诗集", 14, navy, true).apply {
                        inset(10, 12)
                        surface(ice, 16) { vm.refresh() }
                    }
                }
                val poem = if (library) opened else if (online) state.live?.poem else state.poem
                if (poem != null) poemPage(poem, state)
                else if (!library && !online && !state.fetching) action("重新获取", 22, navy) { vm.refresh() }
            }
        }
        scroll.removeAllViews()
        scroll.addView(page)
    }

    private fun LinearLayout.livePanel(state: ReadingState) {
        val receipt = state.live
        val failed = state.requestFailed
        group(top = 12) {
            surface(if (failed) 0xFFFFEBD9.toInt() else Colors.mint, 18)
            inset(15, 12)
            group(row = true) {
                val status = when {
                    state.requesting -> "正在联网取句…"
                    failed -> "联网失败，请检查网络"
                    state.repeated -> "请求成功 · 接口返回相同诗句"
                    receipt != null -> "联网成功  ·  HTTP " + receipt.code
                    else -> "等待联网"
                }
                label(status, 15, if (failed) Colors.danger else Colors.green, true, weight = 1f)
                if (state.requesting) place(ProgressBar(context), 24, 24)
                else if (receipt != null && !failed) label(receipt.time, 14, Colors.green, true)
            }
            val detail = when {
                state.requesting -> "正在请求远程诗词接口"
                failed && receipt == null -> "暂未获取诗句，可先查看本机收藏。"
                failed -> "未获取新诗句，下方保留上次结果。"
                receipt != null -> "来源  " + receipt.source
                else -> "点按下方按钮获取诗句"
            }
            label(detail, 13, Colors.ink, top = 4)
        }
        if (!state.requesting) {
            action(if (failed || receipt == null) "重新联网获取" else "联网换一句", 10,
                Colors.green, Colors.white) { vm.requestLine() }
        }
    }

    private fun LinearLayout.poemPage(poem: Poem, state: ReadingState) {
        val excerpt = poem.id.startsWith("line:")
        val saved = state.saved.any { it.id == poem.id }
        group(top = 16) {
            surface(Colors.white, 22)
            inset(17, 20)
            gravity = Gravity.CENTER_HORIZONTAL
            label(when {
                library -> "本机收藏"
                excerpt && (state.requestFailed || state.requesting) -> "上次获取的诗句"
                excerpt -> "诗词摘句"
                else -> "唐诗三百首"
            }, 13, navy, true)
            label(poem.title, 22, Colors.ink, true, top = 13).gravity = Gravity.CENTER
            caption((if (excerpt) "" else "唐  ·  ") + poem.author, 7)
            label(poem.lines.joinToString("\n"), 17, Colors.ink, top = 21).apply {
                gravity = Gravity.CENTER
                setLineSpacing(dp(8).toFloat(), 1.12f)
            }
            action(if (saved) "已收藏 · 取消收藏" else if (excerpt) "收藏诗句" else "收藏本诗", 18, ice, navy) { vm.favorite(poem) }
        }
        if (!library && !online) group(row = true, top = 13) {
            group(weight = 1f) { action("回到今日", 0, Colors.white, navy) { vm.next(true) } }
            group(weight = 1f, start = 10) { action("再读一首", 0, Colors.white, navy) { vm.next() } }
        }
        if (state.checked) {
            action("今日阅读已打卡", 15, Colors.mint, Colors.green) { finish() }
        } else {
            action("读完了，记录今日阅读", 15, navy) {
                AlertDialog.Builder(context).setTitle("完成今天的阅读？")
                    .setMessage("为“每日阅读”打卡。若还没有这项习惯，会自动创建，每天只记一次。")
                    .setNegativeButton("取消", null).setPositiveButton("确认打卡") { _, _ -> vm.complete() }.show()
            }
        }
        if (!excerpt) caption("诗文来源   chinese-poetry 开源诗集", 16)
        else if (!library) caption("在线诗句来自今日诗词或一言诗词接口。", 12)
    }
}
