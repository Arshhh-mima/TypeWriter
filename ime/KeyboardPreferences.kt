package com.vintagetypewriter.ime

import android.content.Context
import android.content.SharedPreferences

enum class TypewriterTheme(val key: String) {
    CLASSIC_SILVER("classic_silver"),
    VINTAGE_BLACK("vintage_black"),
    DARK_TYPEWRITER("dark_typewriter"),
    RETRO_BROWN("retro_brown"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): TypewriterTheme =
            entries.firstOrNull { it.key == key } ?: CLASSIC_SILVER
    }
}

enum class SoundPreset(val key: String, val displayName: String) {
    REMINGTON("remington", "Remington (1920s)"),
    UNDERWOOD("underwood", "Underwood No. 5 (1940s)"),
    IBM_SELECTRIC("ibm_selectric", "IBM Selectric (1961)");

    companion object {
        fun fromKey(key: String?): SoundPreset =
            entries.firstOrNull { it.key == key } ?: REMINGTON
    }
}

class KeyboardPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("vintage_typewriter_prefs", Context.MODE_PRIVATE)

    var theme: TypewriterTheme
        get() = TypewriterTheme.fromKey(prefs.getString("theme", TypewriterTheme.CLASSIC_SILVER.key))
        set(value) = prefs.edit().putString("theme", value.key).apply()

    var customBgColor: Int
        get() = prefs.getInt("custom_bg_color", 0xFFD0D4DA.toInt())
        set(value) = prefs.edit().putInt("custom_bg_color", value).apply()

    var keyboardHeightPercent: Int
        get() = prefs.getInt("keyboard_height_percent", 100).coerceIn(85, 125)
        set(value) = prefs.edit().putInt("keyboard_height_percent", value.coerceIn(85, 125)).apply()

    var keySizePercent: Int
        get() = prefs.getInt("key_size_percent", 100).coerceIn(85, 115)
        set(value) = prefs.edit().putInt("key_size_percent", value.coerceIn(85, 115)).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean("sound_enabled", true)
        set(value) = prefs.edit().putBoolean("sound_enabled", value).apply()

    var soundPreset: SoundPreset
        get() = SoundPreset.fromKey(prefs.getString("sound_preset", SoundPreset.REMINGTON.key))
        set(value) = prefs.edit().putString("sound_preset", value.key).apply()

    var soundVolume: Int
        get() = prefs.getInt("sound_volume", 75)
        set(value) = prefs.edit().putInt("sound_volume", value.coerceIn(0, 100)).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean("vibration_enabled", true)
        set(value) = prefs.edit().putBoolean("vibration_enabled", value).apply()

    var glideTypingEnabled: Boolean
        get() = prefs.getBoolean("glide_typing_enabled", true)
        set(value) = prefs.edit().putBoolean("glide_typing_enabled", value).apply()

    var doubleSpacePeriod: Boolean
        get() = prefs.getBoolean("double_space_period", true)
        set(value) = prefs.edit().putBoolean("double_space_period", value).apply()

    var activeLanguage: String
        get() = prefs.getString("active_language", "en") ?: "en"
        set(value) = prefs.edit().putString("active_language", value).apply()

    var voiceAutoPunctuation: Boolean
        get() = prefs.getBoolean("voice_auto_punct", true)
        set(value) = prefs.edit().putBoolean("voice_auto_punct", value).apply()

    var voiceInterimResults: Boolean
        get() = prefs.getBoolean("voice_interim", true)
        set(value) = prefs.edit().putBoolean("voice_interim", value).apply()
}
