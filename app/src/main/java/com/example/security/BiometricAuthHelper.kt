package com.example.security

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricAvailability(val statusTextFa: String, val canEnable: Boolean) {
    READY("حسگر اثر انگشت آماده و فعال است", true),
    DEVICE_CREDENTIAL_ONLY("حسگر اثر انگشت ثبت نشده؛ رمز یا الگوی دستگاه قابل استفاده است", true),
    NOT_ENROLLED("اثر انگشتی در تنظیمات گوشی ثبت نشده است", false),
    UNAVAILABLE("سخت‌افزار احراز هویت بیومتریک در این دستگاه در دسترس نیست", false)
}

object BiometricAuthHelper {

    fun checkAvailability(context: Context): BiometricAvailability {
        val manager = BiometricManager.from(context)
        val biometricOnly = manager.canAuthenticate(BIOMETRIC_STRONG or BIOMETRIC_WEAK)
        if (biometricOnly == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricAvailability.READY
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val withDeviceCredential = manager.canAuthenticate(
                BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL
            )
            if (withDeviceCredential == BiometricManager.BIOMETRIC_SUCCESS) {
                return BiometricAvailability.DEVICE_CREDENTIAL_ONLY
            }
        }

        return when (biometricOnly) {
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NOT_ENROLLED
            else -> BiometricAvailability.UNAVAILABLE
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_CANCELED -> onError("احراز هویت لغو شد")
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                            onError("تعداد تلاش‌های ناموفق زیاد بود؛ کمی بعد دوباره امتحان کنید")
                        BiometricPrompt.ERROR_NO_BIOMETRICS ->
                            onError("اثر انگشتی در تنظیمات دستگاه ثبت نشده است")
                        else -> onError("خطا در احراز هویت: $errString")
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("اثر انگشت تطابق نداشت؛ دوباره امتحان کنید")
                }
            }
        )

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        } else {
            builder.setAllowedAuthenticators(BIOMETRIC_STRONG or BIOMETRIC_WEAK)
            builder.setNegativeButtonText("انصراف")
        }

        prompt.authenticate(builder.build())
    }
}
