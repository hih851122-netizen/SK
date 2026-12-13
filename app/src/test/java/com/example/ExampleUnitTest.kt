package com.example

import com.example.core.LanguageCapabilities
import com.example.core.PashtoDialect
import com.example.core.SecurityCryptoHelper
import com.example.core.SkAiLanguage
import com.example.data.model.FeatureCatalog
import com.example.data.model.FeatureStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun multilingual_catalog_supports_all_seven_languages_with_equal_pashto_priority() {
        val codes = SkAiLanguage.entries.map { it.code }
        assertEquals(7, codes.size)
        assertTrue(codes.containsAll(listOf("EN", "UR", "ROMAN_URDU", "HI", "AR", "PS_YOUSAFZAI", "PS_KANDAHARI")))

        // Verify Yousafzai / Peshawari vs Southern / Kandahari are treated separately and equally
        val yousafzai = SkAiLanguage.PS_YOUSAFZAI
        val kandahari = SkAiLanguage.PS_KANDAHARI
        assertEquals("ps-PK", yousafzai.speechLocaleTag)
        assertEquals("ps-AF", kandahari.speechLocaleTag)
        assertTrue(yousafzai.isRtl)
        assertTrue(kandahari.isRtl)
        assertNotEquals(yousafzai.dialectGuidance, kandahari.dialectGuidance)
        assertEquals(yousafzai, PashtoDialect.YOUSAFZAI.language)
        assertEquals(kandahari, PashtoDialect.KANDAHARI.language)
    }

    @Test
    fun pashto_dialects_report_honest_tts_stt_capabilities_separately() {
        val yousafzaiUnavailable = LanguageCapabilities.buildHonestSpeechReport(
            language = SkAiLanguage.PS_YOUSAFZAI,
            sttAvailableOnDevice = true,
            ttsSupportStatus = -2
        )
        val kandahariAvailable = LanguageCapabilities.buildHonestSpeechReport(
            language = SkAiLanguage.PS_KANDAHARI,
            sttAvailableOnDevice = true,
            ttsSupportStatus = 1
        )

        assertTrue(yousafzaiUnavailable.honestDisclosure.contains("ps-PK"))
        assertTrue(yousafzaiUnavailable.ttsStatusLabel.contains("not supported"))
        assertTrue(kandahariAvailable.honestDisclosure.contains("ps-AF"))
        assertTrue(kandahariAvailable.ttsAvailabilityCode >= 0)
    }

    @Test
    fun pin_hashing_and_verification_are_salted_and_strict() {
        val hashA = SecurityCryptoHelper.hashPin("4829", "uid_salman")
        val hashB = SecurityCryptoHelper.hashPin("4829", "uid_other")
        assertNotEquals(hashA, hashB)
        assertTrue(SecurityCryptoHelper.verifyPin("4829", "uid_salman", hashA))
        assertFalse(SecurityCryptoHelper.verifyPin("0000", "uid_salman", hashA))
        assertFalse(SecurityCryptoHelper.verifyPin("", "uid_salman", hashA))
    }

    @Test
    fun feature_tracking_matrix_has_transparent_statuses() {
        val statuses = FeatureCatalog.trackingMatrix.map { it.status }.toSet()
        assertTrue(statuses.contains(FeatureStatus.AVAILABLE))
        assertTrue(statuses.contains(FeatureStatus.DEVICE_DEPENDENT))
        assertTrue(statuses.contains(FeatureStatus.FUTURE))
        assertTrue(FeatureCatalog.studySubjects.contains("Pashto"))
    }
}
