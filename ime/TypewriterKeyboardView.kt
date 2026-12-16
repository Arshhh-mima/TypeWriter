package com.vintagetypewriter.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

class TypewriterKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface OnKeyboardActionListener {
        fun onCharacter(text: String)
        fun onSwipeWord(visitedChars: List<String>)
        fun onBackspace()
        fun onEnter()
        fun onOpenEmojiDrawer()
    }

    enum class KeyKind {
        CHAR, SHIFT, BACKSPACE, MODE_123, EMOJI, SPACE, PERIOD, ENTER
    }

    private data class KeyModel(
        val id: String,
        val label: String,
        val shiftLabel: String = label,
        val kind: KeyKind = KeyKind.CHAR,
        val pitchOffset: Float = 0f,
        val bounds: RectF = RectF()
    )

    var actionListener: OnKeyboardActionListener? = null
    var theme: TypewriterTheme = TypewriterTheme.CLASSIC_SILVER
        set(value) {
            field = value
            invalidate()
        }
    var customDeckColor: Int = 0xFFD0D4DA.toInt()
        set(value) {
            field = value
            invalidate()
        }
    var languageCode: String = "en"
        set(value) {
            field = value
            rebuildKeys()
            invalidate()
        }
    var heightPercent: Int = 100
        set(value) {
            field = value.coerceIn(85, 125)
            requestLayout()
            invalidate()
        }
    var keySizePercent: Int = 100
        set(value) {
            field = value.coerceIn(85, 115)
            layoutKeys()
            invalidate()
        }
    var glideTypingEnabled: Boolean = true

    private var isShifted = false
    private var isCapsLocked = false
    private var isSymbols = false
    private var pressedKeyId: String? = null
    private val keyModels = mutableListOf<List<KeyModel>>()

    private val leverBounds = RectF()
    private val trackBounds = RectF()
    private var carriageAnimStartMs: Long = 0L
    private val carriageAnimDurationMs: Long = 340L
    private var charColumnProgress: Int = 0

    private var downX = 0f
    private var downY = 0f
    private var isGliding = false
    private val glidePath = Path()
    private val glidePoints = mutableListOf<Pair<Float, Float>>()
    private val glideKeyIds = mutableListOf<String>()
    private val glideChars = mutableListOf<String>()

    private val deckPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rodPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xD9C99E57.toInt()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isSubpixelText = true
    }

    init {
        rebuildKeys()
    }

    private fun rebuildKeys() {
        keyModels.clear()
        if (isSymbols) {
            keyModels.add(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { KeyModel(it, it) })
            keyModels.add(listOf("@", "#", "₹", "_", "&", "-", "+", "(", ")").map { KeyModel(it, it) })
            keyModels.add(
                listOf(KeyModel("shift", "=\\<", "=\\<", KeyKind.SHIFT)) +
                    listOf("*", "\"", "'", ":", "/", "!", "?").map { KeyModel(it, it) } +
                    listOf(KeyModel("backspace", "⌫", "⌫", KeyKind.BACKSPACE))
            )
        } else if (languageCode == "hi") {
            keyModels.add(
                listOf(
                    KeyModel("hi1", "क", "अ"), KeyModel("hi2", "ख", "आ"), KeyModel("hi3", "ग", "इ"),
                    KeyModel("hi4", "घ", "ई"), KeyModel("hi5", "च", "उ"), KeyModel("hi6", "ज", "ऊ"),
                    KeyModel("hi7", "त", "ए"), KeyModel("hi8", "थ", "ऐ"), KeyModel("hi9", "द", "ओ"),
                    KeyModel("hi10", "न", "औ")
                )
            )
            keyModels.add(
                listOf(
                    KeyModel("hi11", "प", "ा"), KeyModel("hi12", "ब", "ि"), KeyModel("hi13", "भ", "ी"),
                    KeyModel("hi14", "म", "ु"), KeyModel("hi15", "य", "ू"), KeyModel("hi16", "र", "े"),
                    KeyModel("hi17", "ल", "ै"), KeyModel("hi18", "व", "ो"), KeyModel("hi19", "स", "ौ")
                )
            )
            keyModels.add(
                listOf(KeyModel("shift", "⇧", "⇧", KeyKind.SHIFT)) +
                    listOf(
                        KeyModel("hi20", "ह", "ं"), KeyModel("hi21", "श", "ः"), KeyModel("hi22", "ट", "्"),
                        KeyModel("hi23", "ड", "ृ"), KeyModel("hi24", "ध", "ँ"), KeyModel("hi25", "ष", "ज्ञ"),
                        KeyModel("hi26", "फ", "छ")
                    ) +
                    listOf(KeyModel("backspace", "⌫", "⌫", KeyKind.BACKSPACE))
            )
        } else {
            keyModels.add(listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").map {
                KeyModel(it, it, it.uppercase())
            })
            keyModels.add(listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").map {
                KeyModel(it, it, it.uppercase())
            })
            keyModels.add(
                listOf(KeyModel("shift", "⇧", "⇧", KeyKind.SHIFT)) +
                    listOf("z", "x", "c", "v", "b", "n", "m").map { KeyModel(it, it, it.uppercase()) } +
                    listOf(KeyModel("backspace", "⌫", "⌫", KeyKind.BACKSPACE))
            )
        }

        keyModels.add(
            listOf(
                KeyModel("mode", if (isSymbols) "ABC" else "123", "ABC", KeyKind.MODE_123),
                KeyModel("emoji", "☺", "☺", KeyKind.EMOJI),
                KeyModel("space", if (languageCode == "hi") "स्पेस" else "space", "space", KeyKind.SPACE),
                KeyModel("period", if (languageCode == "hi" && !isSymbols) "।" else ".", ".", KeyKind.PERIOD),
                KeyModel("enter", "↵", "↵", KeyKind.ENTER)
            )
        )
        layoutKeys()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val density = resources.displayMetrics.density
        val desiredHeight = ((266f * heightPercent / 100f) * density).toInt()
        setMeasuredDimension(width, desiredHeight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys()
    }

    private fun layoutKeys() {
        if (width == 0 || height == 0 || keyModels.isEmpty()) return
        val density = resources.displayMetrics.density
        val padH = width * 0.018f
        val railHeight = 20f * density
        leverBounds.set(padH, 3f * density, padH + 64f * density, railHeight - 2f * density)
        trackBounds.set(leverBounds.right + 8f * density, 7f * density, width - padH, railHeight - 6f * density)

        val padV = railHeight + height * 0.028f
        val rowCount = keyModels.size
        val rowStep = (height - padV - height * 0.035f) / rowCount
        val scale = keySizePercent / 100f

        keyModels.forEachIndexed { rowIdx, row ->
            val cy = padV + rowStep * (rowIdx + 0.5f)
            if (rowIdx < 3) {
                val colWidth = (width - padH * 2f) / 10f
                val rowTotalWidth = colWidth * row.size
                val startX = (width - rowTotalWidth) / 2f
                val diameter = (minOf(colWidth * 0.88f, rowStep * 0.84f) * scale)
                val radius = diameter / 2f
                row.forEachIndexed { colIdx, key ->
                    val cx = startX + colWidth * (colIdx + 0.5f)
                    key.bounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
                }
            } else {
                val diameter = (rowStep * 0.82f * scale)
                val unit = (width - padH * 2f) / 10f
                val enterW = unit * 1.45f
                val sideKeyW = unit * 1.15f
                val spaceW = width - padH * 2f - sideKeyW * 3f - enterW - unit * 0.5f
                var cursorX = padH
                val widths = listOf(sideKeyW, sideKeyW, spaceW, sideKeyW, enterW)
                val gap = (width - padH * 2f - widths.sum()) / 4f
                row.forEachIndexed { idx, key ->
                    val w = widths[idx]
                    val halfH = diameter / 2f
                    val boxW = if (key.kind == KeyKind.SPACE || key.kind == KeyKind.ENTER) w else minOf(w, diameter)
                    val cx = cursorX + w / 2f
                    key.bounds.set(cx - boxW / 2f, cy - halfH, cx + boxW / 2f, cy + halfH)
                    cursorX += w + gap
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val (deckTop, deckBottom) = when (theme) {
            TypewriterTheme.CLASSIC_SILVER -> 0xFFDCDEE2.toInt() to 0xFFB8BEC7.toInt()
            TypewriterTheme.VINTAGE_BLACK -> 0xFF202328.toInt() to 0xFF0E1012.toInt()
            TypewriterTheme.DARK_TYPEWRITER -> 0xFF323740.toInt() to 0xFF1A1D23.toInt()
            TypewriterTheme.RETRO_BROWN -> 0xFF543D2E.toInt() to 0xFF302117.toInt()
            TypewriterTheme.CUSTOM -> customDeckColor to customDeckColor
        }

        deckPaint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            deckTop, deckBottom, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), deckPaint)

        val density = resources.displayMetrics.density
        val rodWidth = 3.2f * density

        val elapsedAnim = System.currentTimeMillis() - carriageAnimStartMs
        val isAnimatingReturn = carriageAnimStartMs > 0L && elapsedAnim in 0..carriageAnimDurationMs
        val swingFactor = if (isAnimatingReturn) {
            kotlin.math.sin(Math.PI * (elapsedAnim.toFloat() / carriageAnimDurationMs)).toFloat()
        } else {
            0f
        }

        if (leverBounds.width() > 0f) {
            capPaint.shader = null
            capPaint.color = 0x38000000
            canvas.drawRoundRect(trackBounds, trackBounds.height() / 2f, trackBounds.height() / 2f, capPaint)

            val trackRange = (trackBounds.width() - 18f * density).coerceAtLeast(0f)
            val sliderX = if (isAnimatingReturn) {
                trackBounds.left + trackRange * (1f - elapsedAnim.toFloat() / carriageAnimDurationMs) * 0.4f
            } else {
                trackBounds.left + trackRange * ((charColumnProgress % 40) / 40f)
            }
            val sliderRect = RectF(sliderX, trackBounds.top + 1f * density, sliderX + 18f * density, trackBounds.bottom - 1f * density)
            capPaint.color = if (isAnimatingReturn) 0xFFD97706.toInt() else 0xFF94A3B8.toInt()
            canvas.drawRoundRect(sliderRect, sliderRect.height() / 2f, sliderRect.height() / 2f, capPaint)

            canvas.save()
            canvas.rotate(-16f * swingFactor, leverBounds.left, leverBounds.centerY())
            canvas.translate(8f * density * swingFactor, 0f)
            ringPaint.shader = LinearGradient(
                leverBounds.left, leverBounds.top, leverBounds.right, leverBounds.bottom,
                0xFFF8FAFC.toInt(), 0xFF64748B.toInt(), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(leverBounds, leverBounds.height() / 2f, leverBounds.height() / 2f, ringPaint)
            textPaint.color = 0xFF18181B.toInt()
            textPaint.textSize = 9.5f * density
            val lBase = leverBounds.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(if (isAnimatingReturn) "DING!" else "↵ RETURN", leverBounds.centerX(), lBase, textPaint)
            canvas.restore()
        }

        canvas.save()
        if (isAnimatingReturn) {
            canvas.translate(8f * density * swingFactor, 0f)
        }

        keyModels.forEach { row ->
            row.forEach { key ->
                val isPressed = pressedKeyId == key.id
                val travel = if (isPressed) 2.5f * density else 0f
                val rodColorLight = if (theme == TypewriterTheme.RETRO_BROWN) 0xFFE7CBA0.toInt() else 0xFFEDF0F4.toInt()
                val rodColorDark = if (theme == TypewriterTheme.RETRO_BROWN) 0xFF5C4426.toInt() else 0xFF5A6068.toInt()

                if (key.kind == KeyKind.SPACE) {
                    val leftX = key.bounds.left + key.bounds.width() * 0.25f
                    val rightX = key.bounds.right - key.bounds.width() * 0.25f
                    listOf(leftX, rightX).forEach { rx ->
                        rodPaint.shader = LinearGradient(
                            rx - rodWidth / 2f, 0f, rx + rodWidth / 2f, 0f,
                            rodColorDark, rodColorLight, Shader.TileMode.MIRROR
                        )
                        canvas.drawRect(
                            rx - rodWidth / 2f,
                            key.bounds.top - 10f * density + travel,
                            rx + rodWidth / 2f,
                            height.toFloat(),
                            rodPaint
                        )
                    }
                } else {
                    val cx = key.bounds.centerX()
                    rodPaint.shader = LinearGradient(
                        cx - rodWidth / 2f, 0f, cx + rodWidth / 2f, 0f,
                        rodColorDark, rodColorLight, Shader.TileMode.MIRROR
                    )
                    canvas.drawRect(
                        cx - rodWidth / 2f,
                        key.bounds.top - 9f * density + travel,
                        cx + rodWidth / 2f,
                        key.bounds.bottom + 14f * density + travel,
                        rodPaint
                    )
                }
            }
        }

        keyModels.forEach { row ->
            row.forEach { key ->
                val isPressed = pressedKeyId == key.id
                val travelY = if (isPressed) 3f * density else 0f
                val rect = RectF(key.bounds).apply { offset(0f, travelY) }
                val cornerRadius = rect.height() / 2f

                shadowPaint.color = if (isPressed) 0x66000000 else 0x88000000.toInt()
                val shadowRect = RectF(rect).apply { offset(0f, if (isPressed) 1f * density else 3.5f * density) }
                canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, shadowPaint)

                val ringLight = if (theme == TypewriterTheme.RETRO_BROWN) 0xFFF6E3BA.toInt() else 0xFFF8FAFC.toInt()
                val ringDark = if (theme == TypewriterTheme.RETRO_BROWN) 0xFF6E5233.toInt() else 0xFF6B7280.toInt()
                ringPaint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    if (key.kind == KeyKind.SHIFT && (isShifted || isCapsLocked)) 0xFFF59E0B.toInt() else ringLight,
                    ringDark,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, ringPaint)

                val inset = 2.6f * density
                val inner = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
                val innerRadius = inner.height() / 2f
                val isBackspace = key.kind == KeyKind.BACKSPACE
                val capTopColor = if (isBackspace) 0xFF9E2125.toInt() else 0xFF2B2E33.toInt()
                val capBottomColor = if (isBackspace) 0xFF4B0A0C.toInt() else 0xFF0A0B0D.toInt()

                capPaint.shader = RadialGradient(
                    inner.centerX() - inner.width() * 0.15f,
                    inner.centerY() - inner.height() * 0.2f,
                    maxOf(inner.width(), inner.height()),
                    capTopColor,
                    capBottomColor,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(inner, innerRadius, innerRadius, capPaint)

                val label = if ((isShifted || isCapsLocked) && key.kind == KeyKind.CHAR) {
                    key.shiftLabel
                } else {
                    key.label
                }
                textPaint.color = when {
                    isBackspace -> 0xFFFEE2E2.toInt()
                    key.kind == KeyKind.SPACE -> 0x77FFFFFF
                    else -> Color.WHITE
                }
                textPaint.textSize = when (key.kind) {
                    KeyKind.MODE_123, KeyKind.SPACE -> 11f * density
                    else -> 14.5f * density * (keySizePercent / 100f)
                }
                val baseline = inner.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(label, inner.centerX(), baseline, textPaint)
            }
        }

        canvas.restore()

        if (isGliding && glidePoints.size > 1) {
            glidePath.reset()
            glidePath.moveTo(glidePoints[0].first, glidePoints[0].second)
            for (i in 1 until glidePoints.size) {
                glidePath.lineTo(glidePoints[i].first, glidePoints[i].second)
            }
            glidePaint.strokeWidth = 3.5f * density
            canvas.drawPath(glidePath, glidePaint)
        }

        if (isAnimatingReturn) {
            postInvalidateOnAnimation()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val density = resources.displayMetrics.density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                isGliding = false
                glidePoints.clear()
                glideKeyIds.clear()
                glideChars.clear()

                val hit = findKeyAt(event.x, event.y)
                pressedKeyId = hit?.id
                if (hit != null && hit.kind == KeyKind.CHAR && glideTypingEnabled && !isSymbols) {
                    glidePoints.add(event.x to event.y)
                    glideKeyIds.add(hit.id)
                    glideChars.add(hit.label)
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val hit = findKeyAt(event.x, event.y)
                if (glideTypingEnabled && !isSymbols && glideChars.isNotEmpty()) {
                    if (hypot(event.x - downX, event.y - downY) > 18f * density) {
                        isGliding = true
                    }
                    if (isGliding) {
                        glidePoints.add(event.x to event.y)
                        if (glidePoints.size > 40) glidePoints.removeAt(0)
                    }
                    if (hit != null && hit.kind == KeyKind.CHAR && hit.id != glideKeyIds.lastOrNull()) {
                        glideKeyIds.add(hit.id)
                        glideChars.add(hit.label)
                    }
                }
                if (hit?.id != pressedKeyId) {
                    pressedKeyId = hit?.id
                }
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                if (leverBounds.contains(event.x, event.y)) {
                    triggerCarriageReturn()
                    actionListener?.onEnter()
                    pressedKeyId = null
                    invalidate()
                    return true
                }
                val hit = findKeyAt(event.x, event.y)
                val completedSwipe = isGliding && glideChars.size >= 2
                val swiped = glideChars.toList()
                isGliding = false
                glidePoints.clear()
                glideKeyIds.clear()
                glideChars.clear()
                pressedKeyId = null
                invalidate()

                if (completedSwipe) {
                    charColumnProgress += swiped.size + 1
                    actionListener?.onSwipeWord(swiped)
                    if (isShifted && !isCapsLocked) {
                        isShifted = false
                        invalidate()
                    }
                } else if (hit != null) {
                    dispatchKey(hit)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                isGliding = false
                glidePoints.clear()
                glideKeyIds.clear()
                glideChars.clear()
                pressedKeyId = null
                invalidate()
            }
        }
        return true
    }

    private fun findKeyAt(x: Float, y: Float): KeyModel? {
        for (row in keyModels) {
            for (key in row) {
                if (key.bounds.contains(x, y)) return key
            }
        }
        return null
    }

    private fun dispatchKey(key: KeyModel) {
        when (key.kind) {
            KeyKind.SHIFT -> {
                if (!isShifted) {
                    isShifted = true
                } else if (!isCapsLocked) {
                    isCapsLocked = true
                } else {
                    isShifted = false
                    isCapsLocked = false
                }
                invalidate()
            }
            KeyKind.MODE_123 -> {
                isSymbols = !isSymbols
                isShifted = false
                isCapsLocked = false
                rebuildKeys()
                invalidate()
            }
            KeyKind.BACKSPACE -> {
                if (charColumnProgress > 0) charColumnProgress--
                actionListener?.onBackspace()
            }
            KeyKind.ENTER -> {
                triggerCarriageReturn()
                actionListener?.onEnter()
            }
            KeyKind.EMOJI -> actionListener?.onOpenEmojiDrawer()
            KeyKind.SPACE -> {
                charColumnProgress++
                actionListener?.onCharacter(" ")
            }
            KeyKind.PERIOD -> {
                charColumnProgress++
                actionListener?.onCharacter(key.label)
            }
            KeyKind.CHAR -> {
                charColumnProgress++
                val out = if (isShifted || isCapsLocked) key.shiftLabel else key.label
                actionListener?.onCharacter(out)
                if (isShifted && !isCapsLocked) {
                    isShifted = false
                    invalidate()
                }
            }
        }
    }

    private fun triggerCarriageReturn() {
        charColumnProgress = 0
        carriageAnimStartMs = System.currentTimeMillis()
        postInvalidateOnAnimation()
    }
}
