package com.lwmoment.app.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.*
import android.os.Build
import android.util.Log
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Nikon D3400 USB PTP (Picture Transfer Protocol) Manager
 * Handles USB communication for triggering shutter & downloading photos
 */
class NikonPTPManager(private val context: Context) {

    companion object {
        private const val TAG = "NikonPTP"
        private const val ACTION_USB_PERMISSION = "com.lwmoment.app.USB_PERMISSION"
        private const val NIKON_VENDOR_ID = 0x04B0
        private const val D3400_PRODUCT_ID = 0x043D

        // PTP Operation Codes
        private const val PTP_OC_GetDeviceInfo = 0x1001
        private const val PTP_OC_OpenSession = 0x1002
        private const val PTP_OC_CloseSession = 0x1003
        private const val PTP_OC_GetObjectHandles = 0x1007
        private const val PTP_OC_GetObjectInfo = 0x1008
        private const val PTP_OC_GetObject = 0x1009
        private const val PTP_OC_InitiateCapture = 0x100E
        private const val PTP_OC_Nikon_InitiateCaptureRecInMedia = 0x90C0

        // PTP Response Codes
        private const val PTP_RC_OK = 0x2001

        private const val TIMEOUT = 5000
        private const val BULK_TIMEOUT = 10000
    }

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private var usbDevice: UsbDevice? = null
    private var usbConnection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var bulkIn: UsbEndpoint? = null
    private var bulkOut: UsbEndpoint? = null

    private var transactionId = 1
    private var sessionId = 1
    private var isSessionOpen = false

    var onConnectionChanged: ((Boolean) -> Unit)? = null
    var onPhotoReady: ((ByteArray) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                        device?.let { connectToDevice(it) }
                    } else {
                        onError?.invoke("Izin USB ditolak")
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    scanForNikon()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    disconnect()
                }
            }
        }
    }

    fun register() {
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(usbReceiver, filter)
        }
        scanForNikon()
    }

    fun unregister() {
        try { context.unregisterReceiver(usbReceiver) } catch (e: Exception) {}
        disconnect()
    }

    fun scanForNikon() {
        val deviceList = usbManager.deviceList
        for ((_, device) in deviceList) {
            if (device.vendorId == NIKON_VENDOR_ID) {
                Log.d(TAG, "Nikon ditemukan: ${device.productName}")
                requestPermissionAndConnect(device)
                return
            }
        }
        Log.d(TAG, "Nikon tidak ditemukan")
    }

    private fun requestPermissionAndConnect(device: UsbDevice) {
        if (usbManager.hasPermission(device)) {
            connectToDevice(device)
        } else {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                PendingIntent.FLAG_MUTABLE else 0
            val permIntent = PendingIntent.getBroadcast(
                context, 0, Intent(ACTION_USB_PERMISSION), flags
            )
            usbManager.requestPermission(device, permIntent)
        }
    }

    private fun connectToDevice(device: UsbDevice) {
        usbDevice = device
        usbConnection = usbManager.openDevice(device)
        if (usbConnection == null) {
            onError?.invoke("Gagal buka koneksi USB")
            return
        }

        // Cari interface PTP (class 6 = Still Image)
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.interfaceClass == UsbConstants.USB_CLASS_STILL_IMAGE) {
                usbInterface = intf
                usbConnection?.claimInterface(intf, true)

                for (j in 0 until intf.endpointCount) {
                    val ep = intf.getEndpoint(j)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.direction == UsbConstants.USB_DIR_IN) bulkIn = ep
                        else bulkOut = ep
                    }
                }
                break
            }
        }

        if (bulkIn == null || bulkOut == null) {
            onError?.invoke("Endpoint USB tidak ditemukan")
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                openSession()
                withContext(Dispatchers.Main) {
                    onConnectionChanged?.invoke(true)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError?.invoke("Gagal buka sesi PTP: ${e.message}")
                }
            }
        }
    }

    private fun disconnect() {
        CoroutineScope(Dispatchers.IO).launch {
            if (isSessionOpen) closeSession()
            usbInterface?.let { usbConnection?.releaseInterface(it) }
            usbConnection?.close()
            usbConnection = null
            usbDevice = null
            isSessionOpen = false
            withContext(Dispatchers.Main) {
                onConnectionChanged?.invoke(false)
            }
        }
    }

    val isConnected get() = usbConnection != null && isSessionOpen

    // ── PTP SESSION ──
    private fun openSession() {
        val response = sendPTPCommand(PTP_OC_OpenSession, listOf(sessionId))
        if (response?.responseCode == PTP_RC_OK) {
            isSessionOpen = true
            Log.d(TAG, "PTP Session dibuka")
        }
    }

    private fun closeSession() {
        if (isSessionOpen) {
            sendPTPCommand(PTP_OC_CloseSession, emptyList())
            isSessionOpen = false
        }
    }

    // ── TRIGGER CAPTURE ──
    suspend fun triggerCapture(): ByteArray? = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext null

        Log.d(TAG, "Trigger capture...")

        // Initiate capture
        val captureResp = sendPTPCommand(
            PTP_OC_Nikon_InitiateCaptureRecInMedia,
            listOf(0xFFFFFFFF.toInt(), 0x0000)
        )

        if (captureResp?.responseCode != PTP_RC_OK) {
            // Fallback to standard capture
            sendPTPCommand(PTP_OC_InitiateCapture, listOf(0x00000000, 0x00000000))
        }

        // Tunggu foto siap (polling)
        delay(2000)

        // Get latest photo
        return@withContext downloadLatestPhoto()
    }

    private fun downloadLatestPhoto(): ByteArray? {
        // Get object handles
        val handlesResp = sendPTPCommandWithData(
            PTP_OC_GetObjectHandles,
            listOf(0xFFFFFFFF, 0x00000000, 0xFFFFFFFF)
        ) ?: return null

        if (handlesResp.data.isEmpty()) return null

        // Parse handles
        val buf = ByteBuffer.wrap(handlesResp.data).order(ByteOrder.LITTLE_ENDIAN)
        val count = buf.int
        if (count == 0) return null

        val latestHandle = buf.int // ambil yang pertama (terbaru)

        // Download object
        val objResp = sendPTPCommandWithData(PTP_OC_GetObject, listOf(latestHandle))
        return objResp?.data
    }

    // ── PTP PROTOCOL ──
    private data class PTPResponse(val responseCode: Int, val data: ByteArray = ByteArray(0))

    private fun sendPTPCommand(opCode: Int, params: List<Int>): PTPResponse? {
        val packet = buildOperationPacket(opCode, params)
        val sent = usbConnection?.bulkTransfer(bulkOut, packet, packet.size, TIMEOUT) ?: -1
        if (sent < 0) return null
        return readResponse()
    }

    private fun sendPTPCommandWithData(opCode: Int, params: List<Int>): PTPResponse? {
        val packet = buildOperationPacket(opCode, params)
        val sent = usbConnection?.bulkTransfer(bulkOut, packet, packet.size, TIMEOUT) ?: -1
        if (sent < 0) return null

        val data = readDataPhase() ?: return null
        val response = readResponse() ?: return null
        return PTPResponse(response.responseCode, data)
    }

    private fun buildOperationPacket(opCode: Int, params: List<Int>): ByteArray {
        val paramSize = params.size * 4
        val totalSize = 12 + paramSize
        val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(totalSize)           // length
        buf.putShort(0x0001)            // type: command
        buf.putShort(opCode.toShort())  // operation code
        buf.putInt(transactionId++)     // transaction ID
        params.forEach { buf.putInt(it) }
        return buf.array()
    }

    private fun readResponse(): PTPResponse? {
        val buf = ByteArray(512)
        val read = usbConnection?.bulkTransfer(bulkIn, buf, buf.size, TIMEOUT) ?: return null
        if (read < 12) return null
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        bb.int  // length
        bb.short // type
        val responseCode = bb.short.toInt() and 0xFFFF
        return PTPResponse(responseCode)
    }

    private fun readDataPhase(): ByteArray? {
        val header = ByteArray(12)
        val read = usbConnection?.bulkTransfer(bulkIn, header, header.size, BULK_TIMEOUT) ?: return null
        if (read < 12) return null

        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val totalLength = bb.int
        val dataLength = totalLength - 12

        if (dataLength <= 0) return ByteArray(0)

        val baos = ByteArrayOutputStream()
        var remaining = dataLength
        val chunk = ByteArray(65536)

        while (remaining > 0) {
            val toRead = minOf(remaining, chunk.size)
            val r = usbConnection?.bulkTransfer(bulkIn, chunk, toRead, BULK_TIMEOUT) ?: break
            if (r < 0) break
            baos.write(chunk, 0, r)
            remaining -= r
        }

        return baos.toByteArray()
    }
}
