package com.vintagetypewriter.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class VintageTypewriterIMEService : InputMethodService(),
    TypewriterKeyboardView.OnKeyboardActionListener,
    VoiceTypingController.Listener {

    private lateinit var prefs: KeyboardPreferences
    private lateinit var soundEngine: MechanicalSoundEngine
    private lateinit var voiceController: VoiceTypingController

    private var keyboardView: TypewriterKeyboardView? = null
    private var voiceBanner: LinearLayout? = null
    private var txtVoiceStatus: TextView? = null
    private var btnLanguage: Button? = null

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPreferences(this)
        soundEngine = MechanicalSoundEngine()
        voiceController = VoiceTypingController(this, this)
    }

    override fun onCreateInputView(): View {
        val root = layoutInflater.inflate(R.layout.keyboard_container, null)
        keyboardView = root.findViewById(R.id.keyboardView)
        voiceBanner = root.findViewById(R.id.voiceBanner)
        txtVoiceStatus = root.findViewById(R.id.txtVoiceStatus)
        btnLanguage = root.findViewById(R.id.btnLanguage)

        keyboardView?.actionListener = this
        applyPreferencesToView()

        btnLanguage?.setOnClickListener {
            playHapticAndSound(MechanicalSoundEngine.KeySoundType.MODIFIER)
            val next = if (prefs.activeLanguage == "en") "hi" else "en"
            prefs.activeLanguage = next
            applyPreferencesToView()
        }

        root.findViewById<ImageButton>(R.id.btnMic).setOnClickListener {
            playHapticAndSound(MechanicalSoundEngine.KeySoundType.MODIFIER)
            if (voiceController.isListening) {
                voiceController.stopListening()
                voiceBanner?.visibility = View.GONE
            } else {
                val locale = if (prefs.activeLanguage == "hi") "hi-IN" else "en-US"
                voiceController.startListening(locale, prefs.voiceInterimResults)
            }
        }

        root.findViewById<Button>(R.id.btnStopVoice).setOnClickListener {
            voiceController.stopListening()
            voiceBanner?.visibility = View.GONE
        }

        root.findViewById<ImageButton>(R.id.btnClipboard).setOnClickListener {
            playHapticAndSound(MechanicalSoundEngine.KeySoundType.MODIFIER)
            pasteLatestClipboard()
        }

        root.findViewById<ImageButton>(R.id.btnHandwriting).setOnClickListener {
            playHapticAndSound(MechanicalSoundEngine.KeySoundType.MODIFIER)
            Toast.makeText(this, "Handwriting pad active", Toast.LENGTH_SHORT).show()
        }

        root.findViewById<ImageButton>(R.id.btnStickers).setOnClickListener {
            playHapticAndSound(MechanicalSoundEngine.KeySoundType.MODIFIER)
            currentInputConnection?.commitText("⌨️ ", 1)
        }

        root.findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            playHapticAndSound(MechanicalSoundEngine.KeySoundType.MODIFIER)
            val intent = Intent(this, SettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }

        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        applyPreferencesToView()
    }

    private fun applyPreferencesToView() {
        keyboardView?.apply {
            theme = prefs.theme
            customDeckColor = prefs.customBgColor
            languageCode = prefs.activeLanguage
            heightPercent = prefs.keyboardHeightPercent
            keySizePercent = prefs.keySizePercent
        }
        btnLanguage?.text = prefs.activeLanguage.uppercase()
    }

    override fun onCharacter(text: String) {
        val kind = if (text == " ") {
            MechanicalSoundEngine.KeySoundType.SPACE
        } else {
            MechanicalSoundEngine.KeySoundType.CHAR
        }
        playHapticAndSound(kind)
        currentInputConnection?.commitText(text, 1)
    }

    override fun onBackspace() {
        playHapticAndSound(MechanicalSoundEngine.KeySoundType.BACKSPACE)
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (selected.isNullOrEmpty()) {
            ic.deleteSurroundingText(1, 0)
        } else {
            ic.commitText("", 1)
        }
    }

    override fun onEnter() {
        playHapticAndSound(MechanicalSoundEngine.KeySoundType.ENTER)
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        if (action == EditorInfo.IME_ACTION_SEARCH ||
            action == EditorInfo.IME_ACTION_SEND ||
            action == EditorInfo.IME_ACTION_GO
        ) {
            ic.performEditorAction(action)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    override fun onOpenEmojiDrawer() {
        playHapticAndSound(MechanicalSoundEngine.KeySoundType.MODIFIER)
        currentInputConnection?.commitText("😊", 1)
    }

    private fun pasteLatestClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            if (text.isNotEmpty()) {
                currentInputConnection?.commitText(text, 1)
            }
        }
    }

    private fun playHapticAndSound(type: MechanicalSoundEngine.KeySoundType) {
        if (prefs.soundEnabled) {
            soundEngine.play(type, prefs.soundVolume)
        }
        if (prefs.vibrationEnabled) {
            vibrateKey()
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateKey() {
        val durationMs = 12L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v?.vibrate(durationMs)
            }
        }
    }

    // VoiceTypingController.Listener callbacks
    override fun onVoiceReady() {
        voiceBanner?.visibility = View.VISIBLE
        txtVoiceStatus?.text = getString(R.string.voice_listening)
    }

    override fun onVoicePartial(text: String) {
        txtVoiceStatus?.text = text
        currentInputConnection?.setComposingText(text, 1)
    }

    override fun onVoiceFinal(text: String) {
        val output = if (prefs.voiceAutoPunctuation && text.isNotEmpty()) {
            text.replaceFirstChar { it.uppercase() } + " "
        } else {
            "$text "
        }
        currentInputConnection?.commitText(output, 1)
    }

    override fun onVoiceRmsChanged(rmsdB: Float) {}

    override fun onVoiceError(message: String) {
        voiceBanner?.visibility = View.VISIBLE
        txtVoiceStatus?.text = message
    }

    override fun onVoiceStopped() {
        currentInputConnection?.finishComposingText()
        voiceBanner?.visibility = View.GONE
    }

    override fun onDestroy() {
        voiceController.stopListening()
        soundEngine.release()
        super.onDestroy()
    }
}
