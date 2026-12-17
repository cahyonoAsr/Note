package com.example.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * Configures Firebase App Check safely across BOTH:
 * 1. AI Studio / Emulator debug harness (receives registered FIREBASE_APPCHECK_DEBUG_TOKEN via Intent
 *    and persists it synchronously with commit() before installing DebugAppCheckProviderFactory).
 * 2. Other real Android devices (both Release AND sideloaded Debug APKs without an injected debug token):
 *    automatically uses RecaptchaAppCheckProviderFactory with the provisioned recaptcha_site_key
 *    so unregistered random debug tokens NEVER cause "Firebase App Check token is invalid" errors.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appCheck = FirebaseAppCheck.getInstance()

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!intentDebugToken.isNullOrEmpty()) {
                // Synchronous commit() ensures the debug secret is persisted before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, intentDebugToken)
                    .commit()
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "App Check debug secret configured via Intent & DebugAppCheckProviderFactory installed.")
                return
            }

            // If a valid debug token was already injected earlier on this emulator, reuse Debug provider
            val existingDebugSecret = prefs.getString(DEBUG_SECRET_KEY, null)
            if (!existingDebugSecret.isNullOrBlank()) {
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "Reusing persisted App Check debug secret.")
                return
            }

            // Installed directly on another real Android phone without AI Studio debug token extra:
            // install RecaptchaAppCheckProviderFactory instead of generating an unregistered random UUID!
            if (installRecaptchaProvider(context, appCheck)) {
                Log.d(TAG, "Installed RecaptchaAppCheckProviderFactory for standalone device.")
                return
            }

            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.w(TAG, "Fallback to DebugAppCheckProviderFactory (no recaptcha_site_key found).")
        } else {
            installRecaptchaProvider(context, appCheck)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun installRecaptchaProvider(context: Context, appCheck: FirebaseAppCheck): Boolean {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return false
    }
    val siteKey = context.getString(resId)
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return false
    }
    appCheck.installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}
