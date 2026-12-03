// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Lifecycle for the camera: an input method service has none of its own. Main thread only. */
internal class ScanLifecycle : LifecycleOwner {
    private val registry = LifecycleRegistry(this)

    override val lifecycle: Lifecycle get() = registry

    fun start() {
        registry.currentState = Lifecycle.State.STARTED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/**
 * The camera: live preview, frames for the live search and a still for the shutter.
 * Nothing is saved: frames are handed over as bitmaps which the receiver owns and recycles.
 * Everything but [takePicture]'s callback and [onFrame] runs on the main thread.
 */
internal class CameraSession(
    private val context: Context,
    /** Whether the live search wants another frame now; called on the analysis thread. */
    private val wantsFrame: () -> Boolean,
    /** A frame for the live search, upright; called on the analysis thread. */
    private val onFrame: (Bitmap) -> Unit,
    /** Called on the main thread when the camera is bound, with whether the phone has a flash. */
    private val onReady: (hasFlash: Boolean) -> Unit,
    /** Called on the main thread when the camera cannot be used. */
    private val onError: () -> Unit,
) {
    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)
    private var worker: ExecutorService? = null
    private var lifecycleOwner: ScanLifecycle? = null
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var capture: ImageCapture? = null
    @Volatile private var stopped = true

    fun start(previewView: PreviewView) {
        stop()
        stopped = false
        worker = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (stopped) return@addListener
            val cameraProvider = try {
                future.get()
            } catch (e: Exception) {
                onError()
                return@addListener
            }
            provider = cameraProvider
            bind(cameraProvider, previewView)
        }, mainExecutor)
    }

    private fun bind(cameraProvider: ProcessCameraProvider, previewView: PreviewView) {
        previewView.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        val preview = Preview.Builder().build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        val still = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(selector(2048, 1536))
            .build()
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setResolutionSelector(selector(1280, 960))
            .build()
        analysis.setAnalyzer(worker ?: return) { image -> analyze(image) }

        val owner = ScanLifecycle()
        owner.start()
        lifecycleOwner = owner
        cameraProvider.unbindAll()
        val bound = try {
            cameraProvider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, still, analysis)
        } catch (e: IllegalArgumentException) {
            // this camera cannot do the three at once: no live search, the shutter still works
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, still)
            } catch (e2: IllegalArgumentException) {
                null
            }
        }
        if (bound == null) {
            onError()
            return
        }
        camera = bound
        capture = still
        onReady(bound.cameraInfo.hasFlashUnit())
    }

    private fun analyze(image: ImageProxy) {
        try {
            if (stopped || !wantsFrame()) return
            onFrame(image.toUprightBitmap())
        } catch (e: RuntimeException) {
            // a frame which cannot be converted is skipped
        } finally {
            image.close()
        }
    }

    fun setTorch(on: Boolean) {
        camera?.cameraControl?.enableTorch(on)
    }

    /** Takes one picture; [onResult] gets it on the main thread (null when it failed) and owns the bitmap. */
    fun takePicture(onResult: (Bitmap?) -> Unit) {
        val still = capture
        val executor = worker
        if (still == null || executor == null) {
            onResult(null)
            return
        }
        still.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bitmap = try {
                    image.toUprightBitmap()
                } catch (e: RuntimeException) {
                    null
                } finally {
                    image.close()
                }
                mainExecutor.execute { if (stopped) bitmap?.recycle() else onResult(bitmap) }
            }

            override fun onError(exception: ImageCaptureException) {
                mainExecutor.execute { if (!stopped) onResult(null) }
            }
        })
    }

    /** Releases the camera. Safe to call again. */
    fun stop() {
        stopped = true
        camera?.cameraControl?.enableTorch(false)
        provider?.unbindAll()
        lifecycleOwner?.destroy()
        worker?.shutdown()
        camera = null
        capture = null
        provider = null
        lifecycleOwner = null
        worker = null
    }

    private fun selector(width: Int, height: Int) = ResolutionSelector.Builder()
        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        .setResolutionStrategy(ResolutionStrategy(Size(width, height), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
        .build()
}

/** The picture of this image turned the right way up. */
private fun ImageProxy.toUprightBitmap(): Bitmap {
    val raw = toBitmap()
    val degrees = imageInfo.rotationDegrees
    if (degrees == 0) return raw
    val turned = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)
    if (turned !== raw) raw.recycle()
    return turned
}
