package com.fingergesture

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Notification
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Build
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import java.util.concurrent.Executors

class CameraService : LifecycleService() {
    companion object { @Volatile var running = false }
    private var landmarker: HandLandmarker? = null
    private val exec = Executors.newSingleThreadExecutor()
    private lateinit var engine: GestureEngine

    override fun onCreate() {
        super.onCreate()
        running = true
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("fg", "Finger Gesture", NotificationManager.IMPORTANCE_LOW))
        val n: Notification = Notification.Builder(this, "fg")
            .setContentTitle("Finger Gesture شغال")
            .setContentText("الكاميرا بتتابع حركات إيدك")
            .setSmallIcon(android.R.drawable.ic_menu_camera).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        else startForeground(1, n)

        engine = GestureEngine(this)
        val opts = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
            .setNumHands(1)
            .setRunningMode(RunningMode.IMAGE)
            .build()
        landmarker = HandLandmarker.createFromOptions(this, opts)

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
            analysis.setAnalyzer(exec) { proxy ->
                try {
                    val bmp = proxy.toBitmap()
                    val m = Matrix().apply { postRotate(proxy.imageInfo.rotationDegrees.toFloat()) }
                    val rot = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                    val res = landmarker?.detect(BitmapImageBuilder(rot).build())
                    val lm = res?.landmarks()?.firstOrNull()
                    engine.onResult(lm, rot.width.toFloat() / rot.height)
                } catch (e: Exception) {
                    Log.e("FG", "analyze", e)
                } finally { proxy.close() }
            }
            provider.unbindAll()
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        running = false
        landmarker?.close()
        exec.shutdown()
    }
}
