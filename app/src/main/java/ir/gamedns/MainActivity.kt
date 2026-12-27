package ir.gamedns

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.concurrent.thread

private val BG = Color.rgb(13, 18, 33)
private val CARD = Color.rgb(29, 38, 58)

class Profile(val name: String, val note: String, val ips: List<String>)   // empty ips = smart auto

class MainActivity : Activity() {
    private lateinit var body: LinearLayout
    private var tab = 0
    private lateinit var nav: NavBar
    private var chosen = "هوشمند"
    private var busy = false
    private var shownOn = false
    private var pending: Profile? = null
    private val pings = HashMap<String, Long?>()
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { if (tab != 1 && (DnsVpnService.connected || shownOn)) render(); handler.postDelayed(this, 1500) }
    }

    private fun profiles() = listOf(
        Profile("هوشمند", "دو سرور برتر هم‌زمان", emptyList()),
        Profile("گیمینگ", "Cloudflare و Google", listOf("1.1.1.1", "8.8.8.8")),
        *SERVERS.map { Profile(it.name, "عمومی", listOf(it.ip, it.ip2)) }.toTypedArray(),
        Profile("الکترو", "رفع محدودیت", listOf("78.157.42.100", "78.157.42.101")),
        Profile("شکن", "رفع محدودیت", listOf("178.22.122.100", "185.51.200.2")),
        Profile("رادار گیم", "فقط اینترنت ایران", listOf("10.202.10.10", "10.202.10.11")),
        Profile("۴۰۳", "فقط اینترنت ایران", listOf("10.202.10.202", "10.202.10.102")),
        Profile("ضد تبلیغ", "AdGuard", listOf("94.140.14.14", "94.140.15.15")),
        Profile("خانواده", "فیلتر محتوای نامناسب", listOf("1.1.1.3", "1.0.0.3"))
    ) + Store.load(this).map { s -> Profile(s.name, "خصوصی", listOf(s.ip, s.ip2).filter { it.isNotEmpty() }) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun add(v: View, height: Int = -2) =
        body.addView(v, LinearLayout.LayoutParams(-1, height).apply { topMargin = dp(10) })

    private fun glass(fill: Int, stroke: Int, radius: Int = 22) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke)
    }

    private fun card(text: String, edge: Int = VIOLET, face: Int = CARD, onClick: (() -> Unit)? = null) = TextView(this).apply {
        this.text = text; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setPadding(dp(14), dp(16), dp(14), dp(16)); setLineSpacing(dp(4).toFloat(), 1f)
        val shape = glass(if (face == CARD) Color.argb(24, 255, 255, 255) else face,
            if (edge == VIOLET) Color.argb(40, 255, 255, 255) else edge)
        if (onClick == null) background = shape else {
            background = android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Color.argb(60, 255, 255, 255)), shape, null)
            setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); onClick() }
            setOnTouchListener { v, e ->
                val down = e.action == android.view.MotionEvent.ACTION_DOWN
                if (down || e.action == android.view.MotionEvent.ACTION_UP || e.action == android.view.MotionEvent.ACTION_CANCEL)
                    v.animate().scaleX(if (down) 0.96f else 1f).scaleY(if (down) 0.96f else 1f).setDuration(120).start()
                false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkUpdate(this)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(18)) }
        nav = NavBar(this) { tab = it; render() }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            fitsSystemWindows = true
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(38, 24, 84), BG, Color.rgb(8, 36, 52)))
            addView(ScrollView(context).apply { addView(body); isVerticalScrollBarEnabled = false }, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(nav, LinearLayout.LayoutParams(-1, dp(68)).apply { setMargins(dp(20), dp(6), dp(20), dp(14)) })
        })
    }

    override fun onResume() { super.onResume(); handler.post(tick) }
    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }

    private fun render() {
        body.removeAllViews()
        nav.current = tab
        val live = DnsVpnService.connected
        body.addView(TextView(this).apply {
            text = if (live) "🟢  KORA • ${DnsVpnService.name}" else "⚪  KORA • قطع"
            textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(dp(22), dp(10), dp(22), dp(10)); background = glass(Color.BLACK, Color.argb(50, 255, 255, 255), 30)
        }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(6) })
        val on = DnsVpnService.connected
        shownOn = on
        val stats = DnsVpnService
        val avg = synchronized(stats.times) { if (stats.times.isEmpty()) "-" else "${stats.times.average().toInt()} ms" }
        when (tab) {
            0 -> {
                add(Ring(this).apply {
                    this.on = on; title = if (busy) "در حال تست…" else if (on) "وصل است" else "وصل شو"
                    setOnClickListener { if (!busy) toggle() }
                }, dp(270))
                pair(card("پروفایل\n${if (on) stats.name else chosen}") { tab = 1; render() }, card("پاسخ DNS\n$avg"))
                val mins = (android.os.SystemClock.elapsedRealtime() - stats.since) / 60000
                pair(card("مدت اتصال\n${if (on) "$mins دقیقه" else "-"}"), card("جواب از حافظه\n${stats.cached}"))
                val row = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), dp(14), dp(18), dp(14))
                    background = glass(Color.argb(24, 255, 255, 255), Color.argb(40, 255, 255, 255))
                    addView(TextView(context).apply { text = "قفل DNS\nیک سرور ثابت"; textSize = 15f; setTextColor(Color.WHITE) }, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(Toggle(context, stats.locked), LinearLayout.LayoutParams(dp(52), dp(30)))
                }
                add(row)
                row.setOnClickListener {
                    stats.locked = !stats.locked
                    if (DnsVpnService.connected) profiles().find { it.name == stats.name }?.let { go(it) }
                    handler.postDelayed({ render() }, 200)
                }
                if (on) add(card("سرور فعال: ${stats.upstreams.joinToString("  ")}"))
                pair(card("کانال تلگرام", VIOLET) { open("https://t.me/persiangame_fa") }, card("خرید DNS خصوصی", VIOLET) { openBot() })
            }
            1 -> {
                add(card(if (busy) "در حال تست…" else "تست پینگ") { if (!busy) testAll {} })
                for (p in profiles()) {
                    val ms = p.ips.mapNotNull { pings[it] }.minOrNull()
                    val selected = chosen == p.name
                    val v = card("${p.name}  ${ms?.let { "$it ms" } ?: ""}\n${p.note}", if (selected) CYAN else VIOLET, if (selected) Color.rgb(30, 70, 110) else CARD) {
                        chosen = p.name
                        if (DnsVpnService.connected && !busy) go(p)
                        render()
                    }
                    if (p.note == "خصوصی") v.setOnLongClickListener { remove(p.name); true }
                    add(v)
                }
                add(card("خرید DNS خصوصی از ربات تلگرام", VIOLET) { openBot() })
                add(card("وارد کردن DNS خریداری‌شده") { addDialog() })
            }
            else -> synchronized(stats.times) {
                add(card("درخواست‌ها: ${stats.total}    بی‌پاسخ: ${stats.failed}"))
                add(card("میانگین پاسخ: $avg"))
                add(card("جواب فوری از حافظه: ${stats.cached}"))
                add(Chart(this, stats.times.toList()), dp(160))
                stats.wins.forEach { (ip, n) -> add(card("$ip  زودتر جواب داد: $n بار")) }
            }
        }
    }

    private fun testAll(then: () -> Unit) {
        busy = true; render()
        val ips = (SERVERS.map { it.ip } + profiles().flatMap { it.ips }).distinct()
        thread {
            val pool = java.util.concurrent.Executors.newFixedThreadPool(12)
            val result = ips.map { ip -> ip to pool.submit<Long?> { test(ip) } }.map { it.first to it.second.get() }
            pool.shutdown()
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                result.forEach { pings[it.first] = it.second }
                busy = false; render(); then()
            }
        }
    }

    /** Starts the service, or switches servers live if it is already running. */
    private fun go(p: Profile) {
        var ips = p.ips
        if (ips.isEmpty()) ips = SERVERS.map { it.ip }.filter { pings[it] != null }.sortedBy { pings[it] }.take(2)
        if (DnsVpnService.locked) ips = ips.sortedBy { pings[it] ?: Long.MAX_VALUE }.take(1)
        if (ips.isEmpty()) { testAll { if (pings.values.any { it != null }) go(p) else toast("هیچ سروری جواب نداد") }; return }
        startService(Intent(this, DnsVpnService::class.java).putExtra("ips", ips.toTypedArray()).putExtra("name", p.name))
    }

    private fun toggle() {
        if (DnsVpnService.connected) {
            startService(Intent(this, DnsVpnService::class.java))
            handler.postDelayed({ render() }, 400)
        } else testAll {
            pending = profiles().find { it.name == chosen } ?: profiles()[0]
            val ask = VpnService.prepare(this)
            if (ask != null) startActivityForResult(ask, 1) else connect()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode == RESULT_OK) connect()
    }

    private fun connect() { val p = pending ?: return; askJoin { go(p) } }

    /** Invites the user to the channel on the first 25 connections; never required. */
    private fun askJoin(next: () -> Unit) {
        val prefs = getSharedPreferences("join", MODE_PRIVATE)
        val count = prefs.getInt("count", 0)
        if (count >= 25) return next()
        prefs.edit().putInt("count", count + 1).apply()
        val d = android.app.Dialog(this)
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(20), dp(20), dp(20), dp(28)); background = glass(Color.rgb(36, 34, 64), CYAN, 30)
        }
        box.addView(ImageView(this).apply { setImageResource(R.drawable.logo) }, LinearLayout.LayoutParams(-1, dp(96)))
        box.addView(card("به خانواده‌ی Persian Game بپیوند!\nخبرها، آموزش‌ها و پیشنهادهای ویژه").apply { background = null; textSize = 18f })
        box.addView(card("عضویت در کانال", CYAN, Color.rgb(0, 140, 190)) { d.dismiss(); next(); open("https://t.me/persiangame_fa") })
        box.addView(card("بعداً") { d.dismiss(); next() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        d.setContentView(box, android.view.ViewGroup.LayoutParams(dp(300), -2))
        d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        d.setCancelable(false); d.show()
        box.scaleX = 0.6f; box.scaleY = 0.6f; box.rotationX = 35f
        box.animate().scaleX(1f).scaleY(1f).rotationX(0f).setDuration(450)
            .setInterpolator(android.view.animation.OvershootInterpolator()).start()
    }

    private fun open(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (e: Exception) { toast(url) }
    }

    private fun pair(a: View, b: View) = add(LinearLayout(this).apply {
        addView(a, LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(10) })
        addView(b, LinearLayout.LayoutParams(0, -1, 1f))
    })

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun openBot() {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/persiangame_store_bot"))) }
        catch (e: Exception) { toast("آیدی ربات: @persiangame_store_bot") }
    }

    private fun addDialog() {
        fun field(h: String) = EditText(this).apply { hint = h; setSingleLine() }
        val name = field("اسم"); val ip = field("DNS اول"); val ip2 = field("DNS دوم (اختیاری)")
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(name); addView(ip); addView(ip2) }
        val d = AlertDialog.Builder(this).setTitle("DNS خصوصی").setView(form)
            .setPositiveButton("ذخیره", null).setNegativeButton("لغو", null).show()
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val a = ip.text.toString().trim(); val b = ip2.text.toString().trim()
            if (profiles().any { it.name == name.text.toString().trim() }) name.error = "این اسم تکراری است"
            else if (!Store.isIPv4(a)) ip.error = "آدرس درست نیست"
            else if (b.isNotEmpty() && !Store.isIPv4(b)) ip2.error = "آدرس درست نیست"
            else {
                val n = name.text.toString().replace("|", " ").trim().ifEmpty { a }
                Store.save(this, Store.load(this) + Server(n, a, b, true))
                d.dismiss(); render()
            }
        }
    }

    private fun remove(n: String) {
        AlertDialog.Builder(this).setMessage("«$n» حذف شود؟")
            .setPositiveButton("حذف") { _, _ -> Store.save(this, Store.load(this).filter { it.name != n }); render() }
            .setNegativeButton("لغو", null).show()
    }
}
