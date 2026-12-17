package com.example.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

/**
 * Configures Firebase App Check before any Firebase.ai call executes.
 */
fun configureAppCheck(context: Context, intent: Intent? = null) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val app = FirebaseApp.getApps(context).firstOrNull() ?: return

        val factory = if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")
            if (!debugToken.isNullOrBlank()) {
                val prefsName = "com.google.firebase.appcheck.debug.store.${app.persistenceKey}"
                context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                    .edit()
                    .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", debugToken)
                    .commit()
            }
            DebugAppCheckProviderFactory.getInstance()
        } else {
            val siteKeyId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
            val siteKey = if (siteKeyId != 0) context.getString(siteKeyId) else ""
            if (siteKey.isNotEmpty()) {
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            } else {
                Log.w("AppCheck", "Missing recaptcha_site_key resource for release build.")
                return
            }
        }

        FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(factory)
    } catch (e: Exception) {
        Log.e("AppCheck", "Failed to initialize Firebase App Check", e)
    }
}
