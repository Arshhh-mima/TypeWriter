package com.vintagetypewriter.ime

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: KeyboardPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = KeyboardPreferences(this)

        val scroll = ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        scroll.addView(container)

        val title = TextView(this).apply {
            text = "Typewriter Settings"
            textSize = 22f
        }
        container.addView(title)

        // Theme selector
        val themeGroup = RadioGroup(this).apply {
            setPadding(0, 24, 0, 24)
        }
        TypewriterTheme.entries.forEach { theme ->
            val radio = RadioButton(this).apply {
                text = theme.name.replace('_', ' ')
                id = theme.ordinal + 100
                isChecked = prefs.theme == theme
                setOnClickListener { prefs.theme = theme }
            }
            themeGroup.addView(radio)
        }
        container.addView(themeGroup)

        // Sound toggle
        val soundSwitch = Switch(this).apply {
            text = "Mechanical Typewriter Sound"
            isChecked = prefs.soundEnabled
            setOnCheckedChangeListener { _, checked -> prefs.soundEnabled = checked }
        }
        container.addView(soundSwitch)

        // Sound volume
        val volumeSeek = SeekBar(this).apply {
            max = 100
            progress = prefs.soundVolume
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) prefs.soundVolume = progress
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        container.addView(volumeSeek)

        // Vibration toggle
        val vibSwitch = Switch(this).apply {
            text = "Typing Vibration"
            isChecked = prefs.vibrationEnabled
            setOnCheckedChangeListener { _, checked -> prefs.vibrationEnabled = checked }
        }
        container.addView(vibSwitch)

        // Keyboard height
        val heightSeek = SeekBar(this).apply {
            max = 35
            progress = prefs.keyboardHeightPercent - 85
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) prefs.keyboardHeightPercent = progress + 85
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        container.addView(heightSeek)

        setContentView(scroll)
    }
}
