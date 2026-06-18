package com.lwmoment.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.lwmoment.app.databinding.ActivityResultBinding
import com.lwmoment.app.photo.PhotoProcessor
import kotlinx.coroutines.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class ResultActivity : AppCompatActivity() {

    private lateinit var binding: ActivityResultBinding
    private var finalImagePath = ""
    private var finalBitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.progressBar.visibility = View.VISIBLE
        binding.contentLayout.visibility = View.GONE

        processAndShowResult()
        setupButtons()
    }

    private fun processAndShowResult() {
        val session = SessionHolder.session ?: run { finish(); return }

        CoroutineScope(Dispatchers.IO).launch {
            val photos = session.photos.mapNotNull { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }

            if (photos.isEmpty()) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ResultActivity, "Foto tidak valid", Toast.LENGTH_SHORT).show()
                    finish()
                }
                return@launch
            }

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val dir = File(getExternalFilesDir(null), "LWMoment/photos")
            dir.mkdirs()
            val outFile = File(dir, "lwmoment_$timestamp.jpg")
            finalImagePath = outFile.absolutePath

            val success = PhotoProcessor.composeFinalImage(
                this@ResultActivity,
                photos,
                session.selectedFilter,
                session.selectedFrame,
                finalImagePath
            )

            withContext(Dispatchers.Main) {
                binding.progressBar.visibility = View.GONE

                if (success) {
                    finalBitmap = BitmapFactory.decodeFile(finalImagePath)
                    binding.resultImage.setImageBitmap(finalBitmap)
                    binding.contentLayout.visibility = View.VISIBLE
                    generateQR(finalImagePath)

                    // Save to gallery
                    saveToGallery()
                } else {
                    Toast.makeText(this@ResultActivity, "Gagal memproses foto", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }

            photos.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    private fun generateQR(imagePath: String) {
        try {
            // QR code berisi path lokal atau bisa diganti URL cloud
            val content = "lwmoment://photo?path=$imagePath"
            val writer = MultiFormatWriter()
            val matrix = writer.encode(content, BarcodeFormat.QR_CODE, 400, 400)
            val encoder = BarcodeEncoder()
            val qrBitmap = encoder.createBitmap(matrix)
            binding.qrCode.setImageBitmap(qrBitmap)
            binding.qrCard.visibility = View.VISIBLE
        } catch (e: Exception) {
            binding.qrCard.visibility = View.GONE
        }
    }

    private fun saveToGallery() {
        try {
            val file = File(finalImagePath)
            val uri = Uri.fromFile(file)
            val mediaScanIntent = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, uri)
            sendBroadcast(mediaScanIntent)
        } catch (e: Exception) {}
    }

    private fun setupButtons() {
        // Share via WhatsApp
        binding.btnWhatsapp.setOnClickListener {
            val file = File(finalImagePath)
            if (!file.exists()) return@setOnClickListener
            val uri = FileProvider.getUriForFile(
                this, "com.lwmoment.app.fileprovider", file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Foto dari LW Moment ✨")
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(intent)
            } catch (e: Exception) {
                // WhatsApp tidak ada, share biasa
                intent.setPackage(null)
                startActivity(Intent.createChooser(intent, "Bagikan foto"))
            }
        }

        // Print
        binding.btnPrint.setOnClickListener {
            printPhoto()
        }

        // Download / share
        binding.btnShare.setOnClickListener {
            val file = File(finalImagePath)
            if (!file.exists()) return@setOnClickListener
            val uri = FileProvider.getUriForFile(
                this, "com.lwmoment.app.fileprovider", file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Bagikan foto LW Moment"))
        }

        // Foto lagi
        binding.btnRetake.setOnClickListener {
            SessionHolder.session = null
            startActivity(Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
            finish()
        }
    }

    private fun printPhoto() {
        val printManager = getSystemService(PRINT_SERVICE) as PrintManager
        val jobName = "LW Moment - ${System.currentTimeMillis()}"

        val printAdapter = object : android.print.PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = android.print.PrintDocumentInfo.Builder(jobName)
                    .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, newAttributes != oldAttributes)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: android.os.ParcelFileDescriptor,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    val fis = java.io.FileInputStream(finalImagePath)
                    val fos = java.io.FileOutputStream(destination.fileDescriptor)
                    fis.copyTo(fos)
                    fis.close()
                    callback.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }

        printManager.print(jobName, printAdapter, PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A6)
            .build()
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        finalBitmap?.recycle()
    }
}
