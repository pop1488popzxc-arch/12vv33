package com.remlive.wallpaper

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        val title = TextView(this).apply {
            text = "Рем — живые обои"
            textSize = 26f
            gravity = Gravity.CENTER
        }
        val description = TextView(this).apply {
            text = "Рем уже здесь. Нажми кнопку ниже, чтобы открыть предпросмотр и установить её на экран."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 32)
        }
        val button = Button(this).apply {
            text = "Установить живые обои"
            setOnClickListener {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(
                        WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(this@MainActivity, RemWallpaperService::class.java)
                    )
                }
                startActivity(intent)
            }
        }

        layout.addView(title)
        layout.addView(description)
        layout.addView(button)
        setContentView(layout)
    }
}
