package com.ss.shami
import android.content.*
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.*
import android.telephony.SmsManager
import org.json.JSONObject

object Actions {
    val BLOCK = listOf("bkash", "nagad", "rocket", "upay", "bank", "paypal", "wallet", "payment", "binance",
        "বিকাশ", "নগদ", "ব্যাংক", "ব্যাংকিং", "পেমেন্ট")
    fun blocked(s: String) = BLOCK.any { s.contains(it, true) }

    private fun go(c: Context, i: Intent): String { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(i); return "ok" }

    fun exec(c: Context, j: JSONObject): String {
        val a = j.optString("action"); val x = j.optString("arg"); val y = j.optString("arg2")
        val s = AccessSvc.inst
        return try {
            when (a) {
                "open_app" -> {
                    val pm = c.packageManager
                    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    val ri = pm.queryIntentActivities(i, 0).firstOrNull { it.loadLabel(pm).toString().contains(x, true) } ?: return "app not found"
                    if (blocked(ri.loadLabel(pm).toString() + ri.activityInfo.packageName)) return "BLOCKED: banking/payment app"
                    go(c, pm.getLaunchIntentForPackage(ri.activityInfo.packageName)!!)
                }
                "call" -> go(c, Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(x))))
                "call_name" -> {
                    val cur = c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME), null, null, null)
                    var num: String? = null
                    cur?.use { while (it.moveToNext()) if (it.getString(1).contains(x, true)) { num = it.getString(0); break } }
                    if (num == null) "contact not found" else go(c, Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(num))))
                }
                "sms" -> { c.getSystemService(SmsManager::class.java).sendTextMessage(x, null, y, null, null); "sms sent" }
                "whatsapp" -> go(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${x.filter { it.isDigit() }}?text=${Uri.encode(y)}")))
                "url" -> go(c, Intent(Intent.ACTION_VIEW, Uri.parse(x)))
                "flashlight" -> {
                    val cm = c.getSystemService(CameraManager::class.java)
                    cm.setTorchMode(cm.cameraIdList[0], x == "on"); "ok"
                }
                "alarm" -> {
                    val p = x.split(":")
                    go(c, Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, p[0].trim().toInt())
                        .putExtra(AlarmClock.EXTRA_MINUTES, p[1].trim().toInt()).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                }
                "volume" -> {
                    val am = c.getSystemService(AudioManager::class.java)
                    repeat(3) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (x == "up") AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0) }; "ok"
                }
                "wifi_panel" -> go(c, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                "bluetooth_settings" -> go(c, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                "settings" -> go(c, Intent(Settings.ACTION_SETTINGS))
                "tap_text" -> if (s?.tapText(x) == true) "tapped" else "text not found"
                "tap_xy" -> { s?.tap(x.toFloat(), y.toFloat()); "ok" }
                "type" -> if (s?.type(x) == true) "typed" else "no input field focused (tap it first)"
                "enter" -> if (s?.enter() == true) "ok" else "failed"
                "scroll_down" -> { s?.scroll(true); "ok" }
                "scroll_up" -> { s?.scroll(false); "ok" }
                "back" -> { s?.global(AccessibilityServiceBack); "ok" }
                "home" -> { s?.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME); "ok" }
                "recents" -> { s?.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS); "ok" }
                "notifications" -> { s?.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS); "ok" }
                "quick_settings" -> { s?.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS); "ok" }
                "screenshot" -> { s?.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT); "ok" }
                "lock" -> { s?.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN); "ok" }
                "wait" -> { Thread.sleep(2000); "ok" }
                "done", "ask" -> "ok"
                else -> "unknown action"
            }
        } catch (e: Exception) { "error: ${e.message}" }
    }
    private const val AccessibilityServiceBack = android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
}
