package ir.gamedns

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Put your Worker address here. */
private const val VERSION_URL = "https://kora-version.wolf-id-clashroyale.workers.dev/"

/** Blocks retired versions. If the server is unreachable, the last saved answer is used. */
fun checkUpdate(a: Activity) {
    val prefs = a.getSharedPreferences("update", Context.MODE_PRIVATE)
    @Suppress("DEPRECATION")
    val current = a.packageManager.getPackageInfo(a.packageName, 0).versionCode
    var shown = false
    fun block() {
        if (shown || a.isFinishing || current >= prefs.getInt("min", 0)) return
        shown = true
        val d = AlertDialog.Builder(a).setTitle("نسخه‌ی قدیمی")
            .setMessage("برای ادامه، نسخه‌ی جدید را نصب کن.")
            .setCancelable(false).setPositiveButton("دریافت", null).show()
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prefs.getString("url", "")))) }
            catch (e: Exception) { }
        }
    }
    block()
    thread {
        try {
            val c = URL(VERSION_URL).openConnection() as HttpURLConnection
            c.connectTimeout = 4000; c.readTimeout = 4000
            val json = JSONObject(c.inputStream.bufferedReader().readText())
            prefs.edit().putInt("min", json.getInt("min")).putString("url", json.getString("url")).apply()
            a.runOnUiThread { block() }
        } catch (e: Exception) { }
    }
}
