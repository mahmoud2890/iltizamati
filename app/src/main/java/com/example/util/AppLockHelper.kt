package com.example.util

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

object AppLockHelper {

    fun canAuthenticate(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = context.getSystemService(BiometricManager::class.java)
                if (bm != null) {
                    val result = bm.canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    return@runCatching result == BiometricManager.BIOMETRIC_SUCCESS
                }
            }
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguard?.isDeviceSecure == true
        }.getOrDefault(false)
    }

    fun authenticate(
        activity: Activity,
        title: String = "فتح تطبيق التزاماتي",
        subtitle: String = "تحقق بالبصمة أو رمز قفل الجهاز للوصول لبياناتك",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("يتطلب قفل البصمة داخل التطبيق نظام Android 9 أو أحدث.")
            return
        }

        if (!canAuthenticate(activity)) {
            onError("يرجى تفعيل بصمة الإصبع أو قفل الشاشة في إعدادات الجهاز أولاً.")
            return
        }

        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val builder = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)

            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                }
                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                else -> {
                    builder.setNegativeButton("إلغاء", executor) { _, _ ->
                        onError("تم إلغاء التحقق")
                    }
                }
            }

            val prompt = builder.build()
            prompt.authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            onSuccess()
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            val message = errString?.toString()?.takeIf { it.isNotBlank() }
                                ?: "تعذّر التحقق"
                            onError(message)
                        }
                    }

                    override fun onAuthenticationFailed() {
                        // Let the system prompt keep listening for retry
                    }
                }
            )
        } catch (_: SecurityException) {
            onError("تعذّر تشغيل قفل البصمة بسبب صلاحيات النظام.")
        } catch (_: IllegalArgumentException) {
            onError("إعدادات الحماية على الجهاز غير مدعومة حالياً لقفل البصمة.")
        } catch (_: IllegalStateException) {
            onError("حاول فتح التطبيق مرة أخرى بعد لحظة.")
        } catch (_: Exception) {
            onError("تعذّر فتح نافذة التحقق بالبصمة على هذا الجهاز.")
        }
    }
}
