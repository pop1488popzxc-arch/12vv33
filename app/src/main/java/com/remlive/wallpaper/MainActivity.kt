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
            text = "Рем — живые обои"
            textSize = 29f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Она уже ждёт тебя на экране."
            textSize = 17f
            setTextColor(Color.rgb(190, 218, 241))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(26))
        }
        val install = Button(this).apply {
            text = "Предпросмотр и установка"
            textSize = 16f
            isAllCaps = false
            setOnClickListener { openWallpaperPreview() }
        }
        val lockInfo = TextView(this).apply {
            text = "Для экрана блокировки: после предпросмотра нажми «Установить обои». Если телефон предложит выбор, выбери «Главный экран и экран блокировки». На некоторых версиях MIUI/HyperOS доступен только главный экран."
            textSize = 14f
            setTextColor(Color.rgb(205, 211, 224))
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        }
        val note = TextView(this).apply {
            text = "Анимация работает, пока живые обои активны. Коснись Рем на рабочем столе."
            textSize = 13f
            setTextColor(Color.rgb(145, 169, 199))
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        }

        root.addView(title, matchWrap())
        root.addView(subtitle, matchWrap())
        root.addView(install, matchWrap())
        root.addView(lockInfo, matchWrap())
        root.addView(note, matchWrap())
        setContentView(root)
    }

    private fun openWallpaperPreview() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this@MainActivity, RemWallpaperService::class.java)
            )
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
