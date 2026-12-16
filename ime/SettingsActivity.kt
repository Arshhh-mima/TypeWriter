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

        val themeLabel = TextView(this).apply {
            text = "Keyboard Theme"
            setPadding(0, 24, 0, 8)
        }
        container.addView(themeLabel)

        val themeGroup = RadioGroup(this).apply {
            setPadding(0, 8, 0, 20)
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

        val presetLabel = TextView(this).apply {
            text = "Mechanical Sound Preset"
            setPadding(0, 16, 0, 8)
        }
        container.addView(presetLabel)

        val presetGroup = RadioGroup(this).apply {
            setPadding(0, 8, 0, 20)
        }
        SoundPreset.entries.forEach { preset ->
            val radio = RadioButton(this).apply {
                text = preset.displayName
                id = preset.ordinal + 200
                isChecked = prefs.soundPreset == preset
                setOnClickListener { prefs.soundPreset = preset }
            }
            presetGroup.addView(radio)
        }
        container.addView(presetGroup)

        val soundSwitch = Switch(this).apply {
            text = "Mechanical Typewriter Sound"
            isChecked = prefs.soundEnabled
            setOnCheckedChangeListener { _, checked -> prefs.soundEnabled = checked }
        }
        container.addView(soundSwitch)

        val volumeLabel = TextView(this).apply {
            text = "Sound Volume"
            setPadding(0, 16, 0, 4)
        }
        container.addView(volumeLabel)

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

        val glideSwitch = Switch(this).apply {
            text = "Glide / Slide Typing"
            isChecked = prefs.glideTypingEnabled
            setOnCheckedChangeListener { _, checked -> prefs.glideTypingEnabled = checked }
        }
        container.addView(glideSwitch)

        val doubleSpaceSwitch = Switch(this).apply {
            text = "Double-Space Period"
            isChecked = prefs.doubleSpacePeriod
            setOnCheckedChangeListener { _, checked -> prefs.doubleSpacePeriod = checked }
        }
        container.addView(doubleSpaceSwitch)

        val vibSwitch = Switch(this).apply {
            text = "Typing Vibration"
            isChecked = prefs.vibrationEnabled
            setOnCheckedChangeListener { _, checked -> prefs.vibrationEnabled = checked }
        }
        container.addView(vibSwitch)

        val heightLabel = TextView(this).apply {
            text = "Keyboard Height (85% - 125%)"
            setPadding(0, 16, 0, 4)
        }
        container.addView(heightLabel)

        val heightSeek = SeekBar(this).apply {
            max = 40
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

        val keySizeLabel = TextView(this).apply {
            text = "Key Size (85% - 115%)"
            setPadding(0, 16, 0, 4)
        }
        container.addView(keySizeLabel)

        val keySizeSeek = SeekBar(this).apply {
            max = 30
            progress = prefs.keySizePercent - 85
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) prefs.keySizePercent = progress + 85
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        container.addView(keySizeSeek)

        setContentView(scroll)
    }
}
