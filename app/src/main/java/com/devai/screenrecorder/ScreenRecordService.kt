package com.devai.screenrecorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScreenRecordService : Service() {
    private var recorder: MediaRecorder? = null
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var outputUri: Uri? = null
    private var outputDescriptor: android.os.ParcelFileDescriptor? = null
    private var stopping = false

    companion object {
        const val ACTION_START = "com.devai.screenrecorder.START"
        const val ACTION_STOP = "com.devai.screenrecorder.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"
        const val EXTRA_MIC = "include_mic"
        const val EXTRA_SCALE = "scale"
        const val EXTRA_BITRATE = "bitrate"
        const val EXTRA_FPS = "fps"
        private const val CHANNEL_ID = "screen_recording"
        private const val NOTIFICATION_ID = 41
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopRecording()
            ACTION_START -> {
                stopping = false
                startForegroundCompat()
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                val data = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                    else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_DATA)
                if (data == null) { stopRecording(); return START_NOT_STICKY }
                startRecording(
                    resultCode, data, intent.getBooleanExtra(EXTRA_MIC, false),
                    intent.getIntExtra(EXTRA_SCALE, 100),
                    intent.getIntExtra(EXTRA_BITRATE, 8_000_000),
                    intent.getIntExtra(EXTRA_FPS, 30)
                )
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Gravação de tela", NotificationManager.IMPORTANCE_LOW))
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        val notification = builder.setContentTitle("Dev Screen Recorder").setContentText("Captura de tela em andamento")
            .setSmallIcon(android.R.drawable.presence_video_online).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(NOTIFICATION_ID, notification)
    }

    private fun startRecording(resultCode: Int, data: Intent, withMic: Boolean, scale: Int, bitrate: Int, fps: Int) {
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopRecording() }
            }, null)

            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val safeScale = scale.coerceIn(50, 100)
            val width = ((metrics.widthPixels * safeScale / 100) / 2) * 2
            val height = ((metrics.heightPixels * safeScale / 100) / 2) * 2
            val name = "DEV_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/DevScreenRecorder")
            }
            outputUri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            outputDescriptor = outputUri?.let { contentResolver.openFileDescriptor(it, "w") } ?: error("Não foi possível criar o vídeo")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            recorder = mediaRecorder
            if (withMic) mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            mediaRecorder.setVideoSize(width, height)
            mediaRecorder.setVideoFrameRate(fps.coerceIn(24, 60))
            mediaRecorder.setVideoEncodingBitRate(bitrate.coerceIn(4_000_000, 12_000_000))
            if (withMic) {
                mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                mediaRecorder.setAudioEncodingBitRate(128_000)
                mediaRecorder.setAudioSamplingRate(44100)
            }
            mediaRecorder.setOutputFile(outputDescriptor!!.fileDescriptor)
            mediaRecorder.prepare()
            virtualDisplay = projection?.createVirtualDisplay("DevScreenRecorder", width, height, metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, mediaRecorder.surface, null, null)
            mediaRecorder.start()
        } catch (error: Exception) {
            Log.e("DevScreenRecorder", "Falha ao iniciar gravação", error)
            stopRecording()
        }
    }

    private fun stopRecording() {
        if (stopping) return
        stopping = true
        try { recorder?.stop() } catch (error: Exception) { Log.w("DevScreenRecorder", "Recorder stop", error) }
        try { virtualDisplay?.release() } catch (_: Exception) {}
        try { recorder?.reset(); recorder?.release() } catch (_: Exception) {}
        val activeProjection = projection
        projection = null
        try { activeProjection?.stop() } catch (_: Exception) {}
        try { outputDescriptor?.close() } catch (_: Exception) {}
        recorder = null
        virtualDisplay = null
        outputDescriptor = null
        if (outputUri != null) {
            try {
                val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                if (Build.VERSION.SDK_INT >= 29) contentResolver.update(outputUri!!, values, null, null)
            } catch (_: Exception) {}
        }
        outputUri = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (recorder != null || projection != null) stopRecording()
        super.onDestroy()
    }
}