package com.lwmoment.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.lwmoment.app.databinding.ActivityPhotoSessionBinding
import com.lwmoment.app.photo.PhotoSession
import com.lwmoment.app.usb.NikonPTPManager
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class PhotoSessionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPhotoSessionBinding
    private lateinit var nikonManager: NikonPTPManager
    private var imageCapture: ImageCapture? = null
    private lateinit var cameraExecutor: ExecutorService

    private val session = PhotoSession()
    private var currentPhotoIndex = 0
    private val TOTAL_PHOTOS = 3
    private var useTabletCam = false
    private var countDownTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPhotoSessionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        useTabletCam = intent.getBooleanExtra("USE_TABLET_CAM", false)
        cameraExecutor = Executors.newSingleThreadExecutor()

        setupUI()
        setupNikon()
        startCamera()
        startSessionAfterDelay()
    }

    private fun setupUI() {
        binding.photoCounter.text = "Foto 1 dari $TOTAL_PHOTOS"
        binding.photoStrip.visibility = View.GONE

        // Show captured thumbnails
        binding.thumb1.alpha = 0.3f
        binding.thumb2.alpha = 0.3f
        binding.thumb3.alpha = 0.3f
    }

    private fun setupNikon() {
        if (!useTabletCam) {
            nikonManager = NikonPTPManager(this)
            nikonManager.register()
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.viewFinder.surfaceProvider)
            }
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build()

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            } catch (e: Exception) {
                Toast.makeText(this, "Kamera gagal: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun startSessionAfterDelay() {
        binding.overlayText.text = "Bersiap..."
        binding.overlayText.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.Main).launch {
            delay(1500)
            captureNextPhoto()
        }
    }

    private fun captureNextPhoto() {
        if (currentPhotoIndex >= TOTAL_PHOTOS) {
            onAllPhotosCaptured()
            return
        }

        binding.photoCounter.text = "Foto ${currentPhotoIndex + 1} dari $TOTAL_PHOTOS"
        startCountdown(5) {
            takePhoto()
        }
    }

    private fun startCountdown(seconds: Int, onFinish: () -> Unit) {
        binding.countdownText.visibility = View.VISIBLE
        binding.overlayText.visibility = View.GONE

        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer((seconds * 1000).toLong(), 1000) {
            override fun onTick(ms: Long) {
                val sec = (ms / 1000 + 1).toInt()
                binding.countdownText.text = sec.toString()
                // Pulse animation
                binding.countdownText.animate()
                    .scaleX(1.3f).scaleY(1.3f).setDuration(300)
                    .withEndAction {
                        binding.countdownText.animate()
                            .scaleX(1f).scaleY(1f).setDuration(300).start()
                    }.start()
            }

            override fun onFinish() {
                binding.countdownText.visibility = View.GONE
                binding.flashOverlay.visibility = View.VISIBLE
                binding.flashOverlay.animate()
                    .alpha(0f).setDuration(400)
                    .withEndAction { binding.flashOverlay.visibility = View.GONE }
                    .start()
                onFinish()
            }
        }.start()
    }

    private fun takePhoto() {
        if (useTabletCam) {
            captureWithTabletCamera()
        } else {
            captureWithDSLR()
        }
    }

    private fun captureWithTabletCamera() {
        val imgCapture = imageCapture ?: return
        imgCapture.takePicture(
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)
                    image.close()
                    onPhotoCaptured(bytes)
                }

                override fun onError(e: ImageCaptureException) {
                    Toast.makeText(this@PhotoSessionActivity, "Gagal ambil foto", Toast.LENGTH_SHORT).show()
                    CoroutineScope(Dispatchers.Main).launch {
                        delay(1000)
                        captureNextPhoto()
                    }
                }
            }
        )
    }

    private fun captureWithDSLR() {
        CoroutineScope(Dispatchers.IO).launch {
            val photoBytes = nikonManager.triggerCapture()
            withContext(Dispatchers.Main) {
                if (photoBytes != null && photoBytes.isNotEmpty()) {
                    onPhotoCaptured(photoBytes)
                } else {
                    Toast.makeText(this@PhotoSessionActivity,
                        "DSLR tidak merespon, coba lagi", Toast.LENGTH_SHORT).show()
                    delay(1000)
                    captureNextPhoto()
                }
            }
        }
    }

    private fun onPhotoCaptured(bytes: ByteArray) {
        session.photos.add(bytes)

        // Update thumbnail strip
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val thumb = when (currentPhotoIndex) {
            0 -> binding.thumb1
            1 -> binding.thumb2
            2 -> binding.thumb3
            else -> null
        }
        thumb?.let {
            it.setImageBitmap(bmp)
            it.alpha = 1.0f
            it.animate().scaleX(1.1f).scaleY(1.1f).setDuration(150)
                .withEndAction { it.animate().scaleX(1f).scaleY(1f).start() }.start()
        }

        binding.photoStrip.visibility = View.VISIBLE
        currentPhotoIndex++

        CoroutineScope(Dispatchers.Main).launch {
            delay(800)
            captureNextPhoto()
        }
    }

    private fun onAllPhotosCaptured() {
        binding.countdownText.visibility = View.GONE
        binding.overlayText.text = "Semua foto diambil! ✨"
        binding.overlayText.visibility = View.VISIBLE

        // Pass session to FilterActivity
        SessionHolder.session = session

        CoroutineScope(Dispatchers.Main).launch {
            delay(1200)
            startActivity(Intent(this@PhotoSessionActivity, FilterActivity::class.java))
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
        cameraExecutor.shutdown()
        if (!useTabletCam) nikonManager.unregister()
    }
}

// Singleton to pass session between activities
object SessionHolder {
    var session: PhotoSession? = null
}
