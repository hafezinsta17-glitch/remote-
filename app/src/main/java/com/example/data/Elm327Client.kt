package com.example.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.ElmDeviceItem
import com.example.model.ElmProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

data class ElmInitInfo(
    val adapterInfo: String,
    val protocolLabel: String,
    val batteryVoltage: Float?
)

class Elm327Client {

    private val commandMutex = Mutex()
    private var bluetoothSocket: BluetoothSocket? = null
    private var wifiSocket: Socket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    val isTransportOpen: Boolean
        get() = (bluetoothSocket?.isConnected == true) ||
            (wifiSocket?.isConnected == true && wifiSocket?.isClosed == false)

    fun hasBluetoothPermission(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun hasBluetoothScanPermission(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.BLUETOOTH_SCAN
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        val adapter = getBluetoothAdapter(context) ?: return false
        return try {
            adapter.isEnabled
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): List<ElmDeviceItem> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val adapter = getBluetoothAdapter(context) ?: return emptyList()
        return try {
            adapter.bondedDevices
                ?.mapNotNull { device ->
                    try {
                        val address = device?.address?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val name = try {
                            device.name?.takeIf { it.isNotBlank() } ?: "دستگاه بلوتوث ناشناس"
                        } catch (_: Exception) {
                            "دستگاه بلوتوث"
                        }
                        ElmDeviceItem(name = name, address = address)
                    } catch (_: Exception) {
                        null
                    }
                }
                ?.sortedByDescending { item ->
                    val u = item.name.uppercase()
                    u.contains("OBD") || u.contains("ELM") || u.contains("VLINK") || u.contains("SSAT")
                }
                .orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun connectBluetooth(
        context: Context,
        macAddress: String,
        protocol: ElmProtocol,
        onStep: (String) -> Unit
    ): Result<ElmInitInfo> = withContext(Dispatchers.IO) {
        if (!hasBluetoothPermission(context)) {
            return@withContext Result.failure(SecurityException("مجوز دسترسی به بلوتوث داده نشده است."))
        }
        val adapter = getBluetoothAdapter(context)
            ?: return@withContext Result.failure(IOException("این دستگاه فاقد بلوتوث است."))
        val enabled = try {
            adapter.isEnabled
        } catch (_: Exception) {
            false
        }
        if (!enabled) {
            return@withContext Result.failure(IOException("بلوتوث گوشی خاموش است. لطفاً آن را روشن کنید."))
        }

        disconnect()

        try {
            if (hasBluetoothScanPermission(context)) {
                try {
                    adapter.cancelDiscovery()
                } catch (_: Exception) {
                }
            }
            val device: BluetoothDevice = adapter.getRemoteDevice(macAddress)
            val deviceLabel = try {
                device.name?.takeIf { it.isNotBlank() } ?: macAddress
            } catch (_: Exception) {
                macAddress
            }
            onStep("در حال برقراری اتصال RFCOMM با $deviceLabel...")

            val socket = createRfcommSocketWithFallback(device)
            socket.connect()
            bluetoothSocket = socket
            inputStream = socket.inputStream
            outputStream = socket.outputStream

            val initInfo = runInitSequence(protocol, onStep)
            Result.success(initInfo)
        } catch (e: Exception) {
            disconnect()
            Result.failure(
                IOException("اتصال بلوتوث به ELM327 برقرار نشد: ${e.localizedMessage ?: "دستگاه پاسخ نداد"}")
            )
        }
    }

    suspend fun connectWifi(
        host: String,
        port: Int,
        protocol: ElmProtocol,
        onStep: (String) -> Unit
    ): Result<ElmInitInfo> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty() || port !in 1..65535) {
            return@withContext Result.failure(IllegalArgumentException("آدرس IP یا پورت وای‌فای نامعتبر است."))
        }
        disconnect()
        try {
            onStep("در حال اتصال TCP به $cleanHost:$port...")
            val socket = Socket()
            socket.connect(InetSocketAddress(cleanHost, port), 5000)
            socket.soTimeout = 3500
            wifiSocket = socket
            inputStream = socket.getInputStream()
            outputStream = socket.getOutputStream()

            val initInfo = runInitSequence(protocol, onStep)
            Result.success(initInfo)
        } catch (e: Exception) {
            disconnect()
            Result.failure(
                IOException("اتصال وای‌فای به آداپتور برقرار نشد: ${e.localizedMessage ?: "عدم پاسخ شبکه"}")
            )
        }
    }

    private suspend fun runInitSequence(
        protocol: ElmProtocol,
        onStep: (String) -> Unit
    ): ElmInitInfo {
        onStep("بازنشانی آداپتور (ATZ)...")
        val resetResp = sendRawInternal("ATZ", timeoutMs = 2800L)
        delay(350)

        onStep("تنظیم قالب پیام‌ها (ATE0 / ATL0 / ATS0)...")
        sendRawInternal("ATE0", timeoutMs = 1500L)
        sendRawInternal("ATL0", timeoutMs = 1500L)
        sendRawInternal("ATS0", timeoutMs = 1500L)
        sendRawInternal("ATH0", timeoutMs = 1500L)

        onStep("انتخاب پروتکل ${protocol.shortFa}...")
        sendRawInternal(protocol.command, timeoutMs = 2000L)

        val atiResp = sendRawInternal("ATI", timeoutMs = 1500L)
        val adapterInfo = listOf(atiResp, resetResp)
            .map { cleanText(it) }
            .firstOrNull { it.isNotBlank() && !ObdProtocolParser.isErrorResponse(it) }
            ?: "ELM327"

        val atdpResp = cleanText(sendRawInternal("ATDP", timeoutMs = 1800L))
        val protocolLabel = if (atdpResp.isNotBlank() && !ObdProtocolParser.isErrorResponse(atdpResp)) {
            atdpResp
        } else {
            protocol.labelFa
        }

        val voltRaw = sendRawInternal("ATRV", timeoutMs = 1500L)
        val batteryVoltage = ObdProtocolParser.parseVoltage(voltRaw)

        // Probe supported PIDs so KWP2000 / SSAT bus initializes cleanly
        onStep("همگام‌سازی با ECU (0100)...")
        sendRawInternal("0100", timeoutMs = 3000L)

        return ElmInitInfo(
            adapterInfo = adapterInfo,
            protocolLabel = protocolLabel,
            batteryVoltage = batteryVoltage
        )
    }

    suspend fun sendCommand(command: String, timeoutMs: Long = 2600L): Result<String> =
        withContext(Dispatchers.IO) {
            commandMutex.withLock {
                if (!isTransportOpen) {
                    return@withLock Result.failure(IOException("اتصال به آداپتور ELM327 برقرار نیست."))
                }
                try {
                    val response = sendRawInternal(command.trim().uppercase(), timeoutMs)
                    Result.success(response)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    fun disconnect() {
        try {
            inputStream?.close()
        } catch (_: Exception) {
        }
        try {
            outputStream?.close()
        } catch (_: Exception) {
        }
        try {
            bluetoothSocket?.close()
        } catch (_: Exception) {
        }
        try {
            wifiSocket?.close()
        } catch (_: Exception) {
        }
        inputStream = null
        outputStream = null
        bluetoothSocket = null
        wifiSocket = null
    }

    private fun createRfcommSocketWithFallback(device: BluetoothDevice): BluetoothSocket {
        return try {
            device.createRfcommSocketToServiceRecord(SPP_UUID)
        } catch (_: Exception) {
            @Suppress("UNCHECKED_CAST")
            val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            method.invoke(device, 1) as BluetoothSocket
        }
    }

    private fun sendRawInternal(command: String, timeoutMs: Long): String {
        val out = outputStream ?: throw IOException("خروجی ارتباط بسته است.")
        val input = inputStream ?: throw IOException("ورودی ارتباط بسته است.")

        // Drain any stale bytes before writing
        try {
            while (input.available() > 0) {
                input.read()
            }
        } catch (_: Exception) {
        }

        out.write((command + "\r").toByteArray(Charsets.US_ASCII))
        out.flush()

        val sb = StringBuilder(64)
        val buffer = ByteArray(256)
        val deadline = System.currentTimeMillis() + timeoutMs

        while (System.currentTimeMillis() < deadline) {
            val available = try {
                input.available()
            } catch (_: IOException) {
                throw IOException("ارتباط با دیاگ قطع شد.")
            }
            if (available > 0) {
                val read = input.read(buffer, 0, minOf(available, buffer.size))
                if (read == -1) break
                val chunk = String(buffer, 0, read, Charsets.US_ASCII)
                sb.append(chunk)
                if (sb.indexOf('>') >= 0) break
            } else {
                try {
                    Thread.sleep(25)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }

        return sb.toString()
            .replace(">", "")
            .replace("\r", "\n")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(command, ignoreCase = true) }
            .joinToString(" ")
            .trim()
    }

    private fun cleanText(raw: String): String =
        raw.replace(">", "")
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun getBluetoothAdapter(context: Context): BluetoothAdapter? {
        return try {
            val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            mgr?.adapter
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
