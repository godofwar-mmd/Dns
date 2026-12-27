package ir.gamedns

import android.app.Activity
import android.app.AlertDialog

/** Placeholder rewarded video. With the real SDK, call reward() only from its "rewarded" callback.
 *  If no ad can be loaded, call reward() too, so users are not locked out. */
fun showRewardedAd(activity: Activity, reward: () -> Unit) {
    AlertDialog.Builder(activity)
        .setTitle("۹۰ دقیقه اتصال")
        .setMessage("با دیدن یک ویدیوی تبلیغاتی، ۹۰ دقیقه وصل می‌مانی.")
        .setPositiveButton("دیدن ویدیو") { _, _ -> reward() }
        .setNegativeButton("لغو", null)
        .show()
}

/** Placeholder video shown after the connection is already closed. */
fun showDisconnectAd(activity: Activity) {
    if (activity.isFinishing) return
    AlertDialog.Builder(activity)
        .setTitle("اتصال قطع شد")
        .setMessage("ویدیوی تبلیغاتی اینجا نمایش داده می‌شود.")
        .setPositiveButton("بستن", null)
        .show()
}
