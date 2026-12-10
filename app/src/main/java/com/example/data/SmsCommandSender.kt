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
import kotlin.coroutines.resume

data class SmsSendResult(
    val status: SmsDispatchStatus,
    val message: String
)

class SmsCommandSender(private val context: Context) {

    fun hasSendSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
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
            context.startActivity(intent)
            SmsSendResult(
                status = SmsDispatchStatus.COMPOSER_OPENED,
                message = "صفحه پیامک با دستور «$messageBody» باز شد"
            )
        } catch (e: Exception) {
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

        val hasTelephony = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        if (!hasTelephony) {
            return SmsSendResult(
                status = SmsDispatchStatus.SIMULATED_PREVIEW,
                message = "سخت‌افزار سیم‌کارت فعال نیست؛ دستور «$messageBody» شبیه‌سازی شد"
            )
        }

        val action = "com.example.KEYLESS_SMS_SENT_${System.nanoTime()}"
        val resultCode = withTimeoutOrNull(6000L) {
            suspendCancellableCoroutine { continuation ->
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        try {
                            context.unregisterReceiver(this)
                        } catch (_: IllegalArgumentException) {
                        }
                        if (continuation.isActive) {
                            continuation.resume(resultCode)
                        }
                    }
                }

                val filter = IntentFilter(action)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    context.registerReceiver(receiver, filter)
                }

                continuation.invokeOnCancellation {
                    try {
                        context.unregisterReceiver(receiver)
                    } catch (_: IllegalArgumentException) {
                    }
                }

                try {
                    val sentIntent = PendingIntent.getBroadcast(
                        context,
                        0,
                        Intent(action).setPackage(context.packageName),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )

                    val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.getSystemService(SmsManager::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        SmsManager.getDefault()
                    }

                    smsManager.sendTextMessage(cleanPhone, null, messageBody, sentIntent, null)
                } catch (e: Exception) {
                    try {
                        context.unregisterReceiver(receiver)
                    } catch (_: IllegalArgumentException) {
                    }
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
}
