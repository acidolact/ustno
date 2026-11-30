// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import kotlin.math.roundToInt

/**
 * The round microphone button, on the suggestion strip and on the voice keyboard. Filled with the accent
 * color of the theme; red while recording, with a pulsing glow and a ring that follows the voice.
 */
class PushToTalkButton(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /**
     * Called when the keyboard window or the screen goes away. Not when only the strip is replaced, for
     * example by the emoji keyboard: text still being recognized is not thrown away for that.
     */
    var onGone: (() -> Unit)? = null

    var recording = false
        set(value) {
            if (field == value) return
            field = value
            level = 0f
            updateGlow()
            invalidate()
        }

    /**
     * Size in pixels of the square the circle is drawn for, 0 to fill the view. A larger view leaves more
     * room around the circle for the ring and the glow.
     */
    var circleSize = 0
        set(value) {
            field = value
            invalidate()
        }

    var level = 0f
        set(value) {
            field = value
            invalidate()
        }

    private var accent = Color.GRAY
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val icon = ContextCompat.getDrawable(context, R.drawable.sym_keyboard_voice_rounded)?.mutate()

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // what the shader of the glow was made for
    private var glowReach = 0f
    private var glowEdge = 0f

    /** Runs only while the glow pulses. */
    private var glowAnimator: ValueAnimator? = null

    /** 0 to 1: how far the glow is out. */
    private var glowPhase = 1f

    fun setColors(colors: Colors) {
        accent = ColorUtils.setAlphaComponent(colors.get(ColorType.ACTION_KEY_BACKGROUND), 255)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val fit = minOf(width, height)
        val outer = (if (circleSize > 0) minOf(circleSize, fit) else fit) / 2f
        // some room is left around the circle: for the ring, and to keep it off the edge of the strip
        val radius = outer * (if (recording) RECORDING_PART else IDLE_PART)
        val fill = if (recording) RECORDING_COLOR else accent
        if (recording) {
            drawGlow(canvas, x, y, outer, radius)
            paint.color = ColorUtils.setAlphaComponent(fill, 90)
            val loudness = (level * 3f).coerceIn(0f, 1f)
            val ringReach = minOf(fit / 2f, outer * RING_REACH)
            canvas.drawCircle(x, y, radius + (ringReach - radius) * (0.3f + 0.7f * loudness), paint)
        }
        paint.color = fill
        canvas.drawCircle(x, y, radius, paint)
        icon?.let {
            val half = (outer * 0.5f).toInt()
            // the theme's white would vanish on a light accent
            it.setTint(if (ColorUtils.calculateLuminance(fill) > 0.5) Color.DKGRAY else Color.WHITE)
            it.setBounds(x.toInt() - half, y.toInt() - half, x.toInt() + half, y.toInt() + half)
            it.draw(canvas)
        }
    }

    /** A soft light around the circle which stays inside the view. */
    private fun drawGlow(canvas: Canvas, x: Float, y: Float, outer: Float, radius: Float) {
        val reach = minOf(minOf(width, height) / 2f, outer * GLOW_REACH)
        if (reach <= 0f) return
        val edge = (radius / reach).coerceIn(0f, 0.9f)
        if (reach != glowReach || edge != glowEdge) {
            glowReach = reach
            glowEdge = edge
            val inner = ColorUtils.setAlphaComponent(RECORDING_COLOR, 190)
            glowPaint.shader = RadialGradient(
                0f, 0f, reach,
                intArrayOf(inner, inner, ColorUtils.setAlphaComponent(RECORDING_COLOR, 0)),
                floatArrayOf(0f, edge, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        val extent = (radius + (reach - radius) * (0.45f + 0.55f * glowPhase)) / reach
        // where there is little room above and below, as on the strip, the glow spreads to the sides
        val stretch = if (reach < outer * RING_REACH) (minOf(width / 2f, reach * SIDE_REACH) / reach) else 1f
        glowPaint.alpha = (255 * (0.55f + 0.45f * glowPhase)).toInt()
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(extent * stretch.coerceAtLeast(1f), extent)
        canvas.drawCircle(0f, 0f, reach, glowPaint)
        canvas.restore()
    }

    /** Starts or stops the pulsing, depending on whether there is a recording and anybody to see it. */
    private fun updateGlow(onScreen: Boolean? = null) {
        // also keeps calls from the constructor of View away from fields which are not there yet
        if (!recording && glowAnimator == null) return
        val seen = onScreen ?: (isAttachedToWindow && windowVisibility == VISIBLE && isShown)
        if (GlowMode.of(recording, seen, animationsEnabled()) == GlowMode.PULSING) {
            if (glowAnimator == null) glowAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = RecordingPulse.INTERVAL_MS / 2 // out and back once per haptic pulse
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                addUpdateListener {
                    glowPhase = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else {
            glowAnimator?.cancel()
            glowAnimator = null
            glowPhase = 1f
        }
    }

    private fun animationsEnabled(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ValueAnimator.areAnimatorsEnabled()
        else Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateGlow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateGlow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE) onGone?.invoke()
        updateGlow(onScreen = visibility == VISIBLE && isShown)
    }

    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        if (screenState == SCREEN_STATE_OFF) {
            onGone?.invoke()
            updateGlow(onScreen = false)
        }
    }

    override fun onDetachedFromWindow() {
        onGone?.invoke()
        updateGlow(onScreen = false)
        super.onDetachedFromWindow()
    }

    companion object {
        /** How much of its square the circle fills while nothing is recorded, and while it records. */
        private const val IDLE_PART = 0.9f
        private const val RECORDING_PART = 0.78f

        /** The [circleSize] for which the idle circle has the given [diameter]. */
        fun squareFor(diameter: Float): Int = (diameter / IDLE_PART).roundToInt()

        private val RECORDING_COLOR = 0xFFE53935.toInt()

        // how far from the center ring and glow may go, in radii of the square the circle is drawn for
        private const val RING_REACH = 1.5f
        private const val GLOW_REACH = 2f

        /** How much wider than high a cramped glow may get. */
        private const val SIDE_REACH = 1.4f
    }
}
