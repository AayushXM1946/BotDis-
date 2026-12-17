package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.ai.ReXTerAiService
import com.example.security.configureAppCheck
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name and provisioned firebase resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ReXTer", appName)

        val googleAppIdRes = context.resources.getIdentifier("google_app_id", "string", context.packageName)
        val googleApiKeyRes = context.resources.getIdentifier("google_api_key", "string", context.packageName)
        val recaptchaRes = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)

        assertTrue("google_app_id resource should be generated from google-services.json", googleAppIdRes != 0)
        assertTrue("google_api_key resource should be generated from google-services.json", googleApiKeyRes != 0)
        assertTrue("recaptcha_site_key resource should be present in firebase_applet_config.xml", recaptchaRes != 0)
        assertFalse(context.getString(googleAppIdRes).isBlank())
        assertFalse(context.getString(googleApiKeyRes).isBlank())
        assertFalse(context.getString(recaptchaRes).isBlank())
    }

    @Test
    fun `firebase app and app check initialize cleanly for ai service`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        configureAppCheck(context, Intent())
        val apps = FirebaseApp.getApps(context)
        assertFalse("Default FirebaseApp should be initialized", apps.isEmpty())
        assertNotNull(FirebaseApp.getInstance())
        assertNotNull(ReXTerAiService(context))
    }
}
