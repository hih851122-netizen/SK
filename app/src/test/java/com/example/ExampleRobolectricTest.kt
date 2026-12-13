package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.system.DocumentManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun app_identity_strings_match_sk_ai_branding() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SK AI", context.getString(R.string.app_name))
        assertEquals("Sirf Tumhara Apna Personal Assistant", context.getString(R.string.app_tagline))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun document_manager_and_notification_channels_work_on_context() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val csv = DocumentManager.createTextOrOfficeCompatibleFile(
            context = context,
            title = "Budget Sheet",
            body = "Item,Amount\nHosting,1200",
            extension = "csv"
        )
        assertTrue(csv.isSuccess)
        assertTrue(csv.getOrThrow().readText().contains("Hosting,1200"))

        val rtf = DocumentManager.createTextOrOfficeCompatibleFile(
            context = context,
            title = "Meeting Memo",
            body = "Action items for Salman",
            extension = "rtf"
        )
        assertTrue(rtf.isSuccess)
        assertTrue(rtf.getOrThrow().readText().contains("Meeting Memo"))

        val html = DocumentManager.createTextOrOfficeCompatibleFile(
            context = context,
            title = "Study Notes",
            body = "Physics lesson",
            extension = "html"
        )
        assertTrue(html.isSuccess)
        assertTrue(html.getOrThrow().readText().contains("Physics lesson"))

        com.example.system.DeviceControlManager.ensureNotificationChannels(context)
        assertEquals("ps-PK", com.example.core.SkAiLanguage.PS_YOUSAFZAI.toSpeechLocale().toLanguageTag())
        assertEquals("ps-AF", com.example.core.SkAiLanguage.PS_KANDAHARI.toSpeechLocale().toLanguageTag())
    }
}
