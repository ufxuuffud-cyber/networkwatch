package com.example.networkwatch

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var out: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        out = findViewById(R.id.resultText)
        findViewById<Button>(R.id.btnScan).setOnClickListener { scan() }
        findViewById<Button>(R.id.btnUsage).setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    private fun scan() {
        out.text = getString(R.string.scanning)
        lifecycleScope.launch {
            val prefix = NetworkScanner.localSubnetPrefix(this@MainActivity)
            if (prefix == null) {
                out.text = getString(R.string.no_wifi)
                return@launch
            }

            val devices = withContext(Dispatchers.IO) {
                NetworkScanner.scan(this@MainActivity, prefix)
            }
            val usage = withContext(Dispatchers.IO) { UsageHelper.topApps(this@MainActivity) }
            val wifi = withContext(Dispatchers.IO) { UsageHelper.wifiBytesToday(this@MainActivity) }

            val sb = StringBuilder()
            sb.append("الأجهزة المتصلة (${devices.size}):\n\n")
            devices.forEach { d ->
                if (d.isNew) sb.append("🆕 جهاز جديد!\n")
                sb.append("IP: ${d.ip}\nMAC: ${d.mac}\nالاسم: ${d.name}\n\n")
            }

            sb.append("📶 استهلاك الـ Wi-Fi لتليفونك النهارده: ")
            sb.append(if (wifi < 0) "غير متاح\n" else "%.1f MB\n".format(wifi / 1048576.0))

            sb.append("\n📊 أكتر التطبيقات استخدامًا (آخر 24 ساعة):\n")
            if (usage.isEmpty()) {
                sb.append("مفيش بيانات. فعّل صلاحية استهلاك التطبيقات من الزرار اللي فوق.\n")
            }
            usage.forEach { sb.append("• ${it.name}: ${it.minutes} دقيقة\n") }

            out.text = sb.toString()
        }
    }
}
