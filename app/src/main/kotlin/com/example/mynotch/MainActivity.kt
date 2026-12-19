package com.example.mynotch

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("mynotch_prefs", Context.MODE_PRIVATE)
        val density = resources.displayMetrics.density

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(Color.parseColor("#121212"))
        }

        val header = TextView(this).apply {
            text = "MyNotch Settings"
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding((20 * density).toInt(), (16 * density).toInt(), (20 * density).toInt(), (6 * density).toInt())
        }
        root.addView(header)

        val sub = TextView(this).apply {
            text = "Select options for the notch (scroll down for all 21 items & permissions):"
            textSize = 13f
            setTextColor(Color.parseColor("#B0B0B0"))
            setPadding((20 * density).toInt(), 0, (20 * density).toInt(), (10 * density).toInt())
        }
        root.addView(sub)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            scrollBarStyle = ScrollView.SCROLLBARS_INSIDE_OVERLAY
            scrollBarSize = (6 * density).toInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                verticalScrollbarThumbDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 6f * density
                    setColor(Color.parseColor("#2979FF"))
                }
                verticalScrollbarTrackDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(Color.parseColor("#2A2A2A"))
                }
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * density).toInt(), (8 * density).toInt(), (28 * density).toInt(), (32 * density).toInt())
        }

        val options = listOf(
            Triple("show_media", "Music controls bar (when playing)", true),
            Triple("show_play_pause", "Play / Pause shortcut (⏯)", false),
            Triple("show_vol_down", "Volume Down (🔉)", false),
            Triple("show_vol_up", "Volume Up (🔊)", false),
            Triple("show_ringer", "Mute / Vibrate / Ring toggle (🔔)", false),

            Triple("show_torch", "Flashlight (🔦)", true),
            Triple("show_snap", "Screenshot (📸)", true),
            Triple("show_lock", "Lock screen (🔒)", true),
            Triple("show_notifications", "Open Notification shade (🔔)", false),
            Triple("show_quick_settings", "Open Quick Settings (⚙️)", false),
            Triple("show_recents", "Recent apps (▢)", false),
            Triple("show_home", "Home button (⌂)", false),
            Triple("show_back", "Back button (◁)", false),
            Triple("show_split_screen", "Split screen (◧)", false),
            Triple("show_power_menu", "Power menu (⏻)", false),
            Triple("show_nfc", "NFC settings shortcut (📶)", false),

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
                setTextColor(Color.WHITE)
                isChecked = prefs.getBoolean(key, defaultVal)
                setPadding((8 * density).toInt(), (14 * density).toInt(), 0, (14 * density).toInt())
                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean(key, checked).apply()
                }
            }
            layout.addView(cb)
        }

        layout.addView(TextView(this).apply {
            text = "\nSystem Permissions"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(0, (20 * density).toInt(), 0, (10 * density).toInt())
        })

        layout.addView(Button(this).apply {
            text = "Open Accessibility Settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })

        layout.addView(Button(this).apply {
            text = "Open Notification Access"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        })

        layout.addView(Button(this).apply {
            text = "Open Do Not Disturb Access"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
        })

        scroll.addView(layout)
        root.addView(scroll)

        val navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setPadding((16 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), (12 * density).toInt())
        }
        navBar.addView(Button(this).apply {
            text = "▲ Scroll Up"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { scroll.smoothScrollBy(0, -(400 * density).toInt()) }
        })
        navBar.addView(Button(this).apply {
            text = "▼ Scroll Down"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { scroll.smoothScrollBy(0, (400 * density).toInt()) }
        })
        root.addView(navBar)

        setContentView(root)
    }
}

