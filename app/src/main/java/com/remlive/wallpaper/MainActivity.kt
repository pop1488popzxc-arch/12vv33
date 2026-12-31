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
        window.statusBarColor = Color.rgb(17, 25, 45)
        window.navigationBarColor = Color.rgb(17, 25, 45)
        window.decorView.systemUiVisibility = 0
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
            text = "Уютная ночная комнатка, где Рем играет, отдыхает и занимается своими делами."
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
            text = "Рем играет за компьютером, слушает музыку, пьёт чай, читает, рисует, перекусывает и засыпает. Сцены меняются самостоятельно, а касания помогают выбрать занятие."
            textSize = 14f
            setTextColor(Color.rgb(205, 211, 224))
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        }
        val controlsTitle = TextView(this).apply {
            text = "Управление комнаткой"
            textSize = 15f
            setTextColor(Color.rgb(226, 218, 250))
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, dp(6))
        }
        val controls = TextView(this).apply {
            text = "Коснись Рем — она ответит сердечком.\nКровать: музыка или портативная игра; долгое нажатие — сон.\nОкно: перекур; долгое нажатие — смотреть дождь.\nСтолик: чай; долгое нажатие — рисовать в блокноте.\nРастение на полке — проверить листья."
            textSize = 13f
            setTextColor(Color.rgb(172, 190, 219))
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        val lockInfo = TextView(this).apply {
            text = "Версия 1.2.1 · Экран блокировки зависит от Android и прошивки телефона."
            textSize = 13f
            setTextColor(Color.rgb(145, 169, 199))
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        }
        root.addView(title, matchWrap())
        root.addView(subtitle, matchWrap())
        root.addView(install, matchWrap())
        root.addView(details, matchWrap())
        root.addView(controlsTitle, matchWrap())
        root.addView(controls, matchWrap())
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
