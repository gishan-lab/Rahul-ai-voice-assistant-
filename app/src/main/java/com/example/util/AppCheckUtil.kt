package com.example.util

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.UUID

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private fun getDebugPrefs(context: Context): SharedPreferences {
    val persistenceKey = try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        FirebaseApp.getInstance().persistenceKey
    } catch (_: Exception) {
        context.packageName
    }
    return context.getSharedPreferences(
        "$DEBUG_STORE_PREFIX$persistenceKey",
        Context.MODE_PRIVATE
    )
}

/**
 * Returns the persistent App Check Debug Secret for this device.
 * Generates and synchronously commits a stable UUID if one does not already exist.
 */
fun getOrGenerateAppCheckDebugToken(context: Context): String {
    val prefs = getDebugPrefs(context)
    var token = prefs.getString(DEBUG_SECRET_KEY, null)
    if (token.isNullOrBlank()) {
        token = UUID.randomUUID().toString()
        prefs.edit().putString(DEBUG_SECRET_KEY, token).commit()
        Log.i(TAG, "Generated stable App Check debug token.")
    }
    return token
}

/**
 * Saves a custom App Check debug token synchronously before the debug provider reads it.
 */
fun setAppCheckDebugToken(context: Context, token: String) {
    if (token.isNotBlank()) {
        getDebugPrefs(context).edit().putString(DEBUG_SECRET_KEY, token.trim()).commit()
        Log.i(TAG, "App Check debug token committed successfully.")
    }
}

/**
 * Configures Firebase App Check for development and production.
 * - In debug builds, commits the debug token synchronously before installing DebugAppCheckProviderFactory.
 * - In release builds, installs RecaptchaAppCheckProviderFactory using the recaptcha_site_key resource.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        // 1. Ensure FirebaseApp is initialized
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            // 2. Debug: Persist debug token synchronously BEFORE acquiring/installing provider factory
            val debugTokenExtra = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugTokenExtra.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // CRITICAL: MUST use commit() instead of apply() so the secret is written
                // synchronously before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugTokenExtra)
                    .commit()
                Log.d(TAG, "App Check debug secret configured from launch intent.")
            } else {
                getOrGenerateAppCheckDebugToken(context)
                Log.w(TAG, "No debug token found in Intent extra; using persisted debug secret.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            // 3. Release: Look up recaptcha_site_key safely without throwing Resources.NotFoundException
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
