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
import com.example.model.SsatParamId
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
import java.util.Locale
import java.util.UUID

data class ElmInitInfo(
    val adapterInfo: String,
    val protocolLabel: String,
    val headerLabel: String,
    val batteryVoltage: Float?,
    val ecuResponding: Boolean,
    val supportedPids: Set<Int> = emptySet(),
    val ecuId: String? = null,
    val kwp2101Active: Boolean = false,
    val initialKwp2101Bytes: List<Int> = emptyList(),
    val initialKwp2101Raw: String = "",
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

    @Volatile
    private var activeKwpHeaderHex: String? = null

    @Volatile
    private var lastKwpActivityMs: Long = 0L

    val isTransportOpen: Boolean
        get() = inputStream != null && outputStream != null &&
            ((bluetoothSocket?.isConnected == true) ||
                (wifiSocket?.isConnected == true && wifiSocket?.isClosed == false))

    val hasActiveKwpSession: Boolean
        get() = activeKwpHeaderHex != null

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
                    val u = item.name.uppercase(Locale.US)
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
            try {
                adapter.cancelDiscovery()
            } catch (_: Exception) {
            }

            val socket = connectRfcommWithFallback(device)
            bluetoothSocket = socket
            inputStream = socket.inputStream
            outputStream = socket.outputStream
            onLog("CONNECT", "RFCOMM connected to $deviceLabel ($macAddress)", false)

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
            } catch (e: IOException) {
                disconnect()
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /**
     * Sends a KWP2000 command (e.g. `2101`, `1800FF00`, `14FF00`, `1A80`) with automatic
     * `1081` session recovery if the ECU went idle (> 3.8s) or returned NO DATA / 7F xx 80.
     */
    suspend fun sendKwpCommandWithRecovery(
        command: String,
        timeoutMs: Long = 4500L,
        onSessionRecovered: ((String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        commandMutex.withLock {
            if (!isTransportOpen) {
                return@withLock Result.failure(IOException("اتصال به آداپتور ELM327 برقرار نیست."))
            }
            try {
                val cmd = command.trim().uppercase(Locale.US)
                val now = System.currentTimeMillis()
                if (activeKwpHeaderHex != null && now - lastKwpActivityMs > KWP_IDLE_RECOVERY_MS) {
                    val rec = sendRawInternal("1081", timeoutMs = 3000L)
                    if (ObdProtocolParser.isPositiveStartSession(rec)) {
                        lastKwpActivityMs = System.currentTimeMillis()
                        onSessionRecovered?.invoke("نشست KWP2000 بازیابی شد (1081 -> $rec)")
                    }
                }

                var resp = sendRawInternal(cmd, timeoutMs = timeoutMs)
                val needsRecovery = activeKwpHeaderHex != null && (
                    resp.isBlank() ||
                        resp.contains("NO DATA", ignoreCase = true) ||
                        ObdProtocolParser.stripKwpFrame(resp).startsWith("7F") &&
                        ObdProtocolParser.stripKwpFrame(resp).endsWith("80")
                    )

                if (needsRecovery) {
                    val rec = sendRawInternal("1081", timeoutMs = 3200L)
                    if (ObdProtocolParser.isPositiveStartSession(rec)) {
                        lastKwpActivityMs = System.currentTimeMillis()
                        onSessionRecovered?.invoke("نشست KWP2000 بازیابی شد (1081 -> $rec)")
                        delay(80)
                        resp = sendRawInternal(cmd, timeoutMs = timeoutMs)
                    }
                }

                if (ObdProtocolParser.isPositiveEcuResponse(resp)) {
                    lastKwpActivityMs = System.currentTimeMillis()
                }
                Result.success(resp)
            } catch (e: IOException) {
                disconnect()
                Result.failure(e)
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
        activeKwpHeaderHex = null
        lastKwpActivityMs = 0L

        onStep("بازنشانی آداپتور (ATZ)...")
        val resetResp = sendRawInternal("ATZ", timeoutMs = 3000L)
        onLog("ATZ", resetResp.ifBlank { "(خالی)" }, resetResp.isBlank())
        delay(650)

        onStep("تنظیم ELM327 برای KWP2000 / SSAT...")
        val atiResp = sendRawInternal("ATI", timeoutMs = 1500L)
        val adapterInfo = listOf(atiResp, resetResp)
            .map { cleanText(it) }
            .firstOrNull { it.isNotBlank() && !ObdProtocolParser.isErrorResponse(it) }
            ?: "ELM327"
        onLog("ATI", adapterInfo, false)

        sendAndLogAt("ATE0", onLog)
        sendAndLogAt("ATL0", onLog)
        sendAndLogAt("ATS0", onLog)
        sendAndLogAt("ATH0", onLog)
        val atalResp = sendAndLogAt("ATAL", onLog)
        // Compact format without spaces works reliably across ELM327 v1.5 and v2.1 adapters
        sendAndLogAt("ATST96", onLog)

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

    private fun sendAndLogAt(cmd: String, onLog: (String, String, Boolean) -> Unit): String {
        val resp = sendRawInternal(cmd, timeoutMs = 1200L)
        onLog(cmd, resp.ifBlank { "(خالی)" }, resp.contains("?"))
        return resp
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

            val protoResp = sendRawInternal(candidate.protocol.command, timeoutMs = 1500L)
            onLog(candidate.protocol.command, protoResp.ifBlank { "(خالی)" }, protoResp.contains("?"))
            lastProtocolLabel = candidate.protocol.labelFa
            lastHeaderLabel = candidate.header.shortFa

            if (protoResp.contains("?")) {
                continue
            }

            val header = candidate.header
            val isPhysicalKwp = candidate.protocol == ElmProtocol.KWP_FAST && header.targetAddressHex != null

            if (header.headerHex != null) {
                // Compact ATSH without space (proven on SSAT H43M + ELM327 v2.1)
                val shCmd = "ATSH${header.headerHex}"
                val shResp = sendRawInternal(shCmd, timeoutMs = 1200L)
                onLog(shCmd, shResp.ifBlank { "(خالی)" }, shResp.contains("?"))
            } else {
                sendRawInternal("ATD", timeoutMs = 1200L)
                sendRawInternal("ATE0", timeoutMs = 1000L)
                sendRawInternal("ATL0", timeoutMs = 1000L)
                sendRawInternal("ATS0", timeoutMs = 1000L)
                sendRawInternal("ATH0", timeoutMs = 1000L)
                sendRawInternal("ATAL", timeoutMs = 1000L)
                sendRawInternal("ATST96", timeoutMs = 1000L)
                sendRawInternal(candidate.protocol.command, timeoutMs = 1200L)
            }

            if (isPhysicalKwp) {
                // Enable KWP2000 headers + spacing so multi-byte frames (2101, 1A80, 1800FF00)
                // match exact proven framing (e.g. "82 F1 11 50 81 55")
                sendAndLogAt("ATH1", onLog)
                sendAndLogAt("ATS1", onLog)

                // Step 1: Direct 1081 StartDiagnosticSession (triggers auto KWP Fast Init on ELM327)
                var startSess = sendRawInternal("1081", timeoutMs = 4000L)
                var sessOk = ObdProtocolParser.isPositiveStartSession(startSess)
                onLog("1081 [$stepLabel]", formatRespForLog(startSess), !sessOk)

                // Step 2: Some SSAT/ELM327 v2.1 combinations need an initial K-Line poke (0100) before 1081
                if (!sessOk && !ObdProtocolParser.isNegativeResponse(startSess)) {
                    val wakeResp = sendRawInternal("0100", timeoutMs = 2800L)
                    onLog("0100 (wake)", formatRespForLog(wakeResp), ObdProtocolParser.isErrorResponse(wakeResp))
                    delay(100)
                    startSess = sendRawInternal("1081", timeoutMs = 3500L)
                    sessOk = ObdProtocolParser.isPositiveStartSession(startSess)
                    onLog("1081 (retry)", formatRespForLog(startSess), !sessOk)
                }

                // Step 3: Explicit ATFI Fast Init fallback (skip retry if adapter reports unsupported)
                if (!sessOk && !ObdProtocolParser.isNegativeResponse(startSess)) {
                    val fiResp = sendRawInternal("ATFI", timeoutMs = 3800L)
                    val fiUnsupported = fiResp.contains("?") || ObdProtocolParser.isErrorResponse(fiResp)
                    onLog("ATFI (${header.shortFa})", fiResp.ifBlank { "(خالی)" }, fiUnsupported)
                    if (!fiUnsupported) {
                        delay(120)
                        startSess = sendRawInternal("1081", timeoutMs = 3000L)
                        sessOk = ObdProtocolParser.isPositiveStartSession(startSess)
                        onLog("1081 (ATFI)", formatRespForLog(startSess), !sessOk)
                    }
                }

                // Step 4: Manual StartCommunication (81 -> C1) fallback
                if (!sessOk && !ObdProtocolParser.isNegativeResponse(startSess)) {
                    val c81 = sendRawInternal("81", timeoutMs = 3200L)
                    val c81Ok = ObdProtocolParser.stripKwpFrame(c81).startsWith("C1")
                    onLog("81 (StartComm)", formatRespForLog(c81), !c81Ok)
                    if (c81Ok) {
                        delay(80)
                        startSess = sendRawInternal("1081", timeoutMs = 3000L)
                        sessOk = ObdProtocolParser.isPositiveStartSession(startSess)
                        onLog("1081 (post-81)", formatRespForLog(startSess), !sessOk)
                    }
                }

                if (sessOk) {
                    activeKwpHeaderHex = header.headerHex
                    lastKwpActivityMs = System.currentTimeMillis()

                    // Brief settle delay after 1081 -> 50 81 before requesting 2101 (SSAT H43M 90-byte block)
                    delay(150)
                    var resp2101 = sendRawInternal("2101", timeoutMs = 4500L)
                    var bytes2101 = ObdProtocolParser.parseKwp2101Payload(resp2101)
                    onLog("2101 [$stepLabel]", formatRespForLog(resp2101), bytes2101 == null)

                    if (bytes2101 == null && !ObdProtocolParser.isNegativeResponse(resp2101)) {
                        delay(180)
                        resp2101 = sendRawInternal("2101", timeoutMs = 4500L)
                        bytes2101 = ObdProtocolParser.parseKwp2101Payload(resp2101)
                        onLog("2101 (retry)", formatRespForLog(resp2101), bytes2101 == null)
                    }

                    // Read ECU identification via 1A80 (e.g. I4A11120----KH-H43M-1-12)
                    val resp1A80 = sendRawInternal("1A80", timeoutMs = 4000L)
                    val ecuId = ObdProtocolParser.extractKwpEcuId(resp1A80)
                    onLog(
                        "1A80",
                        if (ecuId != null) "شناسه ایسیو: $ecuId" else formatRespForLog(resp1A80),
                        ecuId == null
                    )

                    if (bytes2101 != null) {
                        lastKwpActivityMs = System.currentTimeMillis()
                        return ElmInitInfo(
                            adapterInfo = adapterInfo,
                            protocolLabel = "KWP2000 SSAT",
                            headerLabel = header.headerHex ?: "8111F1",
                            batteryVoltage = batteryVoltage,
                            ecuResponding = true,
                            supportedPids = emptySet(),
                            ecuId = ecuId,
                            kwp2101Active = true,
                            initialKwp2101Bytes = bytes2101,
                            initialKwp2101Raw = resp2101,
                            diagnosticHintFa = null
                        )
                    }

                    // If 2101 wasn't supported, check standard OBD-II 0100 / 010C in this session
                    val resp0100 = sendRawInternal("0100", timeoutMs = 3500L)
                    val err0100 = ObdProtocolParser.isErrorResponse(resp0100)
                    onLog("0100 [$stepLabel]", formatRespForLog(resp0100), err0100)
                    if (!err0100 && ObdProtocolParser.isPositiveEcuResponse(resp0100)) {
                        val supported = collectSupportedPids(resp0100)
                        return ElmInitInfo(
                            adapterInfo = adapterInfo,
                            protocolLabel = "KWP2000 (${header.shortFa})",
                            headerLabel = header.headerHex ?: "8111F1",
                            batteryVoltage = batteryVoltage,
                            ecuResponding = true,
                            supportedPids = supported,
                            ecuId = ecuId,
                            kwp2101Active = false,
                            diagnosticHintFa = null
                        )
                    }

                    // Still connected to KWP2000 session even if neither 2101 nor 0100 replied
                    return ElmInitInfo(
                        adapterInfo = adapterInfo,
                        protocolLabel = "KWP2000 SSAT",
                        headerLabel = header.headerHex ?: "8111F1",
                        batteryVoltage = batteryVoltage,
                        ecuResponding = true,
                        supportedPids = emptySet(),
                        ecuId = ecuId,
                        kwp2101Active = true,
                        diagnosticHintFa = "نشست KWP2000 باز شد (${header.headerHex}) اما 2101/0100 پاسخی نداد. می‌توانید خطاها (1800FF00) یا ترمینال را آزمایش کنید."
                    )
                }

                // Restore compact framing before trying non-physical probes
                sendRawInternal("ATH0", timeoutMs = 1000L)
                sendRawInternal("ATS0", timeoutMs = 1000L)
            } else {
                sendRawInternal("ATH0", timeoutMs = 1000L)
                sendRawInternal("ATS0", timeoutMs = 1000L)
            }

            // Standard OBD-II probe (0100 -> 010C)
            val resp0100 = sendRawInternal("0100", timeoutMs = 4000L)
            val err0100 = ObdProtocolParser.isErrorResponse(resp0100)
            onLog("0100 [$stepLabel]", formatRespForLog(resp0100), err0100)

            if (!err0100 && ObdProtocolParser.isPositiveEcuResponse(resp0100)) {
                activeKwpHeaderHex = null
                val supported = collectSupportedPids(resp0100)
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

            val resp010C = sendRawInternal("010C", timeoutMs = 2600L)
            if (ObdProtocolParser.parseSsatParameter(SsatParamId.RPM, resp010C) != null) {
                activeKwpHeaderHex = null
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
        }

        activeKwpHeaderHex = null
        return ElmInitInfo(
            adapterInfo = adapterInfo,
            protocolLabel = lastProtocolLabel,
            headerLabel = lastHeaderLabel,
            batteryVoltage = batteryVoltage,
            ecuResponding = false,
            supportedPids = emptySet(),
            diagnosticHintFa = buildNoResponseHint(suspectedV21, batteryVoltage)
        )
    }

    private fun collectSupportedPids(resp0100: String): Set<Int> {
        val supported = LinkedHashSet<Int>()
        supported.addAll(ObdProtocolParser.parseSupportedPids(resp0100, 0x00))
        if (supported.contains(0x20)) {
            val resp0120 = sendRawInternal("0120", timeoutMs = 2500L)
            if (!ObdProtocolParser.isErrorResponse(resp0120)) {
                supported.addAll(ObdProtocolParser.parseSupportedPids(resp0120, 0x20))
            }
        }
        return supported
    }

    private fun buildCandidateList(
        preferredProtocol: ElmProtocol,
        preferredHeader: ElmHeaderProfile,
        forceAutoScan: Boolean
    ): List<ProbeCandidate> {
        // SSAT H43M proven address (81 11 F1) comes FIRST for instant connection
        val defaults = listOf(
            ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_11),
            ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_10),
            ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.OBD_KWP),
            ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_7A),
            ProbeCandidate(ElmProtocol.KWP_5BAUD, ElmHeaderProfile.SSAT_KWP_11),
            ProbeCandidate(ElmProtocol.KWP_5BAUD, ElmHeaderProfile.OBD_KWP),
            ProbeCandidate(ElmProtocol.ISO_9141, ElmHeaderProfile.ISO_9141_68),
            ProbeCandidate(ElmProtocol.AUTO, ElmHeaderProfile.OBD_KWP),
            ProbeCandidate(ElmProtocol.CAN_11BIT_500, ElmHeaderProfile.OBD_KWP)
        )

        val list = LinkedHashSet<ProbeCandidate>()
        if (preferredProtocol != ElmProtocol.AUTO || preferredHeader != ElmHeaderProfile.AUTO) {
            val h = if (preferredHeader == ElmHeaderProfile.AUTO) ElmHeaderProfile.SSAT_KWP_11 else preferredHeader
            val p = if (preferredProtocol == ElmProtocol.AUTO) ElmProtocol.KWP_FAST else preferredProtocol
            list.add(ProbeCandidate(p, h))
        }

        if (forceAutoScan || preferredProtocol == ElmProtocol.AUTO || preferredHeader == ElmHeaderProfile.AUTO) {
            list.addAll(defaults)
        } else if (preferredProtocol == ElmProtocol.KWP_FAST) {
            list.add(ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_11))
            list.add(ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.SSAT_KWP_10))
            list.add(ProbeCandidate(ElmProtocol.KWP_FAST, ElmHeaderProfile.OBD_KWP))
        }
        return list.toList()
    }

    private fun buildNoResponseHint(suspectedV21: Boolean, batteryVoltage: Float?): String {
        val parts = mutableListOf<String>()
        parts.add("آداپتور ELM327 متصل است اما ECU خودرو (SSAT) پاسخ نداد.")
        if (batteryVoltage != null && batteryVoltage < 11.8f) {
            parts.add("ولتاژ باتری پایین است (${String.format(Locale.US, "%.1f", batteryVoltage)}V).")
        }
        if (suspectedV21) {
            parts.add("اگر آداپتور کلون v2.1 از هدر 81 11 F1 پاسخ نداد، ممکن است دستور ATSP5/ATSH را کامل اجرا نکند.")
        }
        parts.add("مطمئن شوید سوئیچ روی ON است، هدر SSAT 11 (8111F1) را انتخاب کرده و دوباره «تشخیص خودکار ECU» را بزنید.")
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
                    val response = sendRawInternal(command.trim().uppercase(Locale.US), timeoutMs)
                    if (ObdProtocolParser.isPositiveEcuResponse(response)) {
                        lastKwpActivityMs = System.currentTimeMillis()
                    }
                    Result.success(response)
                } catch (e: IOException) {
                    disconnect()
                    Result.failure(e)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    fun disconnect() {
        activeKwpHeaderHex = null
        lastKwpActivityMs = 0L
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

    @SuppressLint("MissingPermission")
    private fun connectRfcommWithFallback(device: BluetoothDevice): BluetoothSocket {
        val attempts: List<Pair<String, () -> BluetoothSocket>> = listOf(
            "insecure SPP" to { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
            "secure SPP" to { device.createRfcommSocketToServiceRecord(SPP_UUID) },
            "RFCOMM ch1" to {
                val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                method.invoke(device, 1) as BluetoothSocket
            },
            "insecure RFCOMM ch1" to {
                val method = device.javaClass.getMethod("createInsecureRfcommSocket", Int::class.javaPrimitiveType)
                method.invoke(device, 1) as BluetoothSocket
            }
        )

        var lastError: Exception? = null
        for ((_, factory) in attempts) {
            var socket: BluetoothSocket? = null
            try {
                socket = factory()
                socket.connect()
                return socket
            } catch (e: Exception) {
                lastError = e
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
            }
        }
        throw lastError ?: IOException("اتصال RFCOMM ناموفق بود.")
    }

    private fun sendRawInternal(command: String, timeoutMs: Long): String {
        val out = outputStream ?: throw IOException("خروجی ارتباط بسته است.")
        val input = inputStream ?: throw IOException("ورودی ارتباط بسته است.")

        try {
            while (input.available() > 0) {
                input.read()
            }
        } catch (_: Exception) {
        }

        try {
            out.write((command + "\r").toByteArray(Charsets.US_ASCII))
            out.flush()
        } catch (e: IOException) {
            throw IOException("ارتباط با دیاگ قطع شد: ${e.message ?: "خطای ارسال"}", e)
        }

        val sb = StringBuilder(128)
        val buffer = ByteArray(512)
        val deadline = System.currentTimeMillis() + timeoutMs

        while (System.currentTimeMillis() < deadline) {
            val available = try {
                input.available()
            } catch (e: IOException) {
                throw IOException("ارتباط با دیاگ قطع شد: ${e.message ?: "خطای دریافت"}", e)
            }
            if (available > 0) {
                val read = try {
                    input.read(buffer, 0, minOf(available, buffer.size))
                } catch (e: IOException) {
                    throw IOException("ارتباط با دیاگ قطع شد: ${e.message ?: "خطای دریافت"}", e)
                }
                if (read == -1) {
                    if (sb.isEmpty()) throw IOException("ارتباط با دیاگ قطع شد.")
                    break
                }
                val chunk = String(buffer, 0, read, Charsets.US_ASCII)
                sb.append(chunk)
                if (sb.indexOf('>') >= 0) break
            } else {
                try {
                    Thread.sleep(20)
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
        private const val KWP_IDLE_RECOVERY_MS = 3800L
    }
}
