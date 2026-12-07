package com.bassma.attendance

import android.os.Build
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** يطلب البصمة، وعند نجاحها ينفّذ [onSuccess]. */
fun authenticate(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit
) {
    val bm = BiometricManager.from(activity)
    var auth = BIOMETRIC_STRONG
    var can = bm.canAuthenticate(auth)
    // لو الجهاز بلا بصمة مسجّلة نسمح بالرمز السري (أندرويد 11 فما فوق)
    if (can != BiometricManager.BIOMETRIC_SUCCESS && Build.VERSION.SDK_INT >= 30) {
        val alt = BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        if (bm.canAuthenticate(alt) == BiometricManager.BIOMETRIC_SUCCESS) {
            auth = alt
            can = BiometricManager.BIOMETRIC_SUCCESS
        }
    }
    if (can != BiometricManager.BIOMETRIC_SUCCESS) {
        val msg = when (can) {
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                "لا توجد بصمة مسجّلة. أضف بصمتك من إعدادات الجهاز ثم أعد المحاولة."
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                "جهازك لا يحتوي على قارئ بصمة."
            else -> "البصمة غير متاحة حاليًا."
        }
        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
        return
    }

    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setAllowedAuthenticators(auth)
        .apply { if ((auth and DEVICE_CREDENTIAL) == 0) setNegativeButtonText("إلغاء") }
        .build()

    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) {
                    Toast.makeText(activity, errString, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )
    prompt.authenticate(info)
}
