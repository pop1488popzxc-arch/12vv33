package com.remlive.wallpaper

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(26), dp(32), dp(26), dp(28))
            setBackgroundColor(Color.rgb(17, 25, 45))
        }
        val title = TextView(this).apply {
            text = "Комнатка Рем — живые обои"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Маленькая пиксельная Рем живёт своей жизнью."
            textSize = 16f
            setTextColor(Color.rgb(190, 218, 241))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(26))
        }
        val install = Button(this).apply {
            text = "Открыть комнатку и установить"
            textSize = 16f
            isAllCaps = false
            setOnClickListener { openWallpaperPreview() }
        }
        val details = TextView(this).apply {
            text = "Рем играет, пьёт чай, прибирается, читает и засыпает. Коснись комнаты, чтобы поздороваться. Сцены сменяются автоматически."
            textSize = 14f
            setTextColor(Color.rgb(205, 211, 224))
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        }
        val lockInfo = TextView(this).apply {
            text = "Экран блокировки зависит от версии Android и прошивки телефона."
            textSize = 13f
            setTextColor(Color.rgb(145, 169, 199))
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        }
        root.addView(title, matchWrap())
        root.addView(subtitle, matchWrap())
        root.addView(install, matchWrap())
        root.addView(details, matchWrap())
        root.addView(lockInfo, matchWrap())
        setContentView(root)
    }

    private fun openWallpaperPreview() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this@MainActivity, RemWallpaperService::class.java))
        }
        try { startActivity(intent) }
        catch (_: Exception) { startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}
