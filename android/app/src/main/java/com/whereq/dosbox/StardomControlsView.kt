package com.whereq.dosbox

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Stardom-specific touch controls.
 *
 * ESC/ENTER sit in the left/right pillarboxes at vertical centre. The two
 * horizontal arrows stay along the bottom edge, with the right arrow moved
 * to the lower-right position formerly occupied by ESC/ENTER.
 */
class StardomControlsView(context: Context) : FrameLayout(context) {

    private val scans = mapOf(
        "esc" to DosboxNative.nativeScancodeFromName("esc"),
        "enter" to DosboxNative.nativeScancodeFromName("enter"),
        "left" to DosboxNative.nativeScancodeFromName("left"),
        "right" to DosboxNative.nativeScancodeFromName("right"),
    )
    private val pressed = LinkedHashSet<Int>()
    private var settingsRequested: (() -> Unit)? = null

    fun setOnSettingsRequestedListener(listener: () -> Unit) {
        settingsRequested = listener
    }

    init {
        isClickable = false
        isFocusable = false
        isMotionEventSplittingEnabled = true

        // Longer arrows: keep LEFT at its familiar lower-left position and
        // move RIGHT to the lower-right corner where the old ESC/ENTER pair sat.
        addView(
            makeKey("←", "left", 96, 58, 25f),
            LayoutParams(dp(96), dp(58), Gravity.BOTTOM or Gravity.START).apply {
                marginStart = dp(12)
                bottomMargin = dp(7)
            }
        )
        addView(
            makeKey("→", "right", 96, 58, 25f),
            LayoutParams(dp(96), dp(58), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(12)
                bottomMargin = dp(7)
            }
        )

        // Enlarged Chinese labels are vertically centred in the unused side
        // gutters. Their widths are kept narrow enough to stay outside the
        // central 4:3 game viewport on the target tablet.
        addView(
            makeKey("取消", "esc", 96, 76, 19f),
            LayoutParams(dp(96), dp(76), Gravity.CENTER_VERTICAL or Gravity.START).apply {
                marginStart = dp(6)
            }
        )
        addView(
            makeKey("确定", "enter", 96, 76, 19f),
            LayoutParams(dp(96), dp(76), Gravity.CENTER_VERTICAL or Gravity.END).apply {
                marginEnd = dp(6)
            }
        )

        // DOSBox settings live in the unused upper-left pillarbox area.
        val settingsButton = TextView(context).apply {
            text = "⚙ 设置"
            gravity = Gravity.CENTER
            isSingleLine = true
            includeFontPadding = false
            setTextColor(0xFFF4F1E8.toInt())
            textSize = 14f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setPadding(dp(10), 0, dp(10), 0)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(7).toFloat()
                setColor(0xB820292E.toInt())
                setStroke(dp(1), 0x806F8A8B.toInt())
            }
            elevation = dp(3).toFloat()
            contentDescription = "DOSBox settings"
            setOnClickListener { settingsRequested?.invoke() }
        }
        addView(settingsButton, LayoutParams(LayoutParams.WRAP_CONTENT, dp(40), Gravity.TOP or Gravity.START).apply {
            marginStart = dp(10)
            topMargin = dp(10)
        })
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeKey(
        label: String,
        keyName: String,
        widthDp: Int,
        heightDp: Int,
        textSp: Float
    ): TextView {
        val view = TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            isSingleLine = true
            includeFontPadding = false
            setTextColor(0xFF3C2B16.toInt())
            setTextSize(textSp)
            typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
            setPadding(dp(3), 0, dp(3), 0)
            background = keyBackground(false)
            elevation = dp(3).toFloat()
            contentDescription = when (keyName) {
                "esc" -> "取消（Escape）"
                "enter" -> "确定（Enter）"
                "left" -> "左方向键"
                else -> "右方向键"
            }
        }

        val scan = scans[keyName] ?: 0
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    view.background = keyBackground(true)
                    if (scan != 0 && DosboxNative.nativePushKey(scan, true)) pressed.add(scan)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    release(scan)
                    view.background = keyBackground(false)
                    true
                }
                else -> true
            }
        }
        return view
    }

    private fun release(scan: Int) {
        if (scan != 0 && pressed.remove(scan)) DosboxNative.nativePushKey(scan, false)
    }

    /** Release any key whose ACTION_UP was interrupted by a focus change. */
    fun releaseAll() {
        pressed.toList().forEach { DosboxNative.nativePushKey(it, false) }
        pressed.clear()
    }

    override fun onDetachedFromWindow() {
        releaseAll()
        super.onDetachedFromWindow()
    }

    private fun keyBackground(isPressed: Boolean): LayerDrawable {
        val outer = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(4).toFloat()
            setColor(if (isPressed) 0xFF74552C.toInt() else 0xFF80643B.toInt())
            setStroke(dp(1), 0xFF35230D.toInt())
        }
        val inner = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isPressed) intArrayOf(0xFFBE9A59.toInt(), 0xFFE0C58D.toInt())
            else intArrayOf(0xFFF4E2B8.toInt(), 0xFFC9A66A.toInt())
        ).apply {
            cornerRadius = dp(2).toFloat()
            setStroke(dp(1), if (isPressed) 0xFF8A6A39.toInt() else 0xFFFFEBC4.toInt())
        }
        return LayerDrawable(arrayOf(outer, inner)).apply {
            setLayerInset(1, dp(3), dp(3), dp(3), dp(3))
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
