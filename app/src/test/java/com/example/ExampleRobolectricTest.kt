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

    @Test
    fun `exported nodejs zip includes discordjs voice davey and voice slash command handlers`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exporter = com.example.runtime.NodeJsProjectExporter(context)
        val bot = com.example.data.local.BotProjectEntity(ownerUserId = 1L, name = "ReXTer Voice Bot")
        val playCmd = com.example.data.local.BotCommandEntity(
            botId = 1L,
            name = "play",
            description = "Play song",
            isBuiltIn = true,
            argumentsJson = """[{"name":"query","description":"Song name or URL","type":"STRING","required":true}]"""
        )
        val result = exporter.exportBotBundle(
            bot = bot,
            applicationId = "123456789012345678",
            commands = listOf(playCmd),
            automations = emptyList(),
            welcome = null,
            moderation = null,
            embeds = emptyList()
        )
        assertTrue(result.includedFiles.containsAll(listOf("package.json", "config.json", "index.js", "Dockerfile")))

        val entries = mutableMapOf<String, String>()
        context.contentResolver.openInputStream(result.fileUri)?.use { stream ->
            java.util.zip.ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        val pkg = entries["package.json"].orEmpty()
        assertTrue(pkg.contains("@discordjs/voice"))
        assertTrue(pkg.contains("@snazzah/davey"))
        assertTrue(pkg.contains("ffmpeg-static"))

        val indexJs = entries["index.js"].orEmpty()
        assertTrue(indexJs.contains("GatewayIntentBits.GuildVoiceStates"))
        assertTrue(indexJs.contains("joinVoiceChannel"))
        assertTrue(indexJs.contains("case 'play':"))
        assertTrue(indexJs.contains("case 'join':"))
        assertTrue(indexJs.contains("case 'leave':"))

        val cfg = entries["config.json"].orEmpty()
        assertTrue(cfg.contains("\"query\""))
    }
}
