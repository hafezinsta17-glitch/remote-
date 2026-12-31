package com.example.data

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.model.SmsDispatchStatus
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

data class SmsSendResult(
    val status: SmsDispatchStatus,
    val message: String
)

class SmsCommandSender(private val context: Context) {

    private val appContext = context.applicationContext ?: context

    fun hasSendSmsPermission(): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.SEND_SMS
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun openSmsComposer(phoneNumber: String, messageBody: String): SmsSendResult {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isEmpty()) {
            return SmsSendResult(
                status = SmsDispatchStatus.NO_PHONE,
                message = "شماره سیم‌کارت خودرو تنظیم نشده است"
            )
        }
        return try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${Uri.encode(cleanPhone)}")
                putExtra("sms_body", messageBody)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            SmsSendResult(
                status = SmsDispatchStatus.COMPOSER_OPENED,
                message = "صفحه پیامک با دستور «$messageBody» باز شد"
            )
        } catch (_: Exception) {
            SmsSendResult(
                status = SmsDispatchStatus.FAILED,
                message = "برنامه پیامک در دستگاه یافت نشد"
            )
        }
    }

    suspend fun sendDirectSms(phoneNumber: String, messageBody: String): SmsSendResult {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isEmpty()) {
            return SmsSendResult(
                status = SmsDispatchStatus.NO_PHONE,
                message = "شماره سیم‌کارت خودرو را در تنظیمات وارد کنید"
            )
        }
        if (messageBody.isBlank()) {
            return SmsSendResult(
                status = SmsDispatchStatus.FAILED,
                message = "متن دستور پیامکی خالی است"
            )
        }
        if (!hasSendSmsPermission()) {
            return SmsSendResult(
                status = SmsDispatchStatus.FAILED,
                message = "مجوز ارسال پیامک داده نشده است"
            )
        }

        val hasTelephony = try {
            appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        } catch (_: Exception) {
            false
        }
        if (!hasTelephony) {
            return SmsSendResult(
                status = SmsDispatchStatus.SIMULATED_PREVIEW,
                message = "سخت‌افزار سیم‌کارت فعال نیست؛ دستور «$messageBody» شبیه‌سازی شد"
            )
        }

        val smsManager: SmsManager? = resolveSmsManager()
        if (smsManager == null) {
            return SmsSendResult(
                status = SmsDispatchStatus.FAILED,
                message = "سرویس پیامک در این دستگاه در دسترس نیست؛ حالت باز کردن برنامه پیامک را امتحان کنید"
            )
        }

        val action = "${appContext.packageName}.KEYLESS_SMS_SENT_${System.nanoTime()}"
        val requestCode = (System.nanoTime() and 0x7FFFFFFF).toInt()

        val resultCode = withTimeoutOrNull(6000L) {
            suspendCancellableCoroutine { continuation ->
                val unregistered = AtomicBoolean(false)
                var registered = false

                lateinit var receiver: BroadcastReceiver
                fun safeUnregister() {
                    if (registered && unregistered.compareAndSet(false, true)) {
                        try {
                            appContext.unregisterReceiver(receiver)
                        } catch (_: Exception) {
                        }
                    }
                }

                receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        safeUnregister()
                        if (continuation.isActive) {
                            continuation.resume(resultCode)
                        }
                    }
                }

                continuation.invokeOnCancellation {
                    safeUnregister()
                }

                try {
                    val filter = IntentFilter(action)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                    } else {
                        @Suppress("UnspecifiedRegisterReceiverFlag")
                        appContext.registerReceiver(receiver, filter)
                    }
                    registered = true
                } catch (_: Exception) {
                    registered = false
                }

                try {
                    val sentIntent = if (registered) {
                        PendingIntent.getBroadcast(
                            appContext,
                            requestCode,
                            Intent(action).setPackage(appContext.packageName),
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                        )
                    } else {
                        null
                    }

                    smsManager.sendTextMessage(cleanPhone, null, messageBody, sentIntent, null)

                    if (!registered && continuation.isActive) {
                        continuation.resume(Activity.RESULT_OK)
                    }
                } catch (_: SecurityException) {
                    safeUnregister()
                    if (continuation.isActive) {
                        continuation.resume(SECURITY_ERROR_CODE)
                    }
                } catch (_: Exception) {
                    safeUnregister()
                    if (continuation.isActive) {
                        continuation.resume(Int.MIN_VALUE)
                    }
                }
            }
        }

        return when (resultCode) {
            Activity.RESULT_OK -> SmsSendResult(
                status = SmsDispatchStatus.SENT,
                message = "پیامک «$messageBody» به $cleanPhone ارسال شد"
            )
            SECURITY_ERROR_CODE -> SmsSendResult(
                status = SmsDispatchStatus.FAILED,
                message = "مجوز ارسال پیامک توسط سیستم یا تنظیمات محدود شده است"
            )
            SmsManager.RESULT_ERROR_NO_SERVICE,
            SmsManager.RESULT_ERROR_RADIO_OFF -> SmsSendResult(
                status = SmsDispatchStatus.SIMULATED_PREVIEW,
                message = "آنتن یا سیم‌کارت در دسترس نیست (پیش‌نمایش دستور «$messageBody»)"
            )
            null -> SmsSendResult(
                status = SmsDispatchStatus.SENT,
                message = "دستور «$messageBody» به صف ارسال پیامک تحویل داده شد"
            )
            else -> SmsSendResult(
                status = SmsDispatchStatus.FAILED,
                message = "خطا در ارسال پیامک (کد $resultCode)"
            )
        }
    }

    private fun resolveSmsManager(): SmsManager? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appContext.getSystemService(SmsManager::class.java)
                    ?: @Suppress("DEPRECATION") SmsManager.getDefault()
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val SECURITY_ERROR_CODE = -999
    }
}
