package com.ss.shami
import android.Manifest
import android.app.Activity
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = getSharedPreferences("p", 0)
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 60, 40, 40) }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }.also { l.addView(it) }
        l.addView(TextView(this).apply { text = "SS Shami AI Agent"; textSize = 24f; gravity = Gravity.CENTER })
        val key = EditText(this).apply { hint = "Claude API key (sk-ant-...)"; setText(p.getString("key", "")) }
        l.addView(key)
        val en = Switch(this).apply { text = "English mode (off = Bangla)"; isChecked = p.getBoolean("en", false) }
        l.addView(en)
        btn("Save settings") { p.edit().putString("key", key.text.toString().trim()).putBoolean("en", en.isChecked).apply(); toast("Saved") }
        btn("1. Give permissions") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE, Manifest.permission.SEND_SMS,
                Manifest.permission.READ_CONTACTS, Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        btn("2. App info (Allow restricted settings, Auto-start, Battery)") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        btn("3. Turn ON Accessibility (SS Shami)") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        btn("4. Allow 'Display over other apps'") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        btn("5. Battery: No restrictions") { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        btn("START AGENT + 🎤 BOLUN") {
            p.edit().putString("key", key.text.toString().trim()).putBoolean("en", en.isChecked).apply()
            startForegroundService(Intent(this, AgentService::class.java).setAction(AgentService.LISTEN))
        }
        setContentView(ScrollView(this).apply { addView(l) })
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
