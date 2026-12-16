package com.vintagetypewriter.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class VintageTypewriterIMEService : InputMethodService(),
    TypewriterKeyboardView.OnKeyboardActionListener,
    VoiceTypingController.Listener {

    private lateinit var prefs: KeyboardPreferences
    private lateinit var soundEngine: MechanicalSoundEngine
    private lateinit var voiceController: VoiceTypingController

    private var rootContainer: LinearLayout? = null
    private var keyboardView: TypewriterKeyboardView? = null
    private var emojiDrawer: LinearLayout? = null
    private var emojiGrid: GridLayout? = null
    private var voiceBanner: LinearLayout? = null
    private var txtVoiceStatus: TextView? = null
    private var btnLanguage: Button? = null
    private var lastSpaceMs: Long = 0L

    private val swipeDictEn = listOf(
        "the", "and", "that", "have", "for", "not", "with", "you", "this", "but",
        "his", "from", "they", "say", "her", "she", "will", "one", "all", "would",
        "there", "their", "what", "about", "which", "when", "make", "can", "like",
        "time", "just", "know", "take", "people", "into", "year", "your", "good",
        "some", "could", "them", "see", "other", "than", "then", "now", "look",
        "only", "come", "its", "over", "think", "also", "back", "after", "work",
        "first", "well", "way", "even", "new", "want", "because", "any", "these",
        "give", "most", "hello", "typewriter", "vintage", "keyboard", "android",
        "speed", "message", "typing", "remington", "underwood", "selectric", "thanks",
        "please", "morning", "night", "today", "tomorrow", "music", "coffee", "write",
        "letter", "story", "love", "friend", "home", "phone", "search", "great"
    )

    private val swipeDictHi = listOf(
        "नमस्ते", "कैसे", "अच्छा", "धन्यवाद", "कृपया", "समय", "कल", "आज",
        "काम", "घर", "दोस्त", "प्यार", "जीवन", "सुबह", "शाम", "रात",
        "संदेश", "लिखना", "प्रकार", "भारत", "हिन्दी"
    )

    private val emojiCategories = listOf(
        "😀 Smileys" to listOf("😀", "😃", "😄", "😁", "😅", "😂", "🤣", "😊", "😇", "🙂", "😉", "😍", "🥰", "😘", "😋", "😎", "🤩", "🥳", "🤔", "😴", "😭", "😡", "🤯", "🥺"),
        "🙏 People" to listOf("👍", "👎", "👏", "🙌", "🤝", "🙏", "✌️", "🤞", "👌", "💪", "✍️", "👋", "🫶", "👀", "🧠", "🗣️"),
        "❤️ Hearts" to listOf("❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔", "❤️‍🔥", "💖", "✨", "🔥", "⭐", "💯"),
        "🌿 Nature" to listOf("🌸", "🌹", "🌻", "🌺", "🌿", "🍀", "🍁", "🌞", "🌙", "⭐", "🌈", "☔", "⚡", "🐶", "🐱", "🦋"),
        "☕ Food" to listOf("☕", "🍵", "🍕", "🍔", "🍟", "🌮", "🍰", "🍩", "🍪", "🍫", "🍎", "🥭", "🍓", "🍇", "🥤", "🍿"),
        "⌨️ Vintage" to listOf("⌨️", "🖋️", "📜", "✉️", "📚", "📖", "🕰️", "🕯️", "☎️", "📷", "🎙️", "🎵", "💼", "🔍", "⚙️", "✅"),
        "🇮🇳 Flags" to listOf("🇮🇳", "🇺🇸", "🇬🇧", "🇯🇵", "🇫🇷", "🇩🇪", "🇨🇦", "🇦🇺", "🇧🇷", "🏁", "🚩", "🏳️")
    )

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPreferences(this)
        soundEngine = MechanicalSoundEngine()
        voiceController = VoiceTypingController(this, this)
    }

    override fun onCreateInputView(): View {
        val root = layoutInflater.inflate(R.layout.keyboard_container, null) as LinearLayout
        rootContainer = root
        keyboardView = root.findViewById(R.id.keyboardView)
        voiceBanner = root.findViewById(R.id.voiceBanner)
        txtVoiceStatus = root.findViewById(R.id.txtVoiceStatus)
        btnLanguage = root.findViewById(R.id.btnLanguage)

        keyboardView?.actionListener = this
        buildEmojiDrawer(root)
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
            toggleEmojiDrawer()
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

    private fun buildEmojiDrawer(root: LinearLayout) {
        val density = resources.displayMetrics.density
        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF3F4F6.toInt())
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (220 * density).toInt()
            )
            setPadding((8 * density).toInt(), (6 * density).toInt(), (8 * density).toInt(), (6 * density).toInt())
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val catScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            isHorizontalScrollBarEnabled = false
        }
        val catRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        catScroll.addView(catRow)

        val btnBackToKeys = Button(this).apply {
            text = "ABC"
            textSize = 11f
            setOnClickListener { toggleEmojiDrawer(forceClose = true) }
        }
        val btnEmojiBackspace = Button(this).apply {
            text = "⌫"
            textSize = 13f
            setOnClickListener { onBackspace() }
        }

        headerRow.addView(catScroll)
        headerRow.addView(btnEmojiBackspace)
        headerRow.addView(btnBackToKeys)
        drawer.addView(headerRow)

        val scrollGrid = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val grid = GridLayout(this).apply {
            columnCount = 7
        }
        scrollGrid.addView(grid)
        drawer.addView(scrollGrid)

        fun populateEmojis(emojis: List<String>) {
            grid.removeAllViews()
            emojis.forEach { emoji ->
                val btn = Button(this).apply {
                    text = emoji
                    textSize = 20f
                    setBackgroundColor(0x00000000)
                    setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
                    setOnClickListener {
                        playHapticAndSound(MechanicalSoundEngine.KeySoundType.CHAR)
                        currentInputConnection?.commitText(emoji, 1)
                    }
                }
                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
                grid.addView(btn, params)
            }
        }

        emojiCategories.forEach { (catTitle, emojis) ->
            val tab = Button(this).apply {
                text = catTitle
                textSize = 11f
                setOnClickListener { populateEmojis(emojis) }
            }
            catRow.addView(tab)
        }
        populateEmojis(emojiCategories.first().second)

        emojiGrid = grid
        emojiDrawer = drawer
        root.addView(drawer)
    }

    private fun toggleEmojiDrawer(forceClose: Boolean = false) {
        val drawer = emojiDrawer ?: return
        val kView = keyboardView ?: return
        val showEmoji = if (forceClose) false else drawer.visibility != View.VISIBLE
        drawer.visibility = if (showEmoji) View.VISIBLE else View.GONE
        kView.visibility = if (showEmoji) View.GONE else View.VISIBLE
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
            glideTypingEnabled = prefs.glideTypingEnabled
        }
        btnLanguage?.text = prefs.activeLanguage.uppercase()
    }

    override fun onCharacter(text: String) {
        if (text == " ") {
            val now = System.currentTimeMillis()
            val ic = currentInputConnection
            if (prefs.doubleSpacePeriod && now - lastSpaceMs < 340L && ic != null) {
                val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
                if (before.endsWith(" ") && !before.endsWith(". ")) {
                    playHapticAndSound(MechanicalSoundEngine.KeySoundType.CHAR)
                    ic.deleteSurroundingText(1, 0)
                    ic.commitText(". ", 1)
                    lastSpaceMs = 0L
                    return
                }
            }
            lastSpaceMs = now
            playHapticAndSound(MechanicalSoundEngine.KeySoundType.SPACE)
            ic?.commitText(" ", 1)
            return
        }

        lastSpaceMs = 0L
        playHapticAndSound(MechanicalSoundEngine.KeySoundType.CHAR)
        currentInputConnection?.commitText(text, 1)
    }

    override fun onSwipeWord(visitedChars: List<String>) {
        if (visitedChars.isEmpty()) return
        val path = visitedChars.joinToString("").lowercase()
        val dict = if (prefs.activeLanguage == "hi") swipeDictHi else swipeDictEn
        val first = path.first()
        val last = path.last()

        val match = dict.firstOrNull { word ->
            if (word.isEmpty()) return@firstOrNull false
            if (word.first() != first) return@firstOrNull false
            var pIdx = 0
            for (ch in word) {
                while (pIdx < path.length && path[pIdx] != ch) {
                    pIdx++
                }
                if (pIdx >= path.length) return@firstOrNull false
                pIdx++
            }
            true
        } ?: dict.firstOrNull { it.startsWith(first) && it.endsWith(last) } ?: path

        playHapticAndSound(MechanicalSoundEngine.KeySoundType.SPACE)
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        val leadingSpace = if (before.isNotEmpty() && before != " " && before != "\n") " " else ""
        ic.commitText("$leadingSpace$match ", 1)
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
        toggleEmojiDrawer()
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
            soundEngine.play(type, prefs.soundVolume, 0f, prefs.soundPreset)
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
