package com.example.kothaai

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.os.Bundle
import android.view.Surface
import android.view.TextureView
import android.widget.Button
import android.widget.LinearLayout

/** লাইভ ক্যামেরা প্রিভিউ, সামনে/পেছনে বদলানো যায় */
class CameraActivity : Activity(), TextureView.SurfaceTextureListener {
    private lateinit var view: TextureView
    private var camera: CameraDevice? = null
    private var front = false
    private var generation = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        view = TextureView(this)
        view.surfaceTextureListener = this
        val flip = Button(this).apply {
            text = "সামনে / পেছনে"
            setOnClickListener { front = !front; open() }
        }
        val width = resources.displayMetrics.widthPixels
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(view, LinearLayout.LayoutParams(width, width * 4 / 3))
            addView(flip)
        })
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 1)
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, results: IntArray) {
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) open() else finish()
    }

    private fun close() {
        generation++
        camera?.close()
        camera = null
    }

    private fun open() {
        close()
        val texture = view.surfaceTexture ?: return
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        val mine = generation
        try {
            val manager = getSystemService(CameraManager::class.java)
            val facing = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            val id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == facing
            } ?: return
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(device: CameraDevice) {
                    if (mine != generation) return device.close()
                    camera = device
                    preview(device, texture)
                }
                override fun onDisconnected(device: CameraDevice) = device.close()
                override fun onError(device: CameraDevice, error: Int) = device.close()
            }, null)
        } catch (e: Exception) {
            finish()
        }
    }

    @Suppress("DEPRECATION")
    private fun preview(device: CameraDevice, texture: SurfaceTexture) {
        try {
            texture.setDefaultBufferSize(640, 480)
            val surface = Surface(texture)
            val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            request.addTarget(surface)
            device.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (camera === device) session.setRepeatingRequest(request.build(), null, null)
                }
                override fun onConfigureFailed(session: CameraCaptureSession) {}
            }, null)
        } catch (e: Exception) {
            close()
        }
    }

    override fun onResume() { super.onResume(); open() }
    override fun onPause() { close(); super.onPause() }
    override fun onSurfaceTextureAvailable(s: SurfaceTexture, w: Int, h: Int) = open()
    override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) {}
    override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean { close(); return true }
    override fun onSurfaceTextureUpdated(s: SurfaceTexture) {}
}
