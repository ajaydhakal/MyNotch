package com.example.mynotch

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("mynotch_prefs", Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            scrollBarStyle = ScrollView.SCROLLBARS_INSIDE_OVERLAY
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 64, 56, 120)
        }

        layout.addView(TextView(this).apply {
            text = "MyNotch Settings"
            textSize = 22f
            setPadding(0, 0, 0, 24)
        })

        layout.addView(TextView(this).apply {
            text = "Choose what appears when you tap the notch (scroll down for all options & permissions):"
            textSize = 14f
            setPadding(0, 0, 0, 16)
        })

        val options = listOf(
            Triple("show_media", "Music controls bar (when playing)", true),
            Triple("show_play_pause", "Play / Pause shortcut (⏯)", false),
            Triple("show_vol_down", "Volume Down (🔉)", false),
            Triple("show_vol_up", "Volume Up (🔊)", false),
            Triple("show_ringer", "Mute / Vibrate / Ring toggle (🔔)", false),

            Triple("show_torch", "Flashlight (🔦)", true),
            Triple("show_snap", "Screenshot (📸)", true),
            Triple("show_lock", "Lock screen (🔒)", true),
            Triple("show_notifications", "Open Notification shade (🔔↓)", false),
            Triple("show_quick_settings", "Open Quick Settings (⚙️↓)", false),
            Triple("show_recents", "Recent apps (▢)", false),
            Triple("show_home", "Home button (⌂)", false),
            Triple("show_back", "Back button (◁)", false),
            Triple("show_split_screen", "Split screen (◧)", false),
            Triple("show_power_menu", "Power menu (⏻)", false),

            Triple("show_battery", "Battery % (🔋)", true),
            Triple("show_clock", "Current time (🕒)", false),
            Triple("show_battery_temp", "Battery temperature (🌡)", false),

            Triple("show_app_camera", "Launch Camera (📷)", false),
            Triple("show_app_calc", "Launch Calculator (🧮)", false)
        )

        for ((key, label, defaultVal) in options) {
            val cb = CheckBox(this).apply {
                text = label
                textSize = 15f
                isChecked = prefs.getBoolean(key, defaultVal)
                setPadding(12, 16, 0, 16)
                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean(key, checked).apply()
                }
            }
            layout.addView(cb)
        }

        layout.addView(TextView(this).apply {
            text = "\nSystem Permissions"
            textSize = 16f
            setPadding(0, 28, 0, 12)
        })

        layout.addView(Button(this).apply {
            text = "Open Accessibility Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        layout.addView(Button(this).apply {
            text = "Open Notification Access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        })

        scroll.addView(layout)
        setContentView(scroll)
    }
}
