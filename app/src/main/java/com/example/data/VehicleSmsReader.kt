package com.example.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.model.GpsTrackPoint

object VehicleSmsReader {

    fun hasReadSmsPermission(context: Context): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun hasReceiveSmsPermission(context: Context): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECEIVE_SMS
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun readInboxCoordinates(
        context: Context,
        carPhoneNumber: String,
        filterByCarPhone: Boolean = true,
        maxMessagesToScan: Int = 150
    ): List<GpsTrackPoint> {
        if (!hasReadSmsPermission(context)) return emptyList()

        val shouldFilter = filterByCarPhone && carPhoneNumber.isNotBlank()
        val points = mutableListOf<GpsTrackPoint>()

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        return try {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val idxAddress = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val idxBody = cursor.getColumnIndex(Telephony.Sms.BODY)
                val idxDate = cursor.getColumnIndex(Telephony.Sms.DATE)
                var scanned = 0

                while (cursor.moveToNext() && scanned < maxMessagesToScan) {
                    scanned++
                    val address = try {
                        if (idxAddress >= 0) cursor.getString(idxAddress).orEmpty() else ""
                    } catch (_: Exception) {
                        ""
                    }
                    val body = try {
                        if (idxBody >= 0) cursor.getString(idxBody).orEmpty() else ""
                    } catch (_: Exception) {
                        ""
                    }
                    val dateMs = try {
                        if (idxDate >= 0) cursor.getLong(idxDate) else System.currentTimeMillis()
                    } catch (_: Exception) {
                        System.currentTimeMillis()
                    }

                    if (shouldFilter && !GpsSmsParser.phoneNumbersMatch(address, carPhoneNumber)) {
                        continue
                    }

                    val parsed = GpsSmsParser.parse(
                        rawMessage = body,
                        senderPhone = address,
                        timestampMillis = dateMs,
                        sourceLabel = "صندوق پیامک"
                    )
                    if (parsed != null) {
                        points.add(parsed)
                    }
                }
            }
            points
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseIncomingBroadcast(
        intent: Intent,
        carPhoneNumber: String,
        filterByCarPhone: Boolean = true
    ): List<GpsTrackPoint> {
        return try {
            if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return emptyList()
            val smsMessages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return emptyList()
            if (smsMessages.isEmpty()) return emptyList()

            // Group multipart SMS chunks by originating sender
            val grouped = linkedMapOf<String, Pair<StringBuilder, Long>>()
            for (msg in smsMessages) {
                if (msg == null) continue
                val sender = msg.originatingAddress.orEmpty()
                val body = msg.messageBody.orEmpty()
                val ts = msg.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
                val entry = grouped.getOrPut(sender) { StringBuilder() to ts }
                entry.first.append(body)
            }

            val shouldFilter = filterByCarPhone && carPhoneNumber.isNotBlank()
            val parsedPoints = mutableListOf<GpsTrackPoint>()
            for ((sender, content) in grouped) {
                if (shouldFilter && !GpsSmsParser.phoneNumbersMatch(sender, carPhoneNumber)) {
                    continue
                }
                val parsed = GpsSmsParser.parse(
                    rawMessage = content.first.toString(),
                    senderPhone = sender,
                    timestampMillis = content.second,
                    sourceLabel = "دریافت زنده پیامک"
                )
                if (parsed != null) {
                    parsedPoints.add(parsed)
                }
            }
            parsedPoints
        } catch (_: Exception) {
            emptyList()
        }
    }
}
