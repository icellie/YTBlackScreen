package com.example.ytblackscreen

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        val btnOverlayPerm = Button(this).apply {
            text = "1. Разрешить отображение поверх окон"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "Разрешение уже выдано", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnAccessibilityPerm = Button(this).apply {
            text = "2. Включить службу в Спец. возможностях"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnLaunch = Button(this).apply {
            text = "3. Открыть YouTube и выключить экран"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity) || YouTubeMonitorService.instance == null) {
                    Toast.makeText(this@MainActivity, "Сначала выдайте оба разрешения!", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }

                val ytIntent = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                if (ytIntent != null) {
                    startActivity(ytIntent)
                    window.decorView.postDelayed({
                        YouTubeMonitorService.instance?.enableBlackScreen()
                    }, 1500)
                } else {
                    Toast.makeText(this@MainActivity, "YouTube не установлен", Toast.LENGTH_SHORT).show()
                }
            }
        }

        layout.addView(btnOverlayPerm)
        layout.addView(btnAccessibilityPerm)
        layout.addView(btnLaunch)
        setContentView(layout)
    }
}

