// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.camera.view.PreviewView
import dev.ustno.keyboard.scan.ocr.OcrBlock
import helium314.keyboard.latin.R

/**
 * The scan screen: camera picture with frames around the found text, the shutter and the actions.
 * It only shows what it is told and reports taps through [listener]; [ScanController] decides what happens.
 * Narrow (portrait) it has the actions under the picture, wide (landscape, unfolded) a list of blocks on the side.
 */
class ScanView(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    interface Listener {
        fun onClose()
        fun onShowKeys()
        fun onShutter()
        fun onRetake()
        fun onFlash(on: Boolean)
        fun onSelectAll()
        fun onInsert()
        fun onBlockTap(index: Int)
        fun onAllowCamera()
        fun onWindowFocus()
        fun onConfigurationChange()
        fun onDetach()
    }

    var listener: Listener? = null

    val preview: PreviewView by lazy { findViewById(R.id.ustno_scan_preview) }
    private val frozenImage: ImageView by lazy { findViewById(R.id.ustno_scan_frozen) }
    private val boxes: ScanBoxesView by lazy { findViewById(R.id.ustno_scan_boxes) }
    private val hint: TextView by lazy { findViewById(R.id.ustno_scan_hint) }
    private val flash: View by lazy { findViewById(R.id.ustno_scan_flash) }
    private val shutter: View by lazy { findViewById(R.id.ustno_scan_shutter) }
    private val retake: View by lazy { findViewById(R.id.ustno_scan_retake) }
    private val toast: TextView by lazy { findViewById(R.id.ustno_scan_toast) }
    private val permission: View by lazy { findViewById(R.id.ustno_scan_permission) }
    private val side: View by lazy { findViewById(R.id.ustno_scan_side) }
    private val bar: View by lazy { findViewById(R.id.ustno_scan_bar) }
    private val list: LinearLayout by lazy { findViewById(R.id.ustno_scan_list) }
    private val selectAllButtons: List<View> by lazy { listOf(R.id.ustno_scan_all_side, R.id.ustno_scan_all_bar).map { id -> findViewById<View>(id) } }
    private val insertButtons: List<TextView> by lazy { listOf(R.id.ustno_scan_insert_side, R.id.ustno_scan_insert_bar).map { id -> findViewById<TextView>(id) } }

    private var wide = false
    private val hideToast = Runnable { toast.visibility = GONE }

    /** Connects the buttons; call once after inflating. */
    fun bindButtons() {
        findViewById<View>(R.id.ustno_scan_close).setOnClickListener { listener?.onClose() }
        findViewById<View>(R.id.ustno_scan_keys).setOnClickListener { listener?.onShowKeys() }
        flash.setOnClickListener {
            it.isActivated = !it.isActivated
            listener?.onFlash(it.isActivated)
        }
        shutter.setOnClickListener { listener?.onShutter() }
        retake.setOnClickListener { listener?.onRetake() }
        findViewById<View>(R.id.ustno_scan_allow).setOnClickListener { listener?.onAllowCamera() }
        selectAllButtons.forEach { button -> button.setOnClickListener { listener?.onSelectAll() } }
        insertButtons.forEach { button -> button.setOnClickListener { if (button.isEnabled) listener?.onInsert() } }
        boxes.onBoxTap = { listener?.onBlockTap(it) }
        applyWidth(width)
    }

    /** Puts the screen into its start state: live picture, nothing found, flash off. */
    fun reset() {
        showFrozen(null)
        showBlocks(emptyList(), 0, 0) { false }
        flash.isActivated = false
        flash.visibility = GONE
        toast.removeCallbacks(hideToast)
        toast.visibility = GONE
        showPermissionPanel(false)
        setInsertCount(0)
    }

    fun showPermissionPanel(show: Boolean) {
        permission.visibility = if (show) VISIBLE else GONE
        hint.visibility = if (show) GONE else VISIBLE
        shutter.visibility = if (show) GONE else if (frozenImage.visibility == VISIBLE) GONE else VISIBLE
        findViewById<View>(R.id.ustno_scan_keys).visibility = if (show) GONE else VISIBLE
    }

    fun setFlashAvailable(available: Boolean) {
        flash.visibility = if (available) VISIBLE else GONE
    }

    /** Freezes the screen on [picture] (the view keeps it, the caller must not recycle it), or goes live again with null. */
    fun showFrozen(picture: Bitmap?) {
        val frozen = picture != null
        frozenImage.setImageBitmap(picture)
        frozenImage.visibility = if (frozen) VISIBLE else GONE
        shutter.visibility = if (frozen || permission.visibility == VISIBLE) GONE else VISIBLE
        retake.visibility = if (frozen) VISIBLE else GONE
    }

    fun showBlocks(blocks: List<OcrBlock>, frameWidth: Int, frameHeight: Int, isPicked: (Int) -> Boolean) {
        boxes.show(blocks, frameWidth, frameHeight, isPicked)
        list.removeAllViews()
        blocks.forEachIndexed { index, block -> list.addView(blockItem(index, block, isPicked(index))) }
    }

    fun setInsertCount(count: Int) {
        insertButtons.forEach {
            it.isEnabled = count > 0
            it.text = if (count > 0) context.getString(R.string.ustno_scan_insert_count, count)
            else context.getString(R.string.ustno_scan_insert)
        }
    }

    fun setHint(hintRes: Int) = hint.setText(hintRes)

    fun showToast(textRes: Int) {
        toast.setText(textRes)
        toast.visibility = VISIBLE
        toast.removeCallbacks(hideToast)
        toast.postDelayed(hideToast, TOAST_MS)
    }

    private fun blockItem(index: Int, block: OcrBlock, picked: Boolean): View {
        val density = resources.displayMetrics.density
        return TextView(context).apply {
            text = block.text
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            minHeight = (40 * density).toInt()
            setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
            setBackgroundResource(R.drawable.ustno_scan_item_bg)
            isActivated = picked
            if (picked) setTypeface(typeface, Typeface.BOLD)
            isClickable = true
            isFocusable = true
            setOnClickListener { listener?.onBlockTap(index) }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = (6 * density).toInt() }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyWidth(w)
    }

    private fun applyWidth(widthPx: Int) {
        if (widthPx <= 0) return
        wide = ScanLayout.isWide(widthPx, resources.displayMetrics.density)
        side.visibility = if (wide) VISIBLE else GONE
        bar.visibility = if (wide) GONE else VISIBLE
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        listener?.onConfigurationChange()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) listener?.onWindowFocus()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        toast.removeCallbacks(hideToast)
        listener?.onDetach()
    }

    private companion object {
        const val TOAST_MS = 1400L
    }
}
