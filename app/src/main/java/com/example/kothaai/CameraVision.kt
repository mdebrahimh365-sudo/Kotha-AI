package com.example.kothaai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.Rect
import android.hardware.camera2.params.MeteringRectangle
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Base64
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream

/**
 * লাইভ ক্যামেরা প্রিভিউ (Camera2; বাড়তি কোনো লাইব্রেরি লাগে না)। ছবি ফোনের ভেতরেই থাকে:
 * শুধু ব্যবহারকারী "বিশ্লেষণ" বোতাম চাপলে একটা ফ্রেম ছোট করে Gemini-কে পাঠানো হয় (Key থাকলে)।
 * সব ফাংশন main thread থেকে ডাকতে হবে; CAMERA অনুমতি আগে নিয়ে রাখতে হবে।
 */
object CameraVision {

    /** প্রিভিউ চালু আছে কি না (UI এটা দেখে) */
    var running by mutableStateOf(false)
        private set

    /** true = সামনের (সেলফি) ক্যামেরা */
    var front by mutableStateOf(false)
        private set

    /** ব্যবহারকারীকে দেখানোর অবস্থা/ত্রুটির লেখা */
    var note by mutableStateOf("")
        private set

    /** প্রিভিউয়ের দৃশ্যমান চওড়া÷উচ্চতা (পর্দার ঘোরানো ধরে); UI এই অনুপাতে ভিউ বসায় */
    var aspect by mutableStateOf(3f / 4f)
        private set
    var flashEnabled by mutableStateOf(false)
        private set
    @set:JvmName("setScanModeInternal")
    var scanMode by mutableStateOf("GENERAL")
        private set

    private var appContext: Context? = null
    private var view: TextureView? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var thread: HandlerThread? = null
    private var bg: Handler? = null
    private val main = Handler(Looper.getMainLooper())
    private var previewSize = Size(1280, 720)
    private var sensorOrientation = 90
    private var generation = 0

    fun attach(textureView: TextureView) {
        view = textureView
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                if (running && device == null) openCamera()
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                configureTransform(width, height)
            }

            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                closeCamera()
                return true
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
        if (running && textureView.isAvailable && device == null) openCamera()
    }

    /** textureView দিলে শুধু সেই ভিউ-ই ছাড়ে (অন্য স্ক্রিনের ভিউ ভুলে বন্ধ হয় না); না দিলে বর্তমানটা */
    fun detach(textureView: TextureView? = null) {
        if (textureView != null && view !== textureView) return
        view?.surfaceTextureListener = null
        view = null
        closeCamera()
    }

    fun start(context: Context, useFront: Boolean) {
        appContext = context.applicationContext
        front = useFront
        note = "ক্যামেরা চালু হচ্ছে…"
        running = true
        if (view?.isAvailable == true) openCamera()
    }

    fun stop() {
        running = false
        if (flashEnabled) {
            appContext?.let { PhoneTools.setTorch(it, false) }
            flashEnabled = false
        }
        note = ""
        closeCamera()
    }

    fun setScanMode(mode: String) { scanMode = mode.takeIf { it in listOf("GENERAL", "TEXT", "OBJECT") } ?: "GENERAL" }

    fun toggleFlash(context: Context): Boolean {
        val next = !flashEnabled
        val result = PhoneTools.setTorch(context, next)
        if (result != null) { note = result; return false }
        flashEnabled = next
        return true
    }

    /** স্ক্রিনে ট্যাপের স্থান অনুযায়ী অটোফোকাস/এক্সপোজার মিটারিং। */
    fun focusAt(x: Float, y: Float, width: Int, height: Int) {
        val cam = device ?: return
        val active = appContext?.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val id = active.cameraIdList.firstOrNull { candidate -> try { active.getCameraCharacteristics(candidate).get(CameraCharacteristics.LENS_FACING) == if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK } catch (_: Exception) { false } } ?: return
        val rect = try { active.getCameraCharacteristics(id).get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) } catch (_: Exception) { null } ?: return
        val nx = (x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
        val ny = (y / height.coerceAtLeast(1)).coerceIn(0f, 1f)
        val cx = (rect.left + nx * rect.width()).toInt().coerceIn(rect.left + 50, rect.right - 50)
        val cy = (rect.top + ny * rect.height()).toInt().coerceIn(rect.top + 50, rect.bottom - 50)
        val area = Rect(cx - 50, cy - 50, cx + 50, cy + 50)
        try {
            val builder = cam.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            session?.let { activeSession ->
                val surface = view?.surfaceTexture?.let { Surface(it) } ?: return
                builder.addTarget(surface)
                builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_AUTO)
                builder.set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(MeteringRectangle(area, MeteringRectangle.METERING_WEIGHT_MAX)))
                builder.set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(MeteringRectangle(area, MeteringRectangle.METERING_WEIGHT_MAX)))
                builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_START)
                activeSession.capture(builder.build(), null, bg)
            }
        } catch (_: Exception) { note = "ফোকাস সেট করা যায়নি" }
    }

    /** সামনে/পিছনের ক্যামেরা বদল */
    fun switchLens() {
        front = !front
        if (running) {
            closeCamera()
            note = if (front) "সামনের ক্যামেরা চালু হচ্ছে…" else "পিছনের ক্যামেরা চালু হচ্ছে…"
            if (view?.isAvailable == true) openCamera()
        }
    }

    private fun closeCamera() {
        generation++
        try { session?.close() } catch (e: Exception) { }
        try { device?.close() } catch (e: Exception) { }
        session = null
        device = null
        thread?.quitSafely()
        thread = null
        bg = null
    }

    private fun fail(text: String) {
        main.post {
            note = text
            running = false
            closeCamera()
        }
    }

    private fun displayRotationDegrees(context: Context): Int {
        @Suppress("DEPRECATION")
        val rotation = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
        return when (rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
    }

    private fun openCamera() {
        val ctx = appContext ?: return
        val tv = view ?: return
        val gen = ++generation
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        try {
            val wanted = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            var id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == wanted }
            if (id == null) {
                id = cm.cameraIdList.firstOrNull() ?: return fail("এই ফোনে ক্যামেরা পেলাম না।")
                val actualFront = cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
                main.post {
                    front = actualFront
                    note = "এই ফোনে ${if (wanted == CameraCharacteristics.LENS_FACING_FRONT) "সামনের" else "পিছনের"} ক্যামেরা নেই, তাই অন্যটা চালালাম।"
                }
            }
            val ch = cm.getCameraCharacteristics(id)
            sensorOrientation = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            val sizes = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(SurfaceTexture::class.java).orEmpty()
            // ১৩ লাখ পিক্সেলের মধ্যে সবচেয়ে বড় মাপ; ১৬:৯ বা ৪:৩ আগে
            previewSize = sizes
                .filter { it.width.toLong() * it.height <= 1_300_000L && it.width >= it.height }
                .sortedWith(compareByDescending<Size> { it.width.toLong() * it.height })
                .firstOrNull() ?: sizes.minByOrNull { it.width.toLong() * it.height } ?: Size(640, 480)
            val swapped = ((sensorOrientation - displayRotationDegrees(ctx) + 360) % 360) % 180 != 0
            val ratio = if (swapped) previewSize.height.toFloat() / previewSize.width else previewSize.width.toFloat() / previewSize.height
            main.post { aspect = ratio }

            val t = HandlerThread("kotha-camera").also { it.start() }
            thread = t
            val handler = Handler(t.looper)
            bg = handler
            cm.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (gen != generation) { camera.close(); return }
                    device = camera
                    startPreview(camera, tv, handler, gen)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    if (gen == generation) fail("ক্যামেরা বিচ্ছিন্ন হয়ে গেছে, হয়তো অন্য অ্যাপ ব্যবহার করছে।")
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    if (gen == generation) fail("ক্যামেরা চালু করা গেল না (কোড $error)।")
                }
            }, handler)
        } catch (e: SecurityException) {
            fail("ক্যামেরার অনুমতি দাও।")
        } catch (e: CameraAccessException) {
            fail("ক্যামেরায় ঢুকতে পারলাম না, হয়তো অন্য অ্যাপ ব্যবহার করছে।")
        } catch (e: Exception) {
            fail("ক্যামেরা চালু করতে সমস্যা হলো।")
        }
    }

    private fun startPreview(camera: CameraDevice, tv: TextureView, handler: Handler, gen: Int) {
        try {
            val st = tv.surfaceTexture ?: return fail("প্রিভিউ-সারফেস তৈরি হয়নি।")
            st.setDefaultBufferSize(previewSize.width, previewSize.height)
            val surface = Surface(st)
            val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(surface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }
            @Suppress("DEPRECATION")
            camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(s: CameraCaptureSession) {
                    if (gen != generation) { s.close(); return }
                    session = s
                    try {
                        s.setRepeatingRequest(builder.build(), null, handler)
                        main.post {
                            note = if (front) "সামনের ক্যামেরা চলছে" else "পিছনের ক্যামেরা চলছে"
                            configureTransform(tv.width, tv.height)
                        }
                    } catch (e: Exception) {
                        fail("প্রিভিউ চালানো গেল না।")
                    }
                }

                override fun onConfigureFailed(s: CameraCaptureSession) = fail("ক্যামেরা-সেশন তৈরি হলো না।")
            }, handler)
        } catch (e: Exception) {
            fail("প্রিভিউ শুরু করতে পারলাম না।")
        }
    }

    /** পোর্ট্রেটে সিস্টেমই ঘুরিয়ে দেয়; পর্দা আড়াআড়ি ঘুরলে Camera2 নমুনার মতো ম্যাট্রিক্স লাগে */
    private fun configureTransform(viewW: Int, viewH: Int) {
        val tv = view ?: return
        val ctx = appContext ?: return
        if (viewW == 0 || viewH == 0) return
        val rotation = displayRotationDegrees(ctx)
        val matrix = Matrix()
        if (rotation == 90 || rotation == 270) {
            val viewRect = RectF(0f, 0f, viewW.toFloat(), viewH.toFloat())
            val bufferRect = RectF(0f, 0f, previewSize.height.toFloat(), previewSize.width.toFloat())
            bufferRect.offset(viewRect.centerX() - bufferRect.centerX(), viewRect.centerY() - bufferRect.centerY())
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
            val scale = maxOf(viewH.toFloat() / previewSize.height, viewW.toFloat() / previewSize.width)
            matrix.postScale(scale, scale, viewRect.centerX(), viewRect.centerY())
            val quarter = if (rotation == 90) -1f else 1f
            matrix.postRotate(90f * quarter, viewRect.centerX(), viewRect.centerY())
        } else if (rotation == 180) {
            matrix.postRotate(180f, viewW / 2f, viewH / 2f)
        }
        tv.setTransform(matrix)
    }

    /** এখনকার প্রিভিউ থেকে একটা ফ্রেম: বড় দিক ≤ ১০২৪ পিক্সেল, JPEG, base64। প্রিভিউ না চললে null */
    fun frameBase64(): String? {
        val tv = view ?: return null
        if (!running || !tv.isAvailable || tv.width == 0 || tv.height == 0) return null
        return try {
            val scale = minOf(1f, 1024f / maxOf(tv.width, tv.height))
            val bmp: Bitmap = tv.getBitmap((tv.width * scale).toInt().coerceAtLeast(1), (tv.height * scale).toInt().coerceAtLeast(1))
                ?: return null
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 72, out)
            bmp.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        }
    }
}
