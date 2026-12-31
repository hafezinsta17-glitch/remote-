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
import com.example.model.ElmHeaderProfile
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
    val headerLabel: String,
    val batteryVoltage: Float?,
    val ecuResponding: Boolean,
    val supportedPids: Set<Int> = emptySet(),
    val diagnosticHintFa: String? = null
)

private data class ProbeCandidate(
    val protocol: ElmProtocol,
    val header: ElmHeaderProfile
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
        headerProfile: ElmHeaderProfile,
        onStep: (String) -> Unit,
        onLog: (String, String, Boolean) -> Unit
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

            val initInfo = runInitAndProbe(protocol, headerProfile, onStep, onLog)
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
        headerProfile: ElmHeaderProfile,
        onStep: (String) -> Unit,
        onLog: (String, String, Boolean) -> Unit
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
            socket.soTimeout = 4500
            wifiSocket = socket
            inputStream = socket.getInputStream()
            outputStream = socket.getOutputStream()

            val initInfo = runInitAndProbe(protocol, headerProfile, onStep, onLog)
            Result.success(initInfo)
        } catch (e: Exception) {
            disconnect()
            Result.failure(
                IOException("اتصال وای‌فای به آداپتور برقرار نشد: ${e.localizedMessage ?: "عدم پاسخ شبکه"}")
            )
        }
    }

    suspend fun probeSsatSession(
        preferredProtocol: ElmProtocol,
        preferredHeader: ElmHeaderProfile,
        onStep: (String) -> Unit,
        onLog: (String, String, Boolean) -> Unit
    ): Result<ElmInitInfo> = withContext(Dispatchers.IO) {
        commandMutex.withLock {
            if (!isTransportOpen) {
                return@withLock Result.failure(IOException("اتصال به آداپتور ELM327 برقرار نیست."))
            }
            try {
                val atiResp = cleanText(sendRawInternal("ATI", timeoutMs = 1500L))
                val adapterInfo = atiResp.takeIf { it.isNotBlank() && !ObdProtocolParser.isErrorResponse(it) } ?: "ELM327"
                val voltRaw = sendRawInternal("ATRV", timeoutMs = 1500L)
                val batteryVoltage = ObdProtocolParser.parseVoltage(voltRaw)
                val info = probeCandidatesInternal(
                    adapterInfo = adapterInfo,
                    batteryVoltage = batteryVoltage,
                    suspectedV21 = adapterInfo.contains("v2.1", ignoreCase = true),
                    preferredProtocol = preferredProtocol,
                    preferredHeader = preferredHeader,
                    forceAutoScan = true,
                    onStep = onStep,
                    onLog = onLog
                )
                Result.success(info)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private suspend fun runInitAndProbe(
        protocol: ElmProtocol,
        headerProfile: ElmHeaderProfile,
        onStep: (String) -> Unit,
        onLog: (String, String, Boolean) -> Unit
    ): ElmInitInfo {
        onStep("بازنشانی آداپتور (ATZ)...")
        val resetResp = sendRawInternal("ATZ", timeoutMs = 3000L)
        onLog("ATZ", resetResp.ifBlank { "(خالی)" }, ObdProtocolParser.isErrorResponse(resetResp) && resetResp.isBlank())
        delay(650)

        onStep("تنظیم ELM327 برای KWP2000 / SSAT...")
        sendRawInternal("ATE0", timeoutMs = 1500L)
        sendRawInternal("ATL0", timeoutMs = 1500L)
        sendRawInternal("ATS0", timeoutMs = 1500L)
        sendRawInternal("ATH0", timeoutMs = 1500L)
        val atalResp = sendRawInternal("ATAL", timeoutMs = 1200L)
        sendRawInternal("ATST FF", timeoutMs = 1200L)
        sendRawInternal("ATSW 96", timeoutMs = 1200L)

        val atiResp = sendRawInternal("ATI", timeoutMs = 1500L)
        val adapterInfo = listOf(atiResp, resetResp)
            .map { cleanText(it) }
            .firstOrNull { it.isNotBlank() && !ObdProtocolParser.isErrorResponse(it) }
            ?: "ELM327"
        onLog("ATI", adapterInfo, false)

        val voltRaw = sendRawInternal("ATRV", timeoutMs = 1500L)
        val batteryVoltage = ObdProtocolParser.parseVoltage(voltRaw)
        onLog("ATRV", voltRaw.ifBlank { "(خالی)" }, batteryVoltage == null)

        val suspectedV21 = adapterInfo.contains("v2.1", ignoreCase = true) || atalResp.contains("?")

        return probeCandidatesInternal(
            adapterInfo = adapterInfo,
            batteryVoltage = batteryVoltage,
            suspectedV21 = suspectedV21,
            preferredProtocol = protocol,
            preferredHeader = headerProfile,
            forceAutoScan = false,
            onStep = onStep,
            onLog = onLog
        )
    }

    private suspend fun probeCandidatesInternal(
        adapterInfo: String,
        batteryVoltage: Float?,
        suspectedV21: Boolean,
        preferredProtocol: ElmProtocol,
        preferredHeader: ElmHeaderProfile,
        forceAutoScan: Boolean,
        onStep: (String) -> Unit,
        onLog: (String, String, Boolean) -> Unit
    ): ElmInitInfo {
        val candidates = buildCandidateList(preferredProtocol, preferredHeader, forceAutoScan)

        var lastProtocolLabel = preferredProtocol.labelFa
        var lastHeaderLabel = preferredHeader.shortFa

        for (candidate in candidates) {
            val stepLabel = "${candidate.protocol.shortFa} / ${candidate.header.shortFa}"
            onStep("آزمایش ارتباط با ECU: $stepLabel...")

            // Stop previous keep-alive wakeup if any
            sendRawInternal("ATWM 00", timeoutMs = 800L)
            sendRawInternal("ATPC", timeoutMs = 800L)

            val protoResp = sendRawInternal(candidate.protocol.command, timeoutMs = 1500L)
            lastProtocolLabel = candidate.protocol.labelFa
            lastHeaderLabel = candidate.header.shortFa

            if (protoResp.contains("?")) {
                onLog(candidate.protocol.command, protoResp, true)
                continue
            }

            // Configure KWP2000 / ISO header & target ECU address
            val header = candidate.header
            if (header.headerHex != null) {
                sendRawInternal("ATSH ${header.headerHex}", timeoutMs = 1200L)
            } else {
                sendRawInternal("ATD", timeoutMs = 1200L)
                sendRawInternal("ATE0", timeoutMs = 1000L)
                sendRawInternal("ATL0", timeoutMs = 1000L)
                sendRawInternal("ATS0", timeoutMs = 1000L)
                sendRawInternal("ATH0", timeoutMs = 1000L)
                sendRawInternal("ATAL", timeoutMs = 1000L)
                sendRawInternal("ATST FF", timeoutMs = 1000L)
                sendRawInternal(candidate.protocol.command, timeoutMs = 1200L)
            }

            if (header.targetAddressHex != null) {
                sendRawInternal("ATIIA ${header.targetAddressHex}", timeoutMs = 1200L)
            }

            if (header.wakeupMsgHex != null) {
                sendRawInternal("ATWM ${header.wakeupMsgHex}", timeoutMs = 1200L)
            }

            // On KWP2000 Fast Init physical sessions, explicitly trigger Fast Init + StartSession
            if (candidate.protocol == ElmProtocol.KWP_FAST && header.targetAddressHex != null) {
                val fiResp = sendRawInternal("ATFI", timeoutMs = 3500L)
                onLog("ATFI (${header.shortFa})", fiResp.ifBlank { "(خالی)" }, ObdProtocolParser.isErrorResponse(fiResp))
                delay(120)
                val startSess = sendRawInternal("1081", timeoutMs = 2500L)
                onLog("1081", startSess.ifBlank { "(خالی)" }, ObdProtocolParser.isErrorResponse(startSess))
                delay(80)
            }

            // Probe 1: OBD-II Supported PIDs (0100)
            val resp0100 = sendRawInternal("0100", timeoutMs = 4500L)
            val err0100 = ObdProtocolParser.isErrorResponse(resp0100)
            onLog("0100 [$stepLabel]", formatRespForLog(resp0100), err0100)

            if (!err0100 && ObdProtocolParser.isPositiveEcuResponse(resp0100)) {
                val supported = LinkedHashSet<Int>()
                supported.addAll(ObdProtocolParser.parseSupportedPids(resp0100, 0x00))
                if (supported.contains(0x20)) {
                    val resp0120 = sendRawInternal("0120", timeoutMs = 2500L)
                    if (!ObdProtocolParser.isErrorResponse(resp0120)) {
                        supported.addAll(ObdProtocolParser.parseSupportedPids(resp0120, 0x20))
                    }
                }
                val atdp = cleanText(sendRawInternal("ATDP", timeoutMs = 1200L))
                val protoLabel = atdp.takeIf { it.isNotBlank() && !ObdProtocolParser.isErrorResponse(it) }
                    ?: candidate.protocol.labelFa
                return ElmInitInfo(
                    adapterInfo = adapterInfo,
                    protocolLabel = protoLabel,
                    headerLabel = header.headerHex ?: "پیش‌فرض",
                    batteryVoltage = batteryVoltage,
                    ecuResponding = true,
                    supportedPids = supported,
                    diagnosticHintFa = null
                )
            }

            // Probe 2: Direct RPM (010C) in case SSAT skips 0100
            val resp010C = sendRawInternal("010C", timeoutMs = 2800L)
            if (ObdProtocolParser.parseSsatParameter(com.example.model.SsatParamId.RPM, resp010C) != null) {
                onLog("010C [$stepLabel]", resp010C, false)
                val atdp = cleanText(sendRawInternal("ATDP", timeoutMs = 1200L))
                return ElmInitInfo(
                    adapterInfo = adapterInfo,
                    protocolLabel = atdp.takeIf { it.isNotBlank() && !ObdProtocolParser.isErrorResponse(it) }
                        ?: candidate.protocol.labelFa,
                    headerLabel = header.headerHex ?: "پیش‌فرض",
                    batteryVoltage = batteryVoltage,
                    ecuResponding = true,
                    supportedPids = emptySet(),
                    diagnosticHintFa = "ECU به دور موتور پاسخ داد اما لیست PID (0100) را ارسال نکرد."
                )
            }

            // Probe 3: KWP2000 physical ReadDTCByStatus (1800FF00) for non-OBD SSAT firmware
            if (candidate.protocol == ElmProtocol.KWP_FAST && header.targetAddressHex != null) {
                val resp18 = sendRawInternal("1800FF00", timeoutMs = 3000L)
                val is18Ok = ObdProtocolParser.isPositiveEcuResponse(resp18)
                onLog("1800FF00 [$stepLabel]", formatRespForLog(resp18), !is18Ok)
                if (is18Ok) {
                    return ElmInitInfo(
                        adapterInfo = adapterInfo,
                        protocolLabel = "${candidate.protocol.shortFa} (KWP2000)",
                        headerLabel = header.headerHex ?: "8110F1",
                        batteryVoltage = batteryVoltage,
                        ecuResponding = true,
                        supportedPids = emptySet(),
                        diagnosticHintFa = "ECU با پروتکل KWP2000 فیزیکی (${header.headerHex}) پاسخ داد. برای خطاها از دستور 1800FF00 و پاک‌سازی 14FF00 استفاده می‌شود."
                    )
                }
            }
        }

        val hint = buildNoResponseHint(suspectedV21, batteryVoltage)
        return ElmInitInfo(
            adapterInfo = adapterInfo,
            protocolLabel = lastProtocolLabel,
            headerLabel = lastHeaderLabel,
            batteryVoltage = batteryVoltage,
            ecuResponding = false,
            supportedPids = emptySet(),
            diagnosticHintFa = hint
        )
    }

    private fun buildCandidateList(
        preferredProtocol: ElmProtocol,
        preferredHeader: ElmHeaderProfile,
        forceAutoScan: Boolean
    ): List<ProbeCandidate> {
        val defaults = listOf(
            ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.OBD_KWP),
            ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_10),
            ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_11),
            ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_7A),
            ProbeCandidate(ElmProtocol.KWP_5BAUD, ElmHeaderProfile.OBD_KWP),
            ProbeCandidate(ElmProtocol.ISO_9141, ElmHeaderProfile.ISO_9141_68),
            ProbeCandidate(ElmProtocol.AUTO, ElmHeaderProfile.OBD_KWP),
            ProbeCandidate(ElmProtocol.CAN_11BIT_500, ElmHeaderProfile.OBD_KWP)
        )

        val list = LinkedHashSet<ProbeCandidate>()
        if (preferredProtocol != ElmProtocol.AUTO || preferredHeader != ElmHeaderProfile.AUTO) {
            val h = if (preferredHeader == ElmHeaderProfile.AUTO) ElmHeaderProfile.OBD_KWP else preferredHeader
            val p = if (preferredProtocol == ElmProtocol.AUTO) ElmProtocol.KWP_FAST else preferredProtocol
            list.add(ProbeCandidate(p, h))
        }

        if (forceAutoScan || preferredProtocol == ElmProtocol.AUTO || preferredHeader == ElmHeaderProfile.AUTO) {
            list.addAll(defaults)
        } else if (preferredProtocol == ElmProtocol.KWP_FAST) {
            // Even when user picked ATSP5 specifically, also test SSAT physical address fallbacks
            list.add(ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_10))
            list.add(ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_11))
            list.add(ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.OBD_KWP))
        }
        return list.toList()
    }

    private fun buildNoResponseHint(suspectedV21: Boolean, batteryVoltage: Float?): String {
        val parts = mutableListOf<String>()
        parts.add("آداپتور ELM327 متصل است اما ECU خودرو (SSAT) پاسخ نداد.")
        if (suspectedV21) {
            parts.add("آداپتور شما نسخه v2.1 یا کلون است؛ بسیاری از مدل‌های v2.1 از KWP2000 Fast Init (SSAT) پشتیبانی نمی‌کنند (نسخه v1.5 با چیپ PIC18F25K80 توصیه می‌شود).")
        }
        if (batteryVoltage != null && batteryVoltage < 11.8f) {
            parts.add("ولتاژ باتری پایین است (${String.format("%.1f", batteryVoltage)}V).")
        }
        parts.add("مطمئن شوید سوئیچ روی ON است، پایه ۷ (K-Line) در پورت OBD سالم است و از دکمه «تشخیص خودکار ECU» یا ترمینال استفاده کنید.")
        return parts.joinToString(" ")
    }

    private fun formatRespForLog(raw: String): String {
        if (raw.isBlank()) return "(پاسخ خالی / تایم‌اوت)"
        val neg = ObdProtocolParser.describeNegativeResponse(raw)
        return neg ?: raw
    }

    suspend fun sendCommand(command: String, timeoutMs: Long = 3200L): Result<String> =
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
