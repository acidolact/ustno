// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import dev.ustno.keyboard.asr.TextInsert
import dev.ustno.keyboard.hide.HideHandleView
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.inputlogic.InputLogic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Scan mode of the keyboard: connects [ScanView], the camera, the text recognition and the text field.
 * The service closes it whenever the keyboard or the text field goes away, so the camera is never kept.
 * Pictures and text are only held in memory and never logged or saved. Main thread only
 * (except the camera callbacks, which hand over to the main thread).
 */
class ScanController(private val ime: LatinIME, private val inputLogic: InputLogic) {
    private val main = Handler(Looper.getMainLooper())
    private var inputView: View? = null
    private var view: ScanView? = null
    private var session: CameraSession? = null
    private var ocr: SerialOcr? = null
    private var scope: CoroutineScope? = null
    private val selection = ScanSelection()

    private var frameWidth = 0
    private var frameHeight = 0
    private var fullScreen = false
    private var failed = false
    private var recognizing = false

    /** The still the screen is frozen on, and the one the engine works on right now (maybe the same). */
    private var frozenBitmap: Bitmap? = null
    private var recognizingBitmap: Bitmap? = null

    /** The camera was asked for and the keyboard went away for the system request: open again when it is back. */
    private var reopenAfterPermission = false

    /** Whether the live search wants frames; read on the camera thread. */
    @Volatile private var live = false
    @Volatile private var busy = false
    @Volatile private var lastFrameAt = 0L

    val isOpen: Boolean get() = view?.visibility == View.VISIBLE

    /** Whether the scan screen takes the whole window, so that the service gives it the whole window to touch. */
    fun coversWholeWindow() = isOpen && fullScreen

    private val screenListener = object : ScanView.Listener {
        override fun onClose() = closeForGood()
        override fun onShowKeys() = closeForGood()
        override fun onShutter() = shoot()
        override fun onRetake() = retake()
        override fun onFlash(on: Boolean) {
            session?.setTorch(on)
        }
        override fun onSelectAll() {
            selection.pickAll()
            render()
        }
        override fun onInsert() = insert()
        override fun onBlockTap(index: Int) {
            selection.toggle(index)
            render()
        }
        override fun onAllowCamera() {
            reopenAfterPermission = true
            ime.startActivity(CameraPermission.requestIntent(ime))
        }
        override fun onWindowFocus() = recheckPermission()
        override fun onConfigurationChange() {
            // the keyboard changes its size: simplest and safest is to start again with the tap on the key
            if (isOpen) close()
        }
        override fun onDetach() = close()
    }

    /** Connects to the scan view of a newly created [inputView]. */
    fun attach(inputView: View) {
        close()
        this.inputView = inputView
        view = inputView.findViewById<ScanView>(R.id.ustno_scan_view)?.also {
            it.listener = screenListener
            it.bindButtons()
        }
    }

    /** The scan key was pressed. */
    fun open() {
        val scan = view ?: return
        if (isOpen) return
        if (ime.currentInputConnection == null) return
        if (TextInsert.isSensitiveField(ime.currentInputEditorInfo)) {
            toast(ime.getString(R.string.ustno_scan_sensitive))
            return
        }
        if (!ScanOcr.isAvailable(ime)) {
            toast(ime.getString(R.string.ustno_scan_ocr_unavailable))
            return
        }
        place(scan)
        scan.reset()
        selection.clear()
        failed = false
        recognizing = false
        render()
        scan.visibility = View.VISIBLE
        if (CameraPermission.isGranted(ime)) {
            reopenAfterPermission = false
            startCamera()
        } else {
            scan.showPermissionPanel(true)
        }
    }

    /** The service shows the input view again (for example after the system asked for camera access). */
    fun onStartInputView() {
        if (!reopenAfterPermission) return
        reopenAfterPermission = false
        if (CameraPermission.isGranted(ime)) open()
    }

    /** Stops the camera and the search, forgets everything found and shows the keys again. */
    fun close() {
        live = false
        session?.stop()
        session = null
        scope?.cancel()
        scope = null
        ocr?.close()
        ocr = null
        dropFrozen()
        selection.clear()
        recognizing = false
        busy = false
        fullScreen = false
        view?.let {
            it.reset()
            it.visibility = View.GONE
        }
    }

    /** Closing for good: no reopening after a permission request either. */
    fun closeForGood() {
        reopenAfterPermission = false
        close()
    }

    private fun recheckPermission() {
        val scan = view ?: return
        if (!isOpen || session != null || !CameraPermission.isGranted(ime)) return
        reopenAfterPermission = false
        scan.showPermissionPanel(false)
        startCamera()
    }

    private fun place(scan: ScanView) {
        val config = ime.resources.configuration
        val density = ime.resources.displayMetrics.density
        fullScreen = ScanLayout.coversWholeScreen(
            config.orientation == Configuration.ORIENTATION_LANDSCAPE, config.smallestScreenWidthDp)
        val params = scan.layoutParams
        params.height = if (fullScreen) ViewGroup.LayoutParams.MATCH_PARENT else {
            val frame = inputView?.findViewById<View>(R.id.main_keyboard_frame)
            val handle = inputView?.let { HideHandleView.shownHeight(it) } ?: 0
            ScanLayout.portraitHeight(frame?.height ?: 0, handle, density)
        }
        scan.layoutParams = params
    }

    private fun startCamera() {
        val scan = view ?: return
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        ocr = ScanOcr.create(ime)?.let { SerialOcr(it) }
        if (ocr == null) {
            toast(ime.getString(R.string.ustno_scan_ocr_unavailable))
            close()
            return
        }
        session = CameraSession(
            context = ime,
            wantsFrame = { live && !busy && SystemClock.uptimeMillis() - lastFrameAt >= LIVE_INTERVAL_MS },
            onFrame = { bitmap ->
                busy = true
                lastFrameAt = SystemClock.uptimeMillis()
                main.post { recognize(bitmap, forFrozen = false) }
            },
            onReady = { hasFlash ->
                scan.setFlashAvailable(hasFlash)
                live = true
            },
            onError = {
                toast(ime.getString(R.string.ustno_scan_camera_error))
                close()
            },
        ).also { it.start(scan.preview) }
    }

    /** The shutter: takes a picture and freezes the screen on it. */
    private fun shoot() {
        val camera = session ?: return
        if (frozenBitmap != null) return
        live = false
        camera.takePicture { picture ->
            if (!isOpen) {
                picture?.recycle()
            } else if (picture == null) {
                failed = true
                live = true
                render()
            } else {
                freeze(picture)
            }
        }
    }

    private fun freeze(picture: Bitmap) {
        dropFrozen()
        frozenBitmap = picture
        selection.clear()
        failed = false
        frameWidth = picture.width
        frameHeight = picture.height
        view?.showFrozen(picture)
        recognize(picture, forFrozen = true)
        render()
    }

    private fun retake() {
        dropFrozen()
        selection.clear()
        failed = false
        recognizing = false
        live = session != null
        render()
    }

    /** Lets go of the frozen picture; the engine may still be reading it, then the recognition recycles it. */
    private fun dropFrozen() {
        val picture = frozenBitmap ?: return
        frozenBitmap = null
        view?.showFrozen(null)
        if (picture !== recognizingBitmap) picture.recycle()
    }

    /** Recognizes [bitmap]: a frozen picture stays with the screen, a live frame is recycled afterwards. */
    private fun recognize(bitmap: Bitmap, forFrozen: Boolean) {
        val launcher = scope
        val serial = ocr
        if (launcher == null || serial == null || !isOpen) {
            if (!forFrozen) {
                bitmap.recycle()
                busy = false
            }
            return
        }
        val width = bitmap.width
        val height = bitmap.height
        if (forFrozen) {
            recognizing = true
            recognizingBitmap = bitmap
        }
        launcher.launch {
            try {
                // the shutter picture has priority: it waits for the frame being read, live frames give way to it
                val found = if (forFrozen) serial.recognizeStill(bitmap) else serial.recognizeLive(bitmap)
                val wanted = if (forFrozen) frozenBitmap === bitmap else frozenBitmap == null
                if (found != null && isOpen && wanted) {
                    val changed = selection.update(found)
                    val sizeChanged = frameWidth != width || frameHeight != height
                    frameWidth = width
                    frameHeight = height
                    val recovered = failed
                    failed = false
                    // a live result that matches what is on the screen is not drawn again
                    if (forFrozen || changed || sizeChanged || recovered) render()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (forFrozen && frozenBitmap === bitmap) {
                    failed = true
                    render()
                }
            } finally {
                if (forFrozen) {
                    if (recognizingBitmap === bitmap) {
                        recognizingBitmap = null
                        recognizing = false
                    }
                    if (frozenBitmap !== bitmap) bitmap.recycle()
                } else {
                    bitmap.recycle()
                    busy = false
                }
            }
        }
    }

    private fun insert() {
        val text = selection.pickedText()
        if (text.isBlank()) return
        // finishes a half typed word first, so that autocorrect leaves it alone and adds no space
        inputLogic.finishInput()
        val before = inputLogic.mConnection.getTextBeforeCursor(64, 0)
        ime.onTextInput(TextInsert.prepare(before, text))
        selection.clearPicks()
        render()
        view?.showToast(R.string.ustno_scan_inserted)
    }

    private fun render() {
        val scan = view ?: return
        scan.showBlocks(selection.blocks, frameWidth, frameHeight) { selection.isPicked(it) }
        scan.setInsertCount(selection.count)
        val hint = ScanHint.of(
            frozen = frozenBitmap != null,
            recognizing = recognizing,
            failed = failed,
            blocks = selection.blocks.size,
            picked = selection.count,
        )
        scan.setHint(hintText(hint))
    }

    private fun hintText(hint: ScanHint) = when (hint) {
        ScanHint.AIM -> R.string.ustno_scan_hint_aim
        ScanHint.PICKED -> R.string.ustno_scan_hint_picked
        ScanHint.FROZEN_PICK -> R.string.ustno_scan_hint_frozen_pick
        ScanHint.FROZEN_PICKED -> R.string.ustno_scan_hint_frozen_picked
        ScanHint.RECOGNIZING -> R.string.ustno_scan_hint_recognizing
        ScanHint.NOTHING_FOUND -> R.string.ustno_scan_hint_nothing
        ScanHint.ERROR -> R.string.ustno_scan_hint_error
    }

    private fun toast(text: String) = KeyboardSwitcher.getInstance().showToast(text, false)

    private companion object {
        /** The least time between two frames given to the live search. */
        const val LIVE_INTERVAL_MS = 700L
    }
}
